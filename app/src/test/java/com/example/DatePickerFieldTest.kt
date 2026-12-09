package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.components.DatePickerField
import com.example.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h2400dp")
class DatePickerFieldTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val deviceZone: TimeZone = TimeZone.getDefault()

    @Before
    fun useIndianTime() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(deviceZone)
    }

    /**
     * 03:00 in India is still the previous day in UTC. The picked date used to be read back as a
     * UTC date, so anything chosen before 05:30 in the morning was saved one day early.
     */
    @Test
    fun theDayPickedIsTheDaySaved() {
        val earlyMorning = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.NOVEMBER, 14, 3, 0)
        }.timeInMillis
        var saved: Long? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                var date by remember { mutableStateOf<Long?>(earlyMorning) }
                DatePickerField(
                    label = "Due date",
                    date = date,
                    onDateChange = {
                        date = it
                        saved = it
                    }
                )
            }
        }

        composeTestRule.onNodeWithText("Due date").performClick()
        composeTestRule.onNodeWithText("20").performClick()
        composeTestRule.onNodeWithText("Confirm").performClick()

        val result = Calendar.getInstance().apply { timeInMillis = saved!! }
        assertEquals(2026, result.get(Calendar.YEAR))
        assertEquals(Calendar.NOVEMBER, result.get(Calendar.MONTH))
        assertEquals(20, result.get(Calendar.DAY_OF_MONTH))
        assertEquals("the time of day is kept", 3, result.get(Calendar.HOUR_OF_DAY))
    }
}
