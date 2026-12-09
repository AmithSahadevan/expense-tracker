package com.example

import com.example.data.local.entities.ProcessedNotificationEntity
import com.example.data.model.TransactionType
import com.example.service.DedupDecision
import com.example.service.IncomingNotification
import com.example.service.NotificationSource
import com.example.service.ParsedNotificationTransaction
import com.example.service.SourceKind
import com.example.service.TransactionDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One payment, however many apps report it, is one ledger entry; two payments stay two. */
class TransactionDeduplicatorTest {

    private val t0 = 1_763_100_000_000L
    private val minute = 60_000L

    private val bankSms = NotificationSource.classify("com.google.android.apps.messaging", "msg", "VM-HDFCBK-S")
    private val bankEmail = NotificationSource.classify("com.google.android.gm", "email", "HDFC Bank InstaAlerts")
    private val bankApp = NotificationSource.classify("com.snapwork.hdfc", null, "HDFC Bank")
    private val googlePay = NotificationSource.classify("com.google.android.apps.nbu.paisa.user", null, "Google Pay")
    private val phonePe = NotificationSource.classify("com.phonepe.app", null, "PhonePe")
    private val paytm = NotificationSource.classify("net.one97.paytm", null, "Paytm")

    /** Plays notifications in arrival order and stores them the way the recorder does. */
    private class Ledger {
        val history = mutableListOf<ProcessedNotificationEntity>()
        var entries = 0L
            private set

        fun receive(incoming: IncomingNotification): DedupDecision {
            val parsed = incoming.parsed
            // Like ProcessedNotificationDao.findByReferenceId: any age, linked rows first.
            val referenceMatch = parsed.referenceId?.let { reference ->
                history.filter { it.referenceId == reference && it.direction == parsed.type.name }
                    .sortedBy { it.entryId == null }
                    .firstOrNull()
            }
            val decision = TransactionDeduplicator.decide(incoming, history, referenceMatch)
            val entryId = when (decision) {
                is DedupDecision.Ignore -> return decision
                is DedupDecision.Fold -> decision.entryId
                is DedupDecision.New -> ++entries
            }
            history += ProcessedNotificationEntity(
                userId = 1,
                fingerprint = incoming.identity,
                referenceId = parsed.referenceId,
                amount = parsed.amount,
                direction = parsed.type.name,
                merchant = parsed.merchantOrSender,
                packageSource = incoming.source.packageName,
                timestamp = parsed.timestamp,
                entryId = entryId,
                sourceKey = incoming.source.key
            )
            return decision
        }
    }

    private fun notification(
        source: NotificationSource,
        amount: Double,
        at: Long,
        reference: String? = null,
        slot: String = "${source.packageName}|$at",
        text: String = "${source.sender} $amount ${reference.orEmpty()} $at",
        type: TransactionType = TransactionType.EXPENSE
    ) = IncomingNotification(
        parsed = ParsedNotificationTransaction(type, amount, "Merchant", reference, text, at),
        source = source,
        identity = TransactionDeduplicator.notificationIdentity(slot, source.sender, text, null)
    )

    // ------------------------------------------------------------ one payment, many reports

    @Test
    fun phonePeAndTheBankSmsForOnePaymentAreRecordedOnce() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 250.0, t0, reference = "432112345678"))
        // PhonePe quotes its own transaction ID, not the UPI reference the bank quotes.
        val phonePeReport = ledger.receive(notification(phonePe, 250.0, t0 + 5_000, reference = "T240601123456"))

        assertTrue(phonePeReport is DedupDecision.Fold)
        assertEquals(1, ledger.entries)
    }

    @Test
    fun anEmailAlertArrivingLateIsFoldedIntoThePayment() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 1_200.0, t0, reference = "432112345678"))
        ledger.receive(notification(googlePay, 1_200.0, t0 + 3_000))
        ledger.receive(notification(bankEmail, 1_200.0, t0 + 40 * minute))

        assertEquals(1, ledger.entries)
    }

    @Test
    fun theSameReferenceIsTheSamePaymentHoursLater() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 900.0, t0, reference = "432112345678"))
        val email = ledger.receive(notification(bankEmail, 900.0, t0 + 20 * 60 * minute, reference = "432112345678"))

        assertEquals(1L, (email as DedupDecision.Fold).entryId)
        assertEquals(1, ledger.entries)
    }

    @Test
    fun aMaskedReferenceDoesNotSplitAPayment() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 700.0, t0, reference = "663664481234"))
        ledger.receive(notification(bankEmail, 700.0, t0 + 10 * minute, reference = "66366448XXXX"))

        assertEquals(1, ledger.entries)
    }

    @Test
    fun theSameNotificationAgainIsIgnored() {
        val ledger = Ledger()
        val sms = notification(bankSms, 500.0, t0, slot = "sms-thread", text = "Rs 500 debited from A/c XX1234")

        assertTrue(ledger.receive(sms) is DedupDecision.New)
        // Replayed after a restart, and delivered a second time a minute later.
        assertTrue(ledger.receive(sms) is DedupDecision.Ignore)
        assertTrue(ledger.receive(sms.copy(parsed = sms.parsed.copy(timestamp = t0 + minute))) is DedupDecision.Ignore)
        assertEquals(1, ledger.entries)
    }

    // ------------------------------------------------------------ two payments stay two

    @Test
    fun theSameAmountTwiceInAFewMinutesIsTwoPayments() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 20.0, t0, reference = "111111111111"))
        ledger.receive(notification(bankApp, 20.0, t0 + 10_000))
        ledger.receive(notification(bankSms, 20.0, t0 + 4 * minute, reference = "222222222222"))
        val secondAppReport = ledger.receive(notification(bankApp, 20.0, t0 + 4 * minute + 10_000))

        assertEquals("the app's second report belongs to the second payment", 2L, (secondAppReport as DedupDecision.Fold).entryId)
        assertEquals(2, ledger.entries)
    }

    @Test
    fun twoGooglePayNotificationsAreTwoPayments() {
        val ledger = Ledger()
        ledger.receive(notification(googlePay, 50.0, t0, slot = "gpay-1", text = "₹50 paid to Tea Stall"))
        ledger.receive(notification(googlePay, 50.0, t0 + 2 * minute, slot = "gpay-2", text = "₹50 paid to Tea Stall"))

        assertEquals(2, ledger.entries)
    }

    @Test
    fun twoDifferentUpiAppsAreTwoPayments() {
        val ledger = Ledger()
        ledger.receive(notification(googlePay, 50.0, t0))
        ledger.receive(notification(phonePe, 50.0, t0 + 3 * minute))

        assertEquals(2, ledger.entries)
    }

    @Test
    fun differentUpiReferencesAreTwoPayments() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 100.0, t0, reference = "432112345678"))
        ledger.receive(notification(paytm, 100.0, t0 + minute, reference = "432112349999"))

        assertEquals(2, ledger.entries)
    }

    @Test
    fun aLaterSmsFromTheSameBankIsANewPayment() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 100.0, t0))
        ledger.receive(notification(bankSms, 100.0, t0 + 60 * minute))
        val googlePayReport = ledger.receive(notification(googlePay, 100.0, t0 + 60 * minute + 5_000))

        assertEquals(2L, (googlePayReport as DedupDecision.Fold).entryId)
        assertEquals(2, ledger.entries)
    }

    @Test
    fun anInstantAppReportIsNotStretchedToALateWindow() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 300.0, t0))
        ledger.receive(notification(googlePay, 300.0, t0 + 40 * minute))

        assertEquals(2, ledger.entries)
    }

    @Test
    fun anExpenseAndAnIncomeOfTheSameAmountStaySeparate() {
        val ledger = Ledger()
        ledger.receive(notification(bankSms, 500.0, t0, type = TransactionType.EXPENSE))
        ledger.receive(notification(googlePay, 500.0, t0 + minute, type = TransactionType.INCOME))

        assertEquals(2, ledger.entries)
    }

    // ------------------------------------------------------------ history from before the upgrade

    @Test
    fun historyFromBeforeTheUpgradeKeepsTheSixMinuteRule() {
        fun legacyLedger() = Ledger().apply {
            history += ProcessedNotificationEntity(
                userId = 1,
                fingerprint = "NOREF_EXPENSE_250.00_cafe_4897",
                amount = 250.0,
                direction = TransactionType.EXPENSE.name,
                merchant = "Cafe",
                timestamp = t0
            )
        }

        val within = legacyLedger().receive(notification(googlePay, 250.0, t0 + 3 * minute))
        assertTrue(within is DedupDecision.Fold)
        assertNull((within as DedupDecision.Fold).entryId)

        assertTrue(legacyLedger().receive(notification(googlePay, 250.0, t0 + 7 * minute)) is DedupDecision.New)
    }

    // ------------------------------------------------------------ building blocks

    @Test
    fun referencesOnlyConflictWhenTheyAreTheSameKind() {
        assertTrue(TransactionDeduplicator.referencesConflict("432112345678", "432112349999"))
        assertTrue(TransactionDeduplicator.referencesConflict("T240601123456", "T240601999999"))
        assertFalse(TransactionDeduplicator.referencesConflict("432112345678", "T240601123456"))
        assertFalse(TransactionDeduplicator.referencesConflict("663664481234", "66366448XXXX"))
        assertFalse(TransactionDeduplicator.referencesConflict("432112345678", "432112345678"))
        assertFalse(TransactionDeduplicator.referencesConflict(null, "432112345678"))
    }

    @Test
    fun theNotificationsOwnTimeIsUsedWhenBelievable() {
        val posted = t0
        assertEquals(posted - 5 * minute, TransactionDeduplicator.eventTime(posted - 5 * minute, posted))
        assertEquals("not set", posted, TransactionDeduplicator.eventTime(0L, posted))
        assertEquals("in the future", posted, TransactionDeduplicator.eventTime(posted + 10 * minute, posted))
        assertEquals("days old", posted, TransactionDeduplicator.eventTime(posted - 3 * 24 * 60 * minute, posted))
    }

    @Test
    fun smsSendersAreRecognisedWhateverTheirHeaderPrefix() {
        val viaVodafone = NotificationSource.classify("com.google.android.apps.messaging", "msg", "VM-HDFCBK-S")
        val viaAirtel = NotificationSource.classify("com.google.android.apps.messaging", "msg", "AD-HDFCBK")
        val phonePeSms = NotificationSource.classify("com.google.android.apps.messaging", "msg", "VM-PHONPE-T")

        assertEquals(SourceKind.SMS, viaVodafone.kind)
        assertEquals(viaVodafone.key, viaAirtel.key)
        assertNotEquals(viaVodafone.key, phonePeSms.key)
        assertEquals(SourceKind.EMAIL, bankEmail.kind)
        assertEquals(SourceKind.UPI_APP, googlePay.kind)
        assertEquals(SourceKind.OTHER, bankApp.kind)
        assertEquals(SourceKind.UPI_APP, NotificationSource.kindOf(phonePe.key))
        assertNull(NotificationSource.kindOf(""))
    }

    @Test
    fun aNotificationKeepsItsIdentityOnlyWhileItsSlotAndTextStayTheSame() {
        val identity = TransactionDeduplicator.notificationIdentity("slot-1", "HDFC Bank", "Rs 500 debited", null)

        assertEquals(identity, TransactionDeduplicator.notificationIdentity("slot-1", "HDFC Bank", "Rs 500 debited", null))
        assertNotEquals(identity, TransactionDeduplicator.notificationIdentity("slot-2", "HDFC Bank", "Rs 500 debited", null))
        assertNotEquals(identity, TransactionDeduplicator.notificationIdentity("slot-1", "HDFC Bank", "Rs 600 debited", null))
    }
}
