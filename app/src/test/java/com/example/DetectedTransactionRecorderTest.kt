package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ExpenseEntity
import com.example.data.local.entities.UserEntity
import com.example.data.model.TransactionType
import com.example.service.DetectedTransactionRecorder
import com.example.service.DetectedTransactionRecorder.Outcome
import com.example.service.IncomingNotification
import com.example.service.NotificationSource
import com.example.service.TransactionDeduplicator
import com.example.service.TransactionNotificationParser
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real notification texts, through the parser and the recorder, into the database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DetectedTransactionRecorderTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: AppDatabase
    private var userId = 0L

    private val t0 = 1_763_100_000_000L
    private val minute = 60_000L

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        userId = database.userDao().insertUser(UserEntity(username = "amith", email = "a@t.com", displayName = "Amith"))
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** What the listener builds from a notification posted at [at]. */
    private fun posted(
        packageName: String,
        category: String?,
        title: String,
        text: String,
        bigText: String? = null,
        at: Long,
        slot: String
    ): IncomingNotification {
        val parsed = TransactionNotificationParser.parse(title, text, bigText, at)!!
        return IncomingNotification(
            parsed = parsed,
            source = NotificationSource.classify(packageName, category, title),
            identity = TransactionDeduplicator.notificationIdentity(slot, title, text, bigText)
        )
    }

    private fun bankSms(header: String, reference: String, at: Long) = posted(
        packageName = "com.google.android.apps.messaging",
        category = "msg",
        title = header,
        text = "Rs.250.00 debited from A/c XX1234 to VPA cafe@okaxis. UPI Ref No $reference.",
        at = at,
        slot = "sms|hdfcbk"
    )

    private fun phonePe(at: Long) = posted(
        packageName = "com.phonepe.app",
        category = "status",
        title = "PhonePe",
        text = "Paid ₹250 to Cafe Coffee Day. Txn ID: T240601123456",
        at = at,
        slot = "phonepe|$at"
    )

    private fun bankEmail(at: Long) = posted(
        packageName = "com.google.android.gm",
        category = "email",
        title = "HDFC Bank InstaAlerts",
        text = "You have done a UPI txn. Check details!",
        bigText = "Dear Customer, Rs.250.00 has been debited from account 1234 to VPA cafe@okaxis on 14-11-26. " +
            "Your UPI transaction reference number is 432112345678.",
        at = at,
        slot = "gmail|$at"
    )

    private suspend fun record(incoming: IncomingNotification) = DetectedTransactionRecorder.record(database, userId, incoming)

    @Test
    fun onePaymentReportedEverywhereIsOneEntryAndTheNextPaymentIsAnother() = runBlocking {
        val first = record(bankSms("VM-HDFCBK-S", "432112345678", t0))
        assertTrue(first is Outcome.Recorded)
        assertTrue("PhonePe quotes its own ID", record(phonePe(t0 + 5_000)) is Outcome.Merged)
        assertTrue("the email arrives 40 minutes later", record(bankEmail(t0 + 40 * minute)) is Outcome.Merged)
        assertTrue("replayed after a restart", record(bankSms("VM-HDFCBK-S", "432112345678", t0)) is Outcome.Ignored)
        val second = record(bankSms("AD-HDFCBK", "432112349999", t0 + 50 * minute))
        assertTrue("the same bank again is another payment", second is Outcome.Recorded)

        val expenses = database.transactionDao().getExpensesListForUser(userId)
        assertEquals(2, expenses.size)
        assertTrue(expenses.all { it.amount == 250.0 && it.paymentMethod == DetectedTransactionRecorder.AUTO_PAYMENT_METHOD })

        // Every report is kept and linked to the payment it belongs to.
        val history = database.processedNotificationDao()
            .findMatchingNotifications(userId, TransactionType.EXPENSE.name, 250.0, t0 - minute, t0 + 60 * minute)
        val firstId = (first as Outcome.Recorded).entryId
        val secondId = (second as Outcome.Recorded).entryId
        assertEquals(listOf(firstId, firstId, firstId, secondId), history.sortedBy { it.timestamp }.map { it.entryId })
        assertEquals(1, database.categoryDao().getCustomCategoriesListForUser(userId).count { it.name == "Auto" })
    }

    @Test
    fun aPaymentTypedInByHandIsNotRecordedAgain() = runBlocking {
        val manualId = database.transactionDao().insertExpense(
            ExpenseEntity(userId = userId, title = "Cafe Coffee Day", amount = 250.0, category = "Food", date = t0 - 2 * minute, paymentMethod = "UPI")
        )

        val sms = record(bankSms("VM-HDFCBK-S", "432112345678", t0))
        val app = record(phonePe(t0 + 5_000))

        assertEquals(manualId, (sms as Outcome.Merged).entryId)
        assertEquals(manualId, (app as Outcome.Merged).entryId)
        assertEquals(1, database.transactionDao().getExpensesListForUser(userId).size)
    }
}
