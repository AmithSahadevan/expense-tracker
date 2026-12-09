package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ExpenseEntity
import com.example.data.local.entities.SavingsActionType
import com.example.data.local.entities.UserEntity
import com.example.data.local.preferences.TransactionDetectionPreferences
import com.example.data.model.BudgetInput
import com.example.data.model.SavingsGoalInput
import com.example.data.model.TransactionType
import com.example.data.model.UserDataBackup
import com.example.data.repository.AuthRepository
import com.example.data.repository.ExpenseTrackerRepository
import com.example.ui.components.AMOUNT_ENTRY
import com.example.ui.components.editableAmount
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Edits, imports and profile changes must never lose, duplicate or misfile anyone's records. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerIntegrityTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: AppDatabase
    private lateinit var repository: ExpenseTrackerRepository
    private var alice = 0L
    private var bob = 0L

    /** Start-up work is run by hand in these tests, so the repository's own launch never fires. */
    private val idleScope = CoroutineScope(Job().apply { cancel() })

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = ExpenseTrackerRepository(database)
        alice = database.userDao().insertUser(UserEntity(username = "alice", email = "a@t.com", displayName = "Alice"))
        bob = database.userDao().insertUser(UserEntity(username = "bob", email = "b@t.com", displayName = "Bob"))
        TransactionDetectionPreferences.clearActiveUserId(context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun editingAnEntryKeepsItsIdentityAndCreationTime() = runBlocking {
        val dao = database.transactionDao()
        val id = dao.insertExpense(
            ExpenseEntity(userId = alice, title = "Groceries", amount = 99.5, category = "Food", date = 1_000L, createdAt = 42L)
        )

        val saved = repository.updateTransaction(
            userId = alice, originalId = id, originalType = TransactionType.EXPENSE, type = TransactionType.EXPENSE,
            title = "Groceries & milk", amount = 120.25, category = "Food", date = 1_500L, paymentMethod = "UPI"
        )

        assertNotNull(saved)
        assertEquals(id, saved!!.id)
        val stored = dao.getExpenseById(id, alice)!!
        assertEquals("Groceries & milk", stored.title)
        assertEquals(120.25, stored.amount, 0.0)
        assertEquals(1_500L, stored.date)
        assertEquals("UPI", stored.paymentMethod)
        assertEquals("the original creation time survives the edit", 42L, stored.createdAt)
    }

    @Test
    fun switchingTypeMovesTheEntryWithoutTouchingTheOneSharingItsId() = runBlocking {
        val dao = database.transactionDao()
        val expenseId = dao.insertExpense(
            ExpenseEntity(userId = alice, title = "Refund?", amount = 750.0, category = "Shopping", date = 1_000L, createdAt = 42L)
        )
        val giftId = repository.addIncome(alice, "Gift", 500.0, "Other", date = 2_000L)
        assertEquals("expenses and income keep separate id sequences", expenseId, giftId)

        val moved = repository.updateTransaction(
            userId = alice, originalId = expenseId, originalType = TransactionType.EXPENSE, type = TransactionType.INCOME,
            title = "Refund", amount = 750.0, category = "Other", date = 1_000L, paymentMethod = "BANK"
        )!!

        assertEquals(TransactionType.INCOME, moved.type)
        assertNotEquals(giftId, moved.id)
        assertNull("the expense is gone from its old ledger", dao.getExpenseById(expenseId, alice))
        val gift = dao.getIncomeById(giftId, alice)!!
        assertEquals("Gift", gift.title)
        assertEquals(500.0, gift.amount, 0.0)
        val refund = dao.getIncomeById(moved.id, alice)!!
        assertEquals("Refund", refund.title)
        assertEquals(42L, refund.createdAt)
        assertEquals(2, dao.getIncomeListForUser(alice).size)
        assertTrue(dao.getExpensesListForUser(alice).isEmpty())
    }

    @Test
    fun anotherUsersEntryCannotBeEdited() = runBlocking {
        val id = repository.addExpense(alice, "Rent", 20_000.0, "Bills", date = 1_000L)

        val result = repository.updateTransaction(
            userId = bob, originalId = id, originalType = TransactionType.EXPENSE, type = TransactionType.INCOME,
            title = "Mine now", amount = 1.0, category = "Other", date = 1_000L
        )

        assertNull(result)
        assertEquals("Rent", database.transactionDao().getExpenseById(id, alice)!!.title)
        assertTrue(database.transactionDao().getIncomeListForUser(bob).isEmpty())
    }

    @Test
    fun importingTheSameBackupTwiceAddsItsRecordsOnce() = runBlocking {
        repository.addExpense(alice, "Coffee", 99.5, "Food", date = 1_000L)
        repository.addIncome(alice, "Salary", 50_000.0, "Salary", date = 2_000L)
        val goalId = repository.addSavingsGoal(alice, SavingsGoalInput(title = "Phone", targetAmount = 30_000.0))
        repository.addGoalContribution(alice, goalId, SavingsActionType.DEPOSIT, 1_000.0, date = 3_000L)
        repository.addBudget(alice, BudgetInput(category = "Food", allocatedAmount = 5_000.0))
        repository.addCustomCategory(alice, "Pets")

        // Through real JSON, exactly as the Backup and Import buttons move it.
        val adapter = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build().adapter(UserDataBackup::class.java)
        val backup = adapter.fromJson(adapter.toJson(repository.getUserDataForBackup(alice)))!!

        repository.restoreUserDataFromBackup(alice, backup)
        assertSameCounts(repository.getUserDataForBackup(alice), backup)

        repository.restoreUserDataFromBackup(bob, backup)
        repository.restoreUserDataFromBackup(bob, backup)
        val restored = repository.getUserDataForBackup(bob)
        assertSameCounts(restored, backup)
        assertEquals(99.5, restored.expenses.single().amount, 0.0)
        assertEquals(
            "contributions point at the restored goal",
            restored.savingsGoals.single().id,
            restored.goalContributions.single().goalId
        )
    }

    @Test
    fun importKeepsTheEnvelopeAlreadyBudgetedForACategory() = runBlocking {
        repository.addBudget(alice, BudgetInput(category = "Food", allocatedAmount = 5_000.0))
        repository.addBudget(bob, BudgetInput(category = "food", allocatedAmount = 8_000.0))
        repository.addBudget(bob, BudgetInput(category = "Travel", allocatedAmount = 2_000.0))

        repository.restoreUserDataFromBackup(alice, repository.getUserDataForBackup(bob))

        val budgets = repository.getUserDataForBackup(alice).budgets
        assertEquals(2, budgets.size)
        assertEquals(5_000.0, budgets.single { it.category.equals("food", ignoreCase = true) }.allocatedAmount, 0.0)
    }

    @Test
    fun profileEditsAreValidatedInsteadOfCrashingOnADuplicateEmail() = runBlocking {
        val auth = AuthRepository(database.userDao(), idleScope, context)
        auth.switchUser(database.userDao().findUserById(alice)!!)

        val clash = auth.updateProfile(alice, "Alice", "  B@T.com ", null)
        assertTrue(clash.isFailure)
        assertEquals("a@t.com", database.userDao().findUserById(alice)!!.email)

        assertTrue(auth.updateProfile(alice, "Alice", "not-an-email", null).isFailure)

        val saved = auth.updateProfile(alice, " Alice A ", " Alice@New.COM ", "pfp/pfp_2.jpg")
        assertTrue(saved.isSuccess)
        val stored = database.userDao().findUserById(alice)!!
        assertEquals("alice@new.com", stored.email)
        assertEquals("Alice A", stored.displayName)
        assertEquals("pfp/pfp_2.jpg", stored.avatarImagePath)
        assertEquals("the signed-in profile reflects the edit", "alice@new.com", auth.currentUser.value?.email)
    }

    @Test
    fun startupReopensTheProfileThatWasActiveLastTime() = runBlocking {
        TransactionDetectionPreferences.setActiveUserId(context, bob)

        val auth = AuthRepository(database.userDao(), idleScope, context)
        auth.initializeDefaultUserIfNeeded()

        assertEquals(bob, auth.currentUser.value?.id)
        assertEquals(bob, TransactionDetectionPreferences.getActiveUserId(context))
    }

    @Test
    fun aDeletedProfileIsNoLongerTheTargetForDetectedPayments() = runBlocking {
        database.userDao().deleteUser(bob)
        val auth = AuthRepository(database.userDao(), idleScope, context)
        auth.switchUser(database.userDao().findUserById(alice)!!)
        assertEquals(alice, TransactionDetectionPreferences.getActiveUserId(context))

        auth.deleteUser(alice)

        assertNull(auth.currentUser.value)
        assertFalse(TransactionDetectionPreferences.getActiveUserId(context) > 0)
    }

    @Test
    fun amountFieldKeepsPaiseAndAcceptsOnlyAmounts() {
        assertEquals("250", editableAmount(250.0))
        assertEquals("99.5", editableAmount(99.5))
        assertEquals("1234.56", editableAmount(1_234.56))
        assertEquals("10000000", editableAmount(10_000_000.0))

        listOf("", "0", "99", "99.", "99.5", "99.50", ".5").forEach { assertTrue(it, AMOUNT_ENTRY.matches(it)) }
        listOf("99.505", "1.2.3", "-5", "1e5", "12a").forEach { assertFalse(it, AMOUNT_ENTRY.matches(it)) }
    }

    private fun assertSameCounts(actual: UserDataBackup, expected: UserDataBackup) {
        assertEquals(expected.expenses.size, actual.expenses.size)
        assertEquals(expected.income.size, actual.income.size)
        assertEquals(expected.savingsGoals.size, actual.savingsGoals.size)
        assertEquals(expected.goalContributions.size, actual.goalContributions.size)
        assertEquals(expected.budgets.size, actual.budgets.size)
        assertEquals(expected.customCategories.size, actual.customCategories.size)
    }
}
