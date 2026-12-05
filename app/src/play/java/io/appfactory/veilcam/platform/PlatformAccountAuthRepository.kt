package io.appfactory.veilcam.platform

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import io.appfactory.veilcam.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Play-flavor Google OAuth (Credential Manager) + Firebase Auth repository.
 * Supports optional Identity Platform tenant isolation via [BuildConfig.FIREBASE_AUTH_TENANT_ID]
 * and falls back cleanly to Local Preview mode under Robolectric or unprovisioned builds.
 */
class PlatformAccountAuthRepository(private val context: Context) : AccountAuthRepository {
    private val isRobolectric: Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private val _accountState = MutableStateFlow<AccountState>(AccountState.SignedOut)
    override val accountState: StateFlow<AccountState> = _accountState.asStateFlow()

    private fun resolveWebClientId(): String {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()) return BuildConfig.GOOGLE_WEB_CLIENT_ID
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (resId != 0) context.getString(resId) else ""
    }

    override val isFirebaseConfigured: Boolean
        get() =
            !isRobolectric &&
                resolveWebClientId().isNotBlank() &&
                runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private fun tenantAuth(): FirebaseAuth = FirebaseAuth.getInstance().apply {
        val configuredTenant = BuildConfig.FIREBASE_AUTH_TENANT_ID.trim()
        if (configuredTenant.isNotBlank() && tenantId != configuredTenant) {
            setTenantId(configuredTenant)
        }
    }

    init {
        if (!isRobolectric) {
            runCatching {
                if (FirebaseApp.getApps(context).isNotEmpty()) {
                    tenantAuth().currentUser?.let { user ->
                        _accountState.value =
                            AccountState.SignedIn(
                                uid = user.uid,
                                displayName = user.displayName ?: "Google User",
                                email = user.email ?: "",
                                provider = "Google + Firebase (${TenantConfig.APP_TENANT_ID})",
                                isPreviewSession = false,
                            )
                    }
                }
            }
        }
    }

    override suspend fun signIn(activity: Activity?): Result<AccountState.SignedIn> {
        if (!isFirebaseConfigured || activity == null) {
            val preview =
                AccountState.SignedIn(
                    uid = "preview-${TenantConfig.APP_TENANT_ID}-user",
                    displayName = "Google Preview User",
                    email = "preview@appfactory.local",
                    provider = "Google OAuth (Local Preview)",
                    isPreviewSession = true,
                )
            _accountState.value = preview
            return Result.success(preview)
        }

        return runCatching {
            val googleIdOption =
                GetGoogleIdOption
                    .Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(resolveWebClientId())
                    .build()
            val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
            val credentialManager = CredentialManager.create(activity)
            val response = credentialManager.getCredential(activity, request)
            val googleCred = GoogleIdTokenCredential.createFrom(response.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = tenantAuth().signInWithCredential(firebaseCred).await()
            val user = checkNotNull(authResult.user) { "Firebase Auth returned null user." }
            val signedIn =
                AccountState.SignedIn(
                    uid = user.uid,
                    displayName = user.displayName ?: googleCred.displayName ?: "Google User",
                    email = user.email ?: googleCred.id,
                    provider = "Google + Firebase (${TenantConfig.APP_TENANT_ID})",
                    isPreviewSession = false,
                )
            _accountState.value = signedIn
            signedIn
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    override suspend fun signOut() {
        if (!isRobolectric) {
            runCatching {
                if (FirebaseApp.getApps(context).isNotEmpty()) {
                    tenantAuth().signOut()
                }
            }
        }
        _accountState.value = AccountState.SignedOut
    }

    override suspend fun deleteAccount(beforeAuthDelete: suspend (uid: String) -> Result<Unit>): Result<Unit> {
        val current =
            _accountState.value as? AccountState.SignedIn
                ?: return Result.failure(IllegalStateException("Not signed in."))
        if (!isFirebaseConfigured || current.isPreviewSession) {
            beforeAuthDelete(current.uid).onFailure { return Result.failure(it) }
            _accountState.value = AccountState.SignedOut
            return Result.success(Unit)
        }
        return try {
            val user = tenantAuth().currentUser
            if (user == null) {
                _accountState.value = AccountState.SignedOut
                return Result.failure(IllegalStateException("No active Firebase user session."))
            }
            beforeAuthDelete(user.uid).getOrThrow()
            user.delete().await()
            _accountState.value = AccountState.SignedOut
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (reauth: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(RecentLoginRequiredException(reauth))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
