package dz.estin.registre.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.ApiError
import dz.estin.registre.core.network.ApiResult
import dz.estin.registre.core.network.DemoRequest
import dz.estin.registre.core.network.GoogleRequest
import dz.estin.registre.core.network.Role
import dz.estin.registre.core.network.ServerConfig
import dz.estin.registre.core.network.SignedIn
import dz.estin.registre.core.session.ServerUrl
import dz.estin.registre.core.session.SessionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginState(
    val config: ServerConfig? = null,
    val connecting: Boolean = true,
    val signingIn: Boolean = false,
    val error: ApiError? = null,
    val googleFailed: Boolean = false,
)

class LoginViewModel(
    private val api: ApiCaller,
    private val sessions: SessionStore,
    private val device: String,
    private val allowHttp: Boolean,
) : ViewModel() {
    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()
    private var connection: Job? = null

    init {
        connect()
    }

    /** Asks the server which sign-ins it offers. */
    fun connect() {
        connection?.cancel()
        connection = viewModelScope.launch {
            _state.value = LoginState()
            _state.value = when (val result = api.call { config() }) {
                is ApiResult.Success -> LoginState(config = result.value, connecting = false)
                is ApiResult.Failure -> LoginState(connecting = false, error = result.error)
            }
        }
    }

    /** False when the address is not usable; nothing changes then. */
    fun changeServer(input: String): Boolean {
        val url = ServerUrl.normalize(input, allowHttp) ?: return false
        connection?.cancel()
        viewModelScope.launch {
            sessions.changeServer(url)
            sessions.state.first { it?.serverUrl == url }
            connect()
        }
        return true
    }

    fun signInDemo(role: Role) = signIn { api.call { signInDemo(DemoRequest(role, device)) } }

    /** [askGoogle] shows Google's sheet; it receives the client id and the nonce. */
    fun signInWithGoogle(askGoogle: suspend (clientId: String, nonce: String) -> GoogleResult) {
        val clientId = _state.value.config?.googleClientId ?: return
        signIn {
            val nonce = when (val result = api.call { nonce() }) {
                is ApiResult.Success -> result.value.nonce
                is ApiResult.Failure -> return@signIn result
            }
            when (val answer = askGoogle(clientId, nonce)) {
                is GoogleResult.Token -> api.call { signInWithGoogle(GoogleRequest(answer.idToken, nonce, device)) }
                GoogleResult.Cancelled -> null
                GoogleResult.Failed -> null.also { _state.update { it.copy(googleFailed = true) } }
            }
        }
    }

    private fun signIn(request: suspend () -> ApiResult<SignedIn>?) {
        if (_state.value.signingIn) return
        _state.update { it.copy(signingIn = true, error = null, googleFailed = false) }
        viewModelScope.launch {
            val result = request()
            if (result is ApiResult.Success) sessions.signIn(result.value) // the app then leaves this screen
            _state.update { it.copy(signingIn = false, error = (result as? ApiResult.Failure)?.error) }
        }
    }
}
