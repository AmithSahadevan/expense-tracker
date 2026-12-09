package com.example.service

import android.app.Notification
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ProcessedNotificationEntity
import com.example.data.model.TransactionType
import java.security.MessageDigest
import kotlin.math.abs

/** What kind of app a notification came from, which decides how late its alerts can arrive. */
enum class SourceKind {
    /** Text messages, such as bank SMS. These can arrive well after the payment. */
    SMS,

    /** Email alerts, which often arrive minutes to hours after the payment. */
    EMAIL,

    /** A UPI app the payment was made in. A payment goes through one such app, never two. */
    UPI_APP,

    /** Anything else, such as a bank's own app. */
    OTHER;

    /** Alerts of this kind can lag well behind the payment. */
    val arrivesLate: Boolean get() = this == SMS || this == EMAIL
}

/**
 * Who reported a payment. One source never reports the same payment twice, so a second report from
 * the same source is a second payment. SMS and email apps carry many senders, so for them the
 * sender is part of the source: a bank's SMS and a PhonePe SMS in one messaging app are two sources.
 */
data class NotificationSource(val kind: SourceKind, val packageName: String, val sender: String = "") {

    /** Stored with every processed notification as [ProcessedNotificationEntity.sourceKey]. */
    val key: String get() = "${kind.name}|$packageName|$sender"

    companion object {
        private val WHITESPACE = Regex("\\s+")
        private val SMS_HEADER_PREFIX = Regex("^[a-z]{2}-")
        private val SMS_HEADER_SUFFIX = Regex("-[stpg]$")

        // UPI apps that always pay through their own UPI handle. Apps that hand a payment over to
        // another UPI app (shopping and bill-payment apps) are left out on purpose: both would notify.
        private val UPI_APPS = setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp" // BHIM
        )

        private val SMS_APPS = setOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms", // AOSP, MIUI and HyperOS
            "com.microsoft.android.smsorganizer",
            "com.truecaller"
        )

        private val EMAIL_APPS = setOf(
            "com.google.android.gm",
            "com.google.android.gm.lite",
            "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail",
            "com.samsung.android.email.provider",
            "ch.protonmail.android"
        )

        fun classify(packageName: String, category: String?, title: String?): NotificationSource {
            val kind = when {
                packageName in UPI_APPS -> SourceKind.UPI_APP
                category == Notification.CATEGORY_EMAIL || packageName in EMAIL_APPS -> SourceKind.EMAIL
                category == Notification.CATEGORY_MESSAGE || packageName in SMS_APPS -> SourceKind.SMS
                else -> SourceKind.OTHER
            }
            // For SMS and email the notification title is the sender.
            val sender = if (kind.arrivesLate) normalizeSender(title) else ""
            return NotificationSource(kind, packageName, sender)
        }

        /** The kind recorded in a stored [key], or null for rows stored before sources were kept. */
        fun kindOf(key: String): SourceKind? =
            SourceKind.entries.firstOrNull { it.name == key.substringBefore('|') }

        /** "VM-HDFCBK-S" and "AD-HDFCBK" are the same bank: the operator prefix and DLT suffix vary per SMS. */
        internal fun normalizeSender(title: String?): String =
            title.orEmpty().trim().lowercase().replace(WHITESPACE, " ")
                .replace(SMS_HEADER_PREFIX, "")
                .replace(SMS_HEADER_SUFFIX, "")
    }
}

/** A notification the parser read a payment from, ready to be checked against what is recorded. */
data class IncomingNotification(
    val parsed: ParsedNotificationTransaction,
    val source: NotificationSource,
    /** See [TransactionDeduplicator.notificationIdentity]. */
    val identity: String
)

sealed interface DedupDecision {
    val reason: String

    /** The same notification again (re-posted, replayed, delivered twice): nothing to record. */
    data class Ignore(override val reason: String) : DedupDecision

    /** Another report of a payment already recorded. [entryId] is null only for history from before version 11. */
    data class Fold(val entryId: Long?, override val reason: String) : DedupDecision

    /** A payment not seen before. */
    data class New(override val reason: String) : DedupDecision
}

/**
 * One payment usually produces several notifications: the bank's SMS, the UPI app, an email alert,
 * sometimes a caller-ID app. They word the merchant differently and arrive at different times, so
 * each new notification is matched against the payments already recorded rather than against
 * single notifications, and the rule that makes this safe is that a source reports a payment once.
 */
object TransactionDeduplicator {

    /** How far apart two reports of one payment can be when the new one isn't an SMS or email. */
    const val SAME_PAYMENT_WINDOW_MS = 15 * 60 * 1000L

    /** SMS and email alerts can lag the payment by hours. */
    const val LATE_ALERT_WINDOW_MS = 3 * 60 * 60 * 1000L

    /** The same notification posted again within this long is ignored. */
    const val REPOST_WINDOW_MS = 15 * 60 * 1000L

    /** History from before version 11 isn't linked to payments and keeps the previous rule. */
    private const val LEGACY_WINDOW_MS = 6 * 60 * 1000L

    /** A manual entry is timestamped by hand, so it is matched over a much wider window. */
    private const val MANUAL_ENTRY_WINDOW_MS = 12 * 60 * 60 * 1000L

    /** A manual entry this close to the notification is taken to be the same payment. */
    private const val JUST_ENTERED_WINDOW_MS = 6 * 60 * 1000L

    /** A notification's own timestamp is trusted up to this long before it was posted... */
    private const val MAX_EVENT_AGE_MS = 24 * 60 * 60 * 1000L

    /** ...and this long after, to allow for clock differences. */
    private const val MAX_CLOCK_SKEW_MS = 60 * 1000L

    private const val AMOUNT_TOLERANCE = 0.01
    private const val AUTO_SOURCE = "notification_auto"

    /**
     * When the payment happened as far as the notification can tell: its own timestamp (the SMS or
     * email time, which stays the same when the notification is re-posted) when that is believable,
     * otherwise when it was posted.
     */
    fun eventTime(notificationWhen: Long, postTime: Long): Long =
        if (notificationWhen in (postTime - MAX_EVENT_AGE_MS)..(postTime + MAX_CLOCK_SKEW_MS)) notificationWhen else postTime

    /** Identifies one notification across re-posts and replays: the slot it occupies plus its text. */
    fun notificationIdentity(notificationKey: String, title: String?, text: String?, bigText: String?): String {
        val content = listOf(notificationKey, title.orEmpty(), text.orEmpty(), bigText.orEmpty()).joinToString("\u0000")
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        return "N_" + digest.take(16).joinToString("") { "%02x".format(it) }
    }

    /**
     * Whether [incoming] is a payment not recorded yet, another report of one that is, or a
     * notification already handled. Reads the notification history, and for a payment that would
     * be new, the entries typed in by hand.
     */
    suspend fun resolve(database: AppDatabase, userId: Long, incoming: IncomingNotification): DedupDecision {
        val parsed = incoming.parsed
        val history = database.processedNotificationDao()
        val reference = parsed.referenceId?.trim()?.takeIf { it.isNotEmpty() }
        val decision = decide(
            incoming = incoming,
            candidates = history.findMatchingNotifications(
                userId = userId,
                direction = parsed.type.name,
                amount = parsed.amount,
                minTimestamp = parsed.timestamp - LATE_ALERT_WINDOW_MS,
                maxTimestamp = parsed.timestamp + LATE_ALERT_WINDOW_MS
            ),
            referenceMatch = reference?.let { history.findByReferenceId(userId, it, parsed.type.name) }
        )
        if (decision !is DedupDecision.New) return decision
        val manualEntry = findManualEntry(userId, parsed, reference, database) ?: return decision
        return DedupDecision.Fold(manualEntry, "matches a transaction entered by hand")
    }

    /**
     * The rules, first match wins. [candidates] are earlier notifications of the same user around
     * the same time; amount, direction and time are checked here, so passing more is harmless.
     * [referenceMatch] is an earlier notification quoting the same reference ID, at any age.
     */
    fun decide(
        incoming: IncomingNotification,
        candidates: List<ProcessedNotificationEntity>,
        referenceMatch: ProcessedNotificationEntity? = null
    ): DedupDecision {
        val parsed = incoming.parsed
        val time = parsed.timestamp
        val sameAmount = candidates.filter {
            it.direction == parsed.type.name && abs(it.amount - parsed.amount) < AMOUNT_TOLERANCE
        }

        // 1. The same notification again: a re-post, a replay after a restart, an SMS delivered twice.
        val seenBefore = sameAmount.any {
            it.sourceKey == incoming.source.key && it.fingerprint == incoming.identity &&
                abs(it.timestamp - time) <= REPOST_WINDOW_MS
        }
        if (seenBefore) return DedupDecision.Ignore("this notification was already processed")

        // 2. The same reference ID is the same payment, however late it is reported.
        if (referenceMatch != null) {
            return DedupDecision.Fold(referenceMatch.entryId, "same reference ${referenceMatch.referenceId}")
        }

        // 3. A recorded payment, close in time, that this notification can belong to. The closest wins.
        val window = if (incoming.source.kind.arrivesLate) LATE_ALERT_WINDOW_MS else SAME_PAYMENT_WINDOW_MS
        val payment = sameAmount
            .filter { it.entryId != null }
            .groupBy { it.entryId!! }
            .mapNotNull { (entryId, reports) ->
                // Measured from the payment's first report, so a chain of reports can't stretch the window.
                val distance = abs(time - reports.minOf { it.timestamp })
                if (distance <= window && canJoin(incoming, reports)) entryId to distance else null
            }
            .minByOrNull { it.second }
        if (payment != null) {
            return DedupDecision.Fold(payment.first, "same payment reported by another source")
        }

        // 4. History from before version 11 isn't linked to payments, so it keeps the previous rule.
        val legacy = sameAmount.firstOrNull {
            it.entryId == null && abs(it.timestamp - time) <= LEGACY_WINDOW_MS &&
                !bothReferencedAndDifferent(it.referenceId, parsed.referenceId)
        }
        if (legacy != null) return DedupDecision.Fold(null, "same amount as an earlier notification")

        return DedupDecision.New("no earlier report of this payment")
    }

    /** Whether [incoming] can be one more report of the payment that [reports] describe. */
    private fun canJoin(incoming: IncomingNotification, reports: List<ProcessedNotificationEntity>): Boolean {
        val source = incoming.source
        return reports.none { report ->
            // A source reports each payment once, so its second report is a second payment.
            report.sourceKey == source.key ||
                // A payment is made in one UPI app, so a report from another one is another payment.
                (source.kind == SourceKind.UPI_APP && NotificationSource.kindOf(report.sourceKey) == SourceKind.UPI_APP) ||
                referencesConflict(report.referenceId, incoming.parsed.referenceId)
        }
    }

    /**
     * Two references contradict each other only when they are the same kind of ID. Two different
     * 12-digit UPI references are two payments, but a bank's UPI reference and PhonePe's own
     * "T…" transaction ID can describe the same one.
     */
    fun referencesConflict(a: String?, b: String?): Boolean {
        val first = a?.trim()?.uppercase().orEmpty()
        val second = b?.trim()?.uppercase().orEmpty()
        if (first.isEmpty() || second.isEmpty() || first == second) return false
        return referenceKind(first) == referenceKind(second)
    }

    /** "D12" for a 12-digit number, "AT13" for "T240601123456": the letters it starts with, and its length. */
    private fun referenceKind(reference: String): String =
        if (reference.all { it.isDigit() }) "D${reference.length}"
        else "A${reference.takeWhile { it.isLetter() }}${reference.length}"

    /** The rule before version 11: any two references that differ meant two payments. */
    private fun bothReferencedAndDifferent(a: String?, b: String?): Boolean {
        val first = a?.trim()
        val second = b?.trim()
        return !first.isNullOrEmpty() && !second.isNullOrEmpty() && !first.equals(second, ignoreCase = true)
    }

    private class LedgerEntry(val id: Long, val amount: Double, val date: Long, val title: String, val notes: String)

    /** The id of a hand-typed ledger entry that looks like this payment, or null. */
    private suspend fun findManualEntry(
        userId: Long,
        parsed: ParsedNotificationTransaction,
        refId: String?,
        database: AppDatabase
    ): Long? {
        val txDao = database.transactionDao()
        val minDate = parsed.timestamp - MANUAL_ENTRY_WINDOW_MS
        val maxDate = parsed.timestamp + MANUAL_ENTRY_WINDOW_MS

        // Entries this service created are covered by the notification history, so only entries
        // typed in by hand are compared here.
        val entries = if (parsed.type == TransactionType.EXPENSE) {
            txDao.getExpensesInRange(userId, minDate, maxDate)
                .filter { it.paymentMethod != AUTO_SOURCE }
                .map { LedgerEntry(it.id, it.amount, it.date, it.title, it.notes) }
        } else {
            txDao.getIncomeInRange(userId, minDate, maxDate)
                .filter { it.paymentMethod != AUTO_SOURCE }
                .map { LedgerEntry(it.id, it.amount, it.date, it.title, it.notes) }
        }

        return entries
            .filter { entry ->
                if (abs(entry.amount - parsed.amount) >= AMOUNT_TOLERANCE) return@filter false
                val timeDiff = abs(entry.date - parsed.timestamp)
                val notesHaveRef = !refId.isNullOrBlank() && entry.notes.contains(refId, ignoreCase = true)
                val justEntered = timeDiff <= JUST_ENTERED_WINDOW_MS
                val sameMerchantSameDay =
                    timeDiff <= MANUAL_ENTRY_WINDOW_MS && isMerchantSimilar(entry.title, parsed.merchantOrSender)
                notesHaveRef || justEntered || sameMerchantSameDay
            }
            .minByOrNull { abs(it.date - parsed.timestamp) }
            ?.id
    }

    private fun isMerchantSimilar(m1: String, m2: String): Boolean {
        val norm1 = normalize(m1)
        val norm2 = normalize(m2)
        // An unknown merchant tells us nothing, so it must not count as a match on its own.
        if (norm1.isEmpty() || norm2.isEmpty()) return false
        if (norm1 == norm2) return true
        // Require some substance before treating one name as contained in the other, otherwise
        // short fragments match almost anything.
        val shorter = if (norm1.length <= norm2.length) norm1 else norm2
        if (shorter.length < 4) return false
        return norm1.contains(norm2) || norm2.contains(norm1)
    }

    private fun normalize(value: String): String =
        value.lowercase().replace(Regex("[^a-z0-9]"), "")
}
