package com.example.service

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ExpenseEntity
import com.example.data.local.entities.IncomeEntity
import com.example.data.local.entities.ProcessedNotificationEntity
import com.example.data.model.TransactionType

/**
 * Writes payments read from notifications to the ledger: once each, however many apps report them.
 */
object DetectedTransactionRecorder {

    /** Payment method on entries created from notifications. */
    const val AUTO_PAYMENT_METHOD = "notification_auto"

    private const val AUTO_CATEGORY = "Auto"

    sealed interface Outcome {
        val reason: String

        /** A new ledger entry was created. */
        data class Recorded(val entryId: Long, override val reason: String) : Outcome

        /** Another report of a payment already in the ledger; the ledger is unchanged. */
        data class Merged(val entryId: Long?, override val reason: String) : Outcome

        /** The same notification again; nothing was written. */
        data class Ignored(override val reason: String) : Outcome
    }

    /** Decides and writes in one database transaction, so a payment is never half-recorded. */
    suspend fun record(database: AppDatabase, userId: Long, incoming: IncomingNotification): Outcome =
        database.withTransaction {
            when (val decision = TransactionDeduplicator.resolve(database, userId, incoming)) {
                is DedupDecision.Ignore -> Outcome.Ignored(decision.reason)
                is DedupDecision.Fold -> {
                    // Kept, so this source counts as having reported the payment and later reports
                    // of it still find it.
                    database.processedNotificationDao().insert(incoming.toRecord(userId, decision.entryId))
                    Outcome.Merged(decision.entryId, decision.reason)
                }
                is DedupDecision.New -> {
                    val entryId = insertLedgerEntry(database, userId, incoming.parsed)
                    database.processedNotificationDao().insert(incoming.toRecord(userId, entryId))
                    Outcome.Recorded(entryId, decision.reason)
                }
            }
        }

    private suspend fun insertLedgerEntry(
        database: AppDatabase,
        userId: Long,
        parsed: ParsedNotificationTransaction
    ): Long {
        val categories = database.categoryDao()
        categories.cleanupDuplicateAutoCategories(userId)
        val hasAutoCategory = categories.getCustomCategoriesListForUser(userId)
            .any { it.name.equals(AUTO_CATEGORY, ignoreCase = true) }
        if (!hasAutoCategory) {
            categories.insertCategory(
                CategoryEntity(userId = userId, name = AUTO_CATEGORY, emoji = "🤖", type = "EXPENSE", colorHex = "#6366F1")
            )
        }

        val notes = if (!parsed.referenceId.isNullOrBlank()) "Ref: ${parsed.referenceId}" else "Auto-detected from notification"
        val transactions = database.transactionDao()
        return if (parsed.type == TransactionType.EXPENSE) {
            transactions.insertExpense(
                ExpenseEntity(
                    userId = userId,
                    title = parsed.merchantOrSender,
                    amount = parsed.amount,
                    category = AUTO_CATEGORY,
                    date = parsed.timestamp,
                    paymentMethod = AUTO_PAYMENT_METHOD,
                    notes = notes
                )
            )
        } else {
            transactions.insertIncome(
                IncomeEntity(
                    userId = userId,
                    title = parsed.merchantOrSender,
                    amount = parsed.amount,
                    category = AUTO_CATEGORY,
                    date = parsed.timestamp,
                    paymentMethod = AUTO_PAYMENT_METHOD,
                    notes = notes
                )
            )
        }
    }

    private fun IncomingNotification.toRecord(userId: Long, entryId: Long?) = ProcessedNotificationEntity(
        userId = userId,
        fingerprint = identity,
        referenceId = parsed.referenceId,
        amount = parsed.amount,
        direction = parsed.type.name,
        merchant = parsed.merchantOrSender,
        packageSource = source.packageName,
        timestamp = parsed.timestamp,
        entryId = entryId,
        sourceKey = source.key
    )
}
