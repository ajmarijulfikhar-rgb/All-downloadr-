package com.example.data

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "GoogleAccountMgr"
// Provisioned Web OAuth Client ID (type 3) from google-services.json
private const val WEB_CLIENT_ID = "266906372454-lqoqelc6ga4gdffginovn6mk19ffpvti.apps.googleusercontent.com"

data class SignedInAccount(
    val displayName: String,
    val email: String,
    val photoUrl: String? = null
)

sealed interface AuthUiState {
    data object SignedOut : AuthUiState
    data object Loading : AuthUiState
    data class SignedIn(val account: SignedInAccount) : AuthUiState
    data class Error(val message: String) : AuthUiState
}

class GoogleAccountManager(context: Context) {
    private val credentialManager = CredentialManager.create(context)

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.SignedOut)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    suspend fun signInWithGoogle(activityContext: Context) {
        _authState.value = AuthUiState.Loading
        try {
            val googleOption = GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                _authState.value = AuthUiState.SignedIn(
                    SignedInAccount(
                        displayName = googleId.displayName ?: googleId.id.substringBefore('@'),
                        email = googleId.id,
                        photoUrl = googleId.profilePictureUri?.toString()
                    )
                )
            } else {
                _authState.value = AuthUiState.Error("Unsupported credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled by user or signing certificate mismatch.", e)
            _authState.value = AuthUiState.SignedOut
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google Sign-In failed", e)
            _authState.value = AuthUiState.Error(e.localizedMessage ?: "Sign-in failed. Please try again.")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected sign-in error", e)
            _authState.value = AuthUiState.Error(e.localizedMessage ?: "Sign-in unavailable on this device.")
        }
    }

    suspend fun signOut() {
        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
        _authState.value = AuthUiState.SignedOut
    }
}
