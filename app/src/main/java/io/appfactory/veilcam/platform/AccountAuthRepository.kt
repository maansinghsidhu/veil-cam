package io.appfactory.veilcam.platform

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

sealed interface AccountState {
    data object SignedOut : AccountState

    data class SignedIn(
        val uid: String,
        val displayName: String,
        val email: String,
        val provider: String,
        val isPreviewSession: Boolean = false,
    ) : AccountState
}

class RecentLoginRequiredException(cause: Throwable? = null) :
    IllegalStateException("Recent sign-in required before deleting account.", cause)

/**
 * Optional Google OAuth + Firebase Auth abstraction.
 * Never blocks offline-first launch; `foss` uses local-only profile storage and
 * `play` uses Credential Manager + Firebase Auth (with preview fallback until configured).
 */
interface AccountAuthRepository {
    val accountState: StateFlow<AccountState>
    val isFirebaseConfigured: Boolean

    suspend fun signIn(activity: Activity? = null): Result<AccountState.SignedIn>

    suspend fun signOut()

    suspend fun deleteAccount(beforeAuthDelete: suspend (uid: String) -> Result<Unit>): Result<Unit>
}
