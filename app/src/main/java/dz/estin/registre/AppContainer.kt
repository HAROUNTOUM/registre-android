package dz.estin.registre

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import dz.estin.registre.core.files.Documents
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.createApi
import dz.estin.registre.core.session.KeystoreTokenCipher
import dz.estin.registre.core.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val Context.sessionFile by preferencesDataStore("session")

/** Everything that lives as long as the process, wired by hand. */
class AppContainer(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val sessions = SessionStore(context.applicationContext.sessionFile, KeystoreTokenCipher(), BuildConfig.DEFAULT_SERVER_URL, scope)
    val api = ApiCaller(createApi { sessions.state.value?.connection() }, sessions)
    val documents = Documents(context.applicationContext)

    init {
        // However the session ends (sign-out, expiry, other server), its documents go with it.
        scope.launch {
            sessions.state.filterNotNull().map { it.session == null }.distinctUntilChanged()
                .collect { signedOut -> if (signedOut) documents.clear() }
        }
    }

    /** Revokes the token on the server when it can be reached, and always leaves this device signed out. */
    fun signOut() {
        scope.launch {
            api.call { signOut() }
            sessions.signOut()
        }
    }
}
