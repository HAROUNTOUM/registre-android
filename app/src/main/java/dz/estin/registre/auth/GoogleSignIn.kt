package dz.estin.registre.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

sealed interface GoogleResult {
    data class Token(val idToken: String) : GoogleResult
    data object Cancelled : GoogleResult
    data object Failed : GoogleResult
}

/** Google's own account sheet. [clientId] is the server's web client: the token is issued for the server. */
suspend fun requestGoogleToken(activity: Context, clientId: String, nonce: String): GoogleResult = try {
    val option = GetSignInWithGoogleOption.Builder(clientId).setNonce(nonce).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = CredentialManager.create(activity).getCredential(activity, request).credential
    if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        GoogleResult.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
    } else {
        GoogleResult.Failed
    }
} catch (_: GetCredentialCancellationException) {
    GoogleResult.Cancelled
} catch (_: GetCredentialException) {
    GoogleResult.Failed
} catch (_: GoogleIdTokenParsingException) {
    GoogleResult.Failed
}
