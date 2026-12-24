package dz.estin.registre.core.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dz.estin.registre.core.network.Connection
import dz.estin.registre.core.network.Role
import dz.estin.registre.core.network.SignedIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class Session(val token: String, val role: Role, val name: String)

data class SessionState(val serverUrl: String, val session: Session?) {
    fun connection() = Connection(serverUrl, session?.token)
}

/** The chosen server and the signed-in account. [state] is null until the file has been read. */
class SessionStore(
    private val store: DataStore<Preferences>,
    private val cipher: TokenCipher,
    private val defaultServerUrl: String,
    scope: CoroutineScope,
) {
    val state: StateFlow<SessionState?> = store.data.map(::read).stateIn(scope, SharingStarted.Eagerly, null)

    private fun read(prefs: Preferences): SessionState {
        val token = prefs[TOKEN]?.let(cipher::decrypt)
        val role = prefs[ROLE]?.let { name -> Role.entries.find { it.name == name } }
        val session = if (token != null && role != null) Session(token, role, prefs[NAME].orEmpty()) else null
        return SessionState(prefs[SERVER] ?: defaultServerUrl, session)
    }

    suspend fun signIn(result: SignedIn) {
        val encrypted = cipher.encrypt(result.token)
        store.edit {
            it[TOKEN] = encrypted
            it[ROLE] = result.user.role.name
            it[NAME] = result.user.name
        }
    }

    /** With [expectedToken], a late 401 of an old session does not close the new one. */
    suspend fun signOut(expectedToken: String? = null) {
        store.edit {
            if (expectedToken == null || read(it).session?.token == expectedToken) it.clearSession()
        }
    }

    /** A token is only valid on the server that issued it: changing server signs out. */
    suspend fun changeServer(url: String) {
        store.edit {
            if ((it[SERVER] ?: defaultServerUrl) != url) it.clearSession()
            it[SERVER] = url
        }
    }

    private fun MutablePreferences.clearSession() {
        remove(TOKEN)
        remove(ROLE)
        remove(NAME)
    }

    private companion object {
        val SERVER = stringPreferencesKey("server_url")
        val TOKEN = stringPreferencesKey("token")
        val ROLE = stringPreferencesKey("role")
        val NAME = stringPreferencesKey("name")
    }
}
