package com.example.data.repository

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import com.example.data.local.dao.UserDao
import com.example.data.local.entities.UserEntity
import com.example.data.local.preferences.TransactionDetectionPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AuthRepository(
    private val userDao: UserDao,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val context: Context? = null
) {
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    val allUsers: Flow<List<UserEntity>> = userDao.getAllUsers()

    init {
        scope.launch {
            initializeDefaultUserIfNeeded()
        }
    }

    private fun updateActiveUser(user: UserEntity?) {
        _currentUser.value = user
        if (context != null && user != null) {
            TransactionDetectionPreferences.setActiveUserId(context, user.id)
        }
    }

    suspend fun initializeDefaultUserIfNeeded() = withContext(Dispatchers.IO) {
        try {
            val count = userDao.getUserCount()
            if (count == 0) {
                val defaultUser = UserEntity(
                    username = "alex",
                    email = "alex@expensetracker.fun",
                    displayName = "Alex",
                    avatarEmoji = "⚡",
                    avatarColorHex = "#0C0F14",
                    avatarImagePath = "pfp/pfp_1.jpg",
                    currencySymbol = "₹"
                )
                val id = userDao.insertUser(defaultUser)
                val created = userDao.findUserById(id)
                updateActiveUser(created)
            } else {
                val alex = userDao.getUserByUsername("alex")
                if (alex != null && (alex.avatarImagePath == null || alex.avatarImagePath == "pfp/download.jpg")) {
                    userDao.updateUser(alex.copy(avatarImagePath = "pfp/pfp_1.jpg"))
                }

                // Reopen the profile that was active last time rather than always the first one:
                // automatic detection keeps filing payments under that profile in the background.
                val lastActive = context
                    ?.let { TransactionDetectionPreferences.getActiveUserId(it) }
                    ?.takeIf { it > 0 }
                    ?.let { userDao.findUserById(it) }
                val user = lastActive ?: userDao.getAllUsers().firstOrNull()?.firstOrNull()
                // Only when nothing was picked meanwhile: a profile chosen while this was loading wins.
                if (user != null && _currentUser.compareAndSet(null, user)) {
                    context?.let { TransactionDetectionPreferences.setActiveUserId(it, user.id) }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Failed to initialize default user", e)
        }
    }

    suspend fun registerUser(
        username: String,
        email: String,
        displayName: String,
        avatarEmoji: String,
        avatarColorHex: String,
        avatarImagePath: String? = null
    ): Result<UserEntity> = withContext(Dispatchers.IO) {
        val cleanUsername = username.trim().lowercase()
        val cleanEmail = email.trim().lowercase()

        if (cleanUsername.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Username cannot be empty"))
        }

        if (userDao.getUserByUsername(cleanUsername) != null) {
            return@withContext Result.failure(IllegalArgumentException("Username '@$cleanUsername' is already taken!"))
        }

        if (userDao.getUserByEmail(cleanEmail) != null) {
            return@withContext Result.failure(IllegalArgumentException("Email is already registered!"))
        }

        val newUser = UserEntity(
            username = cleanUsername,
            email = cleanEmail,
            displayName = displayName.ifBlank { cleanUsername },
            avatarEmoji = avatarEmoji,
            avatarColorHex = avatarColorHex,
            avatarImagePath = avatarImagePath
        )

        val id = userDao.insertUser(newUser)
        val created = userDao.findUserById(id) ?: newUser.copy(id = id)
        updateActiveUser(created)
        Result.success(created)
    }

    fun switchUser(user: UserEntity) {
        updateActiveUser(user)
    }

    fun logout() {
        updateActiveUser(null)
    }

    suspend fun updateUser(user: UserEntity) = withContext(Dispatchers.IO) {
        userDao.updateUser(user)
        if (_currentUser.value?.id == user.id) {
            updateActiveUser(user)
        }
    }

    /**
     * Saves profile edits. The email is cleaned the way registration cleans it, and since every
     * profile needs its own address, a clash comes back as a failure rather than as a database
     * constraint error that would crash the app.
     */
    suspend fun updateProfile(
        userId: Long,
        displayName: String,
        email: String,
        avatarImagePath: String?
    ): Result<UserEntity> = withContext(Dispatchers.IO) {
        val user = userDao.findUserById(userId)
            ?: return@withContext Result.failure(IllegalStateException("This profile no longer exists"))
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid email"))
        }
        val owner = userDao.getUserByEmail(cleanEmail)
        if (owner != null && owner.id != userId) {
            return@withContext Result.failure(IllegalArgumentException("Another profile already uses this email"))
        }
        val updated = user.copy(
            displayName = displayName.trim().ifBlank { user.username },
            email = cleanEmail,
            avatarImagePath = avatarImagePath
        )
        try {
            userDao.updateUser(updated)
        } catch (e: SQLiteConstraintException) {
            return@withContext Result.failure(IllegalArgumentException("Another profile already uses this email"))
        }
        if (_currentUser.value?.id == userId) {
            updateActiveUser(updated)
        }
        Result.success(updated)
    }

    suspend fun deleteUser(userId: Long) = withContext(Dispatchers.IO) {
        userDao.deleteUser(userId)
        if (_currentUser.value?.id == userId) {
            updateActiveUser(allUsers.firstOrNull()?.firstOrNull { it.id != userId })
        }
        // With no profile left to take over, forget the deleted one so automatic detection does
        // not keep filing payments under an account that no longer exists.
        if (context != null && TransactionDetectionPreferences.getActiveUserId(context) == userId) {
            TransactionDetectionPreferences.clearActiveUserId(context)
        }
    }
}

