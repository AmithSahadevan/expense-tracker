package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.dao.BudgetDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.MoneyFlowDao
import com.example.data.local.dao.SavingsDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.UserDao
import com.example.data.local.dao.WishlistDao
import com.example.data.local.entities.BudgetEntity
import com.example.data.local.entities.BudgetScope
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ExpenseEntity
import com.example.data.local.entities.GoalContributionEntity
import com.example.data.local.entities.IncomeEntity
import com.example.data.local.entities.MoneyFlowEntity
import com.example.data.local.entities.SavingsActionType
import com.example.data.local.entities.SavingsEntity
import com.example.data.local.entities.SavingsGoalEntity
import com.example.data.local.entities.SavingsTransactionEntity
import com.example.data.local.entities.WishlistItemEntity
import com.example.data.model.BudgetInput
import com.example.data.model.MoneyFlowInput
import com.example.data.model.SavingsGoalInput
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.data.model.UserDataBackup
import com.example.data.model.WishlistItemInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class ExpenseTrackerRepository(private val database: AppDatabase) {
    private val transactionDao: TransactionDao = database.transactionDao()
    private val savingsDao: SavingsDao = database.savingsDao()
    private val moneyFlowDao: MoneyFlowDao = database.moneyFlowDao()
    private val wishlistDao: WishlistDao = database.wishlistDao()
    private val budgetDao: BudgetDao = database.budgetDao()
    private val userDao: UserDao = database.userDao()
    private val categoryDao: CategoryDao = database.categoryDao()

    // --- Unified Transactions Flow (Isolated by User) ---
    fun getTransactionsForUser(userId: Long): Flow<List<TransactionItem>> {
        return combine(
            transactionDao.getExpensesForUser(userId),
            transactionDao.getIncomeForUser(userId)
        ) { expenses, incomeList ->
            val expenseItems = expenses.map {
                TransactionItem(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    amount = it.amount,
                    type = TransactionType.EXPENSE,
                    category = it.category,
                    date = it.date,
                    notes = it.notes,
                    paymentMethod = it.paymentMethod,
                    recurrence = it.recurrence
                )
            }
            val incomeItems = incomeList.map {
                TransactionItem(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    amount = it.amount,
                    type = TransactionType.INCOME,
                    category = it.category,
                    date = it.date,
                    notes = it.notes,
                    paymentMethod = it.paymentMethod,
                    recurrence = it.recurrence
                )
            }
            (expenseItems + incomeItems).sortedByDescending { it.date }
        }
    }

    fun getTotalIncomeForUser(userId: Long): Flow<Double> {
        return transactionDao.getTotalIncomeForUser(userId).map { it ?: 0.0 }
    }

    fun getTotalExpenseForUser(userId: Long): Flow<Double> {
        return transactionDao.getTotalExpensesForUser(userId).map { it ?: 0.0 }
    }

    suspend fun addExpense(
        userId: Long,
        title: String,
        amount: Double,
        category: String,
        date: Long = System.currentTimeMillis(),
        notes: String = "",
        paymentMethod: String = "CARD",
        recurrence: String = "NONE"
    ): Long = withContext(Dispatchers.IO) {
        val entity = ExpenseEntity(
            userId = userId,
            title = title,
            amount = amount,
            category = category,
            date = date,
            notes = notes,
            paymentMethod = paymentMethod,
            recurrence = recurrence
        )
        transactionDao.insertExpense(entity)
    }

    suspend fun addIncome(
        userId: Long,
        title: String,
        amount: Double,
        category: String,
        date: Long = System.currentTimeMillis(),
        notes: String = "",
        paymentMethod: String = "BANK",
        recurrence: String = "NONE"
    ): Long = withContext(Dispatchers.IO) {
        val entity = IncomeEntity(
            userId = userId,
            title = title,
            amount = amount,
            category = category,
            date = date,
            notes = notes,
            paymentMethod = paymentMethod,
            recurrence = recurrence
        )
        transactionDao.insertIncome(entity)
    }

    /**
     * Saves an edit to the ledger entry [originalId] of [originalType].
     *
     * Expenses and income are separate tables with their own id sequences, so an id only means
     * something together with its type. Changing the type therefore moves the entry: it is removed
     * from one table and re-created in the other, in a single transaction. (Updating the other
     * table by the old id would overwrite whichever unrelated entry happens to share that id.)
     *
     * Returns the entry as saved, carrying its new id if it moved, or null when the original no
     * longer exists or belongs to another user.
     */
    suspend fun updateTransaction(
        userId: Long,
        originalId: Long,
        originalType: TransactionType,
        type: TransactionType,
        title: String,
        amount: Double,
        category: String,
        date: Long,
        notes: String = "",
        paymentMethod: String = "CARD",
        recurrence: String = "NONE"
    ): TransactionItem? = database.withTransaction {
        // When it was first recorded survives the edit, including a move between tables.
        val createdAt = when (originalType) {
            TransactionType.EXPENSE -> transactionDao.getExpenseById(originalId, userId)?.createdAt
            TransactionType.INCOME -> transactionDao.getIncomeById(originalId, userId)?.createdAt
        } ?: return@withTransaction null

        fun expense(id: Long) = ExpenseEntity(
            id = id, userId = userId, title = title, amount = amount, category = category, date = date,
            recurrence = recurrence, paymentMethod = paymentMethod, notes = notes, createdAt = createdAt
        )
        fun income(id: Long) = IncomeEntity(
            id = id, userId = userId, title = title, amount = amount, category = category, date = date,
            recurrence = recurrence, paymentMethod = paymentMethod, notes = notes, createdAt = createdAt
        )

        val savedId = when {
            type == originalType && type == TransactionType.EXPENSE -> {
                transactionDao.updateExpense(expense(originalId))
                originalId
            }
            type == originalType -> {
                transactionDao.updateIncome(income(originalId))
                originalId
            }
            type == TransactionType.EXPENSE -> {
                transactionDao.deleteIncome(originalId, userId)
                transactionDao.insertExpense(expense(id = 0))
            }
            else -> {
                transactionDao.deleteExpense(originalId, userId)
                transactionDao.insertIncome(income(id = 0))
            }
        }

        TransactionItem(
            id = savedId,
            userId = userId,
            title = title,
            amount = amount,
            type = type,
            category = category,
            date = date,
            notes = notes,
            paymentMethod = paymentMethod,
            recurrence = recurrence
        )
    }

    suspend fun updateSalaryAndPayday(userId: Long, salary: Double, payday: Int) = withContext(Dispatchers.IO) {
        userDao.updateSalaryAndPayday(userId, salary, payday)
    }

    suspend fun updateCurrency(userId: Long, symbol: String) = withContext(Dispatchers.IO) {
        userDao.updateCurrency(userId, symbol)
    }

    // --- Custom Categories ---
    fun getCustomCategoriesForUser(userId: Long): Flow<List<CategoryEntity>> =
        categoryDao.getCustomCategoriesForUser(userId).map { list ->
            list.filter { !it.name.equals("Auto", ignoreCase = true) }
                .distinctBy { it.name.lowercase() }
        }

    suspend fun addCustomCategory(
        userId: Long,
        name: String,
        emoji: String = "🏷️",
        type: String = "EXPENSE",
        colorHex: String = "#6366F1"
    ): Long = withContext(Dispatchers.IO) {
        if (name.trim().equals("Auto", ignoreCase = true)) {
            return@withContext -1L
        }
        categoryDao.insertCategory(
            CategoryEntity(
                userId = userId,
                name = name,
                emoji = emoji,
                type = type,
                colorHex = colorHex
            )
        )
    }

    suspend fun deleteCustomCategory(userId: Long, id: Long) = withContext(Dispatchers.IO) {
        categoryDao.deleteCategory(id, userId)
    }

    suspend fun deleteTransaction(userId: Long, id: Long, type: TransactionType) = withContext(Dispatchers.IO) {
        if (type == TransactionType.EXPENSE) {
            transactionDao.deleteExpense(id, userId)
        } else {
            transactionDao.deleteIncome(id, userId)
        }
    }

    // --- Savings ---
    fun getSavingsForUser(userId: Long): Flow<List<SavingsEntity>> =
        savingsDao.getSavingsForUser(userId)

    fun getSavingsGoalsForUser(userId: Long): Flow<List<SavingsGoalEntity>> =
        savingsDao.getSavingsGoalsForUser(userId)

    fun getTotalSavingsForUser(userId: Long): Flow<Double> =
        savingsDao.getTotalSavingsForUser(userId).map { it ?: 0.0 }

    fun getSavingsTransactionsForUser(userId: Long): Flow<List<SavingsTransactionEntity>> =
        savingsDao.getSavingsTransactionsForUser(userId)

    suspend fun addSavingsTransaction(
        userId: Long,
        savingsType: String,
        transactionType: String,
        amount: Double,
        title: String,
        notes: String = "",
        date: Long = System.currentTimeMillis(),
        affectsAvailableMoney: Boolean = true
    ): Long = withContext(Dispatchers.IO) {
        savingsDao.insertSavingsTransaction(
            SavingsTransactionEntity(
                userId = userId,
                savingsType = savingsType,
                transactionType = transactionType,
                amount = amount,
                title = title,
                notes = notes,
                date = date,
                affectsAvailableMoney = affectsAvailableMoney
            )
        )
    }

    /** Returns false if the record does not exist or belongs to another user. */
    suspend fun updateSavingsTransaction(
        userId: Long,
        id: Long,
        savingsType: String,
        transactionType: String,
        amount: Double,
        title: String,
        notes: String = "",
        date: Long = System.currentTimeMillis(),
        affectsAvailableMoney: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = savingsDao.getSavingsTransactionById(id, userId) ?: return@withContext false
        savingsDao.updateSavingsTransaction(
            existing.copy(
                savingsType = savingsType,
                transactionType = transactionType,
                amount = amount,
                title = title,
                notes = notes,
                date = date,
                affectsAvailableMoney = affectsAvailableMoney
            )
        )
        true
    }

    suspend fun deleteSavingsTransaction(userId: Long, id: Long) = withContext(Dispatchers.IO) {
        savingsDao.deleteSavingsTransaction(id, userId)
    }

    // --- Savings goals ---
    fun getGoalContributionsForUser(userId: Long): Flow<List<GoalContributionEntity>> =
        savingsDao.getGoalContributionsForUser(userId)

    suspend fun addSavingsGoal(
        userId: Long,
        input: SavingsGoalInput,
        startingAmount: Double = 0.0
    ): Long = withContext(Dispatchers.IO) {
        val goalId = savingsDao.insertSavingsGoal(
            SavingsGoalEntity(
                userId = userId,
                title = input.title,
                goalAmount = input.targetAmount,
                savedAmount = 0.0,
                targetDate = input.targetDate,
                emoji = input.emoji,
                notes = input.description
            )
        )
        // Money the goal starts with is logged like any other contribution, so the ledger
        // stays the single source of truth for what a goal holds.
        if (startingAmount > 0) {
            savingsDao.insertGoalContribution(
                GoalContributionEntity(
                    userId = userId,
                    goalId = goalId,
                    transactionType = SavingsActionType.DEPOSIT,
                    amount = startingAmount,
                    note = "Starting amount"
                )
            )
        }
        goalId
    }

    /** Returns false if the goal does not exist or belongs to another user. */
    suspend fun updateSavingsGoal(
        userId: Long,
        id: Long,
        input: SavingsGoalInput
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = savingsDao.getSavingsGoalById(id, userId) ?: return@withContext false
        savingsDao.updateSavingsGoal(
            existing.copy(
                title = input.title,
                goalAmount = input.targetAmount,
                targetDate = input.targetDate,
                emoji = input.emoji,
                notes = input.description
            )
        )
        true
    }

    suspend fun deleteSavingsGoal(userId: Long, id: Long) = withContext(Dispatchers.IO) {
        savingsDao.deleteContributionsForGoal(id, userId)
        savingsDao.deleteSavingsGoal(id, userId)
    }

    suspend fun addGoalContribution(
        userId: Long,
        goalId: Long,
        transactionType: String,
        amount: Double,
        note: String = "",
        date: Long = System.currentTimeMillis()
    ): Long = withContext(Dispatchers.IO) {
        savingsDao.insertGoalContribution(
            GoalContributionEntity(
                userId = userId,
                goalId = goalId,
                transactionType = transactionType,
                amount = amount,
                note = note,
                date = date
            )
        )
    }

    suspend fun deleteGoalContribution(userId: Long, id: Long) = withContext(Dispatchers.IO) {
        savingsDao.deleteGoalContribution(id, userId)
    }

    // --- Money Flow (Debts / IOUs) ---
    fun getMoneyFlowsForUser(userId: Long): Flow<List<MoneyFlowEntity>> =
        moneyFlowDao.getMoneyFlowsForUser(userId)

    suspend fun addMoneyFlow(userId: Long, input: MoneyFlowInput): Long = withContext(Dispatchers.IO) {
        moneyFlowDao.insertMoneyFlow(
            MoneyFlowEntity(
                userId = userId,
                personName = input.personName,
                direction = input.direction,
                amount = input.amount,
                date = input.date,
                dueDate = input.dueDate,
                notes = input.notes
            )
        )
    }

    /** Returns false if the record does not exist or belongs to another user. */
    suspend fun updateMoneyFlow(userId: Long, id: Long, input: MoneyFlowInput): Boolean = withContext(Dispatchers.IO) {
        val existing = moneyFlowDao.getMoneyFlowById(id, userId) ?: return@withContext false
        moneyFlowDao.updateMoneyFlow(
            existing.copy(
                personName = input.personName,
                direction = input.direction,
                amount = input.amount,
                date = input.date,
                dueDate = input.dueDate,
                notes = input.notes
            )
        )
        true
    }

    suspend fun setMoneyFlowSettled(userId: Long, id: Long, settled: Boolean) = withContext(Dispatchers.IO) {
        moneyFlowDao.setSettled(id, userId, settled)
    }

    suspend fun deleteMoneyFlow(userId: Long, id: Long) = withContext(Dispatchers.IO) {
        moneyFlowDao.deleteMoneyFlow(id, userId)
    }

    // --- Wishlist ---
    fun getWishlistForUser(userId: Long): Flow<List<WishlistItemEntity>> =
        wishlistDao.getWishlistForUser(userId)

    suspend fun addWishlistItem(userId: Long, input: WishlistItemInput): Long = withContext(Dispatchers.IO) {
        wishlistDao.insertWishlistItem(
            WishlistItemEntity(
                userId = userId,
                title = input.title,
                estimatedCost = input.price,
                priority = input.priority,
                url = input.url,
                notes = input.notes,
                imageUrl = input.imageUrl,
                store = input.store,
                description = input.description,
                dateAdded = input.dateAdded,
                targetPurchaseDate = input.targetPurchaseDate
            )
        )
    }

    /** Returns false if the item does not exist or belongs to another user. */
    suspend fun updateWishlistItem(userId: Long, id: Long, input: WishlistItemInput): Boolean = withContext(Dispatchers.IO) {
        val existing = wishlistDao.getWishlistItemById(id, userId) ?: return@withContext false
        wishlistDao.updateWishlistItem(
            existing.copy(
                title = input.title,
                estimatedCost = input.price,
                priority = input.priority,
                url = input.url,
                notes = input.notes,
                imageUrl = input.imageUrl,
                store = input.store,
                description = input.description,
                dateAdded = input.dateAdded,
                targetPurchaseDate = input.targetPurchaseDate
            )
        )
        true
    }

    suspend fun deleteWishlistItem(userId: Long, id: Long) = withContext(Dispatchers.IO) {
        wishlistDao.deleteWishlistItem(id, userId)
    }

    suspend fun toggleWishlistPurchased(userId: Long, id: Long, isPurchased: Boolean) = withContext(Dispatchers.IO) {
        wishlistDao.setPurchased(id, userId, isPurchased)
    }

    // --- Budgets ---
    fun getBudgetsForUser(userId: Long): Flow<List<BudgetEntity>> =
        budgetDao.getBudgetsForUser(userId)

    suspend fun addBudget(userId: Long, input: BudgetInput): Long = withContext(Dispatchers.IO) {
        budgetDao.insertBudget(
            BudgetEntity(
                userId = userId,
                category = if (input.isOverall) BudgetScope.OVERALL else input.category,
                allocatedAmount = input.allocatedAmount,
                scope = input.scope
            )
        )
    }

    /** Returns false if the budget does not exist or belongs to another user. */
    suspend fun updateBudget(userId: Long, id: Long, input: BudgetInput): Boolean = withContext(Dispatchers.IO) {
        val existing = budgetDao.getBudgetById(id, userId) ?: return@withContext false
        budgetDao.updateBudget(
            existing.copy(
                category = if (input.isOverall) BudgetScope.OVERALL else input.category,
                allocatedAmount = input.allocatedAmount,
                scope = input.scope
            )
        )
        true
    }

    suspend fun deleteBudget(userId: Long, id: Long) = withContext(Dispatchers.IO) {
        budgetDao.deleteBudget(id, userId)
    }

    // --- Data Portability (Backup / Restore) ---
    suspend fun getUserDataForBackup(userId: Long): UserDataBackup = withContext(Dispatchers.IO) {
        UserDataBackup(
            user = userDao.findUserById(userId),
            income = transactionDao.getIncomeListForUser(userId),
            expenses = transactionDao.getExpensesListForUser(userId),
            savingsTransactions = savingsDao.getSavingsTransactionsListForUser(userId),
            savingsGoals = savingsDao.getSavingsGoalsListForUser(userId),
            goalContributions = savingsDao.getGoalContributionsListForUser(userId),
            moneyFlows = moneyFlowDao.getMoneyFlowsListForUser(userId),
            wishlistItems = wishlistDao.getWishlistListForUser(userId),
            budgets = budgetDao.getBudgetsListForUser(userId),
            customCategories = categoryDao.getCustomCategoriesListForUser(userId)
        )
    }

    /**
     * Adds a backup's records to [userId]'s data.
     *
     * Everything is written in one transaction, so a file that fails halfway leaves nothing behind.
     * Records already present are skipped, which makes importing the same backup twice harmless
     * instead of doubling every entry. Records are compared without their row id and owner, the
     * two fields that differ between devices; everything else, creation time included, must match.
     */
    suspend fun restoreUserDataFromBackup(userId: Long, backup: UserDataBackup): Unit = database.withTransaction {
        val income = transactionDao.getIncomeListForUser(userId).mapTo(HashSet()) { it.copy(id = 0, userId = 0) }
        backup.income.forEach {
            if (income.add(it.copy(id = 0, userId = 0))) transactionDao.insertIncome(it.copy(id = 0, userId = userId))
        }
        val expenses = transactionDao.getExpensesListForUser(userId).mapTo(HashSet()) { it.copy(id = 0, userId = 0) }
        backup.expenses.forEach {
            if (expenses.add(it.copy(id = 0, userId = 0))) transactionDao.insertExpense(it.copy(id = 0, userId = userId))
        }

        val savings = savingsDao.getSavingsTransactionsListForUser(userId).mapTo(HashSet()) { it.copy(id = 0, userId = 0) }
        backup.savingsTransactions.forEach {
            if (savings.add(it.copy(id = 0, userId = 0))) savingsDao.insertSavingsTransaction(it.copy(id = 0, userId = userId))
        }

        // Contributions reference their goal by id, so each goal's id here (new, or the goal it
        // matched) is carried across.
        val existingGoals = savingsDao.getSavingsGoalsListForUser(userId)
            .associateBy { it.copy(id = 0, userId = 0) }
            .mapValues { it.value.id }
            .toMutableMap()
        val goalIdMap = mutableMapOf<Long, Long>()
        backup.savingsGoals.forEach { goal ->
            val key = goal.copy(id = 0, userId = 0)
            goalIdMap[goal.id] = existingGoals.getOrPut(key) {
                savingsDao.insertSavingsGoal(goal.copy(id = 0, userId = userId))
            }
        }
        val contributions = savingsDao.getGoalContributionsListForUser(userId).mapTo(HashSet()) { it.copy(id = 0, userId = 0) }
        backup.goalContributions.forEach { contribution ->
            val goalId = goalIdMap[contribution.goalId] ?: return@forEach
            val restored = contribution.copy(id = 0, userId = userId, goalId = goalId)
            if (contributions.add(restored.copy(userId = 0))) savingsDao.insertGoalContribution(restored)
        }

        val flows = moneyFlowDao.getMoneyFlowsListForUser(userId).mapTo(HashSet()) { it.copy(id = 0, userId = 0) }
        backup.moneyFlows.forEach {
            if (flows.add(it.copy(id = 0, userId = 0))) moneyFlowDao.insertMoneyFlow(it.copy(id = 0, userId = userId))
        }

        val wishlist = wishlistDao.getWishlistListForUser(userId).mapTo(HashSet()) { it.copy(id = 0, userId = 0) }
        backup.wishlistItems.forEach {
            if (wishlist.add(it.copy(id = 0, userId = 0))) wishlistDao.insertWishlistItem(it.copy(id = 0, userId = userId))
        }

        // A category keeps a single envelope and there is one overall budget, so an envelope the
        // user already has wins over the backup's copy.
        val envelopes = budgetDao.getBudgetsListForUser(userId).mapTo(HashSet()) { it.envelopeKey() }
        backup.budgets.forEach {
            if (envelopes.add(it.envelopeKey())) budgetDao.insertBudget(it.copy(id = 0, userId = userId))
        }

        val categories = categoryDao.getCustomCategoriesListForUser(userId).mapTo(HashSet()) { it.nameKey() }
        backup.customCategories.forEach {
            if (categories.add(it.nameKey())) categoryDao.insertCategory(it.copy(id = 0, userId = userId))
        }
    }

    private fun BudgetEntity.envelopeKey(): String =
        if (scope == BudgetScope.OVERALL) BudgetScope.OVERALL else "${BudgetScope.CATEGORY}:${category.trim().lowercase()}"

    private fun CategoryEntity.nameKey(): String = "${type.uppercase()}:${name.trim().lowercase()}"

    suspend fun deleteAllUserData(userId: Long): Unit = database.withTransaction {
        transactionDao.deleteAllExpensesForUser(userId)
        transactionDao.deleteAllIncomeForUser(userId)
        savingsDao.deleteAllSavingsForUser(userId)
        savingsDao.deleteAllSavingsGoalsForUser(userId)
        savingsDao.deleteAllGoalContributionsForUser(userId)
        savingsDao.deleteAllSavingsTransactionsForUser(userId)
        moneyFlowDao.deleteAllMoneyFlowsForUser(userId)
        wishlistDao.deleteAllWishlistItemsForUser(userId)
        budgetDao.deleteAllBudgetsForUser(userId)
        categoryDao.deleteAllCategoriesForUser(userId)
    }
}
