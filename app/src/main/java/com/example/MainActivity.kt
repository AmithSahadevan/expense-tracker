package com.example

import android.os.Build
import android.os.Bundle
import android.view.Choreographer
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AppDatabase
import com.example.data.remote.ProductLookupService
import com.example.data.repository.AuthRepository
import com.example.data.repository.ExpenseTrackerRepository
import com.example.data.local.preferences.NotificationStateStore
import com.example.data.local.preferences.TransactionDetectionPreferences
import com.example.service.ExpenseNotificationListenerService
import com.example.ui.AppShell
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ExpenseTrackerViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ExpenseTrackerViewModel by viewModels {
        viewModelFactory {
            // Built only when the ViewModel is first created. The factory itself is requested again
            // by every new instance of this activity (rotation, theme or window changes), and an
            // AuthRepository constructed there and thrown away still ran its start-up work, which
            // switched automatic detection back to the first profile.
            initializer {
                val database = AppDatabase.getInstance(applicationContext)
                ExpenseTrackerViewModel(
                    AuthRepository(database.userDao(), context = applicationContext),
                    ExpenseTrackerRepository(database),
                    ProductLookupService(),
                    NotificationStateStore(applicationContext)
                )
            }
        }
    }

    // Flag indicating if the VSYNC keep-alive choreographer loop is currently running
    private var isFrameCallbackActive = false

    // Frames the keep-alive still has to run; topped up on resume and on every touch.
    private var keepAliveFramesLeft = 0

    // VSYNC Keep-Alive Loop: posts on every frame to prevent OEM display server downclocking
    // (e.g. HyperOS / MIUI). It runs for a few seconds after the app opens and after each touch,
    // which is when scrolling and animations need the high refresh rate. Running it for as long as
    // the app was open woke the main thread on every vsync even while the screen sat still.
    private val keepAliveFrameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (isFrameCallbackActive && --keepAliveFramesLeft > 0) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                isFrameCallbackActive = false
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        startKeepAliveFrameCallback()
        return super.dispatchTouchEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark (see MyApplicationTheme), so the bar icons stay light even when the
        // system theme is light; the default would follow the system and turn them dark.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(NAVIGATION_BAR_SCRIM, NAVIGATION_BAR_SCRIM) { true }
        )
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppShell(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 1. Force display mode, window attributes, and SurfaceControl to max refresh rate (120Hz)
        configureMaxRefreshRate()

        // 2. Start VSYNC Keep-Alive Loop on resume
        startKeepAliveFrameCallback()

        // 3. Android silently unbinds notification listeners after a process death or an app
        //    update, which stops automatic transaction detection without any visible sign.
        //    Opening the app is a good moment to bring the listener back.
        if (TransactionDetectionPreferences.isAutoDetectionEnabled(this)) {
            ExpenseNotificationListenerService.ensureListenerConnected(this)
        }
    }

    override fun onPause() {
        super.onPause()
        // Stop VSYNC Keep-Alive Loop when activity is not active to conserve battery
        stopKeepAliveFrameCallback()
    }

    /**
     * Inspects available display modes and applies maximum available refresh rate (e.g. 120Hz)
     * across window attributes, display mode ID, and root surface control (Android 12+ / S).
     */
    private fun configureMaxRefreshRate() {
        // Inspect active display and its supported modes. This tuning is best-effort: a context that
        // refuses to report its display (it throws rather than returning null) must not stop the
        // app from resuming, so the window manager's display is the fallback.
        @Suppress("DEPRECATION")
        val activeDisplay = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
        } catch (_: UnsupportedOperationException) {
            windowManager.defaultDisplay
        }

        val supportedModes = activeDisplay?.supportedModes ?: emptyArray()
        val maxMode = supportedModes.maxByOrNull { it.refreshRate }
        val maxRefreshRate = maxMode?.refreshRate ?: 120f

        val layoutParams = window.attributes

        // Standard API (API 23+): preferredRefreshRate
        layoutParams.preferredRefreshRate = maxRefreshRate

        // Set hidden platform fields preferredMinDisplayRefreshRate & preferredMaxDisplayRefreshRate (bypasses OEM throttling like HyperOS)
        try {
            val minField = layoutParams.javaClass.getField("preferredMinDisplayRefreshRate")
            minField.setFloat(layoutParams, maxRefreshRate)
        } catch (_: Throwable) {
            // Field not present or restricted
        }

        try {
            val maxField = layoutParams.javaClass.getField("preferredMaxDisplayRefreshRate")
            maxField.setFloat(layoutParams, maxRefreshRate)
        } catch (_: Throwable) {
            // Field not present or restricted
        }

        // Android 6.0+ (API 23+): Lock to specific display mode ID matching peak refresh rate (e.g. 120Hz mode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && maxMode != null) {
            layoutParams.preferredDisplayModeId = maxMode.modeId
        }

        window.attributes = layoutParams

        // Android 12+ (API 31+): Force root SurfaceControl frame rate to max refresh rate with ALWAYS strategy
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.decorView.post {
                try {
                    val rootSurfaceControl = window.decorView.rootSurfaceControl
                    if (rootSurfaceControl != null) {
                        val setFrameRateMethod = rootSurfaceControl.javaClass.getMethod(
                            "setFrameRate",
                            Float::class.javaPrimitiveType,
                            Int::class.javaPrimitiveType,
                            Int::class.javaPrimitiveType
                        )
                        setFrameRateMethod.invoke(
                            rootSurfaceControl,
                            maxRefreshRate,
                            android.view.Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
                            android.view.Surface.CHANGE_FRAME_RATE_ALWAYS
                        )
                    }
                } catch (_: Throwable) {
                    // Graceful safeguard against vendor-specific SurfaceControl exceptions
                }
            }
        }
    }

    private fun startKeepAliveFrameCallback() {
        keepAliveFramesLeft = KEEP_ALIVE_FRAMES
        if (!isFrameCallbackActive) {
            isFrameCallbackActive = true
            Choreographer.getInstance().postFrameCallback(keepAliveFrameCallback)
        }
    }

    private fun stopKeepAliveFrameCallback() {
        isFrameCallbackActive = false
        Choreographer.getInstance().removeFrameCallback(keepAliveFrameCallback)
    }

    private companion object {
        /** The platform's own dark scrim, used behind three-button navigation as in dark mode. */
        val NAVIGATION_BAR_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)

        /** About three seconds at 120 Hz. Counted in frames so it ends the same way everywhere. */
        const val KEEP_ALIVE_FRAMES = 360
    }
}

