package dz.estin.registre

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dz.estin.registre.auth.LoginRoute
import dz.estin.registre.auth.LoginViewModel
import dz.estin.registre.core.ui.FullScreenProgress
import dz.estin.registre.core.ui.RegistreTheme
import dz.estin.registre.core.ui.screenViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as RegistreApplication).container
        setContent {
            RegistreTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val state by container.sessions.state.collectAsStateWithLifecycle()
                    val current = state
                    val session = current?.session
                    when {
                        current == null -> FullScreenProgress()
                        session == null -> {
                            val vm = screenViewModel("login") {
                                LoginViewModel(container.api, container.sessions, "${Build.MANUFACTURER} ${Build.MODEL}", BuildConfig.DEBUG)
                            }
                            LoginRoute(vm, current.serverUrl)
                        }
                        else -> key(session.token) { RoleHome(container, session) } // a new session starts from scratch
                    }
                }
            }
        }
    }
}
