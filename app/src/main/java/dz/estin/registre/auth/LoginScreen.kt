package dz.estin.registre.auth

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dz.estin.registre.R
import dz.estin.registre.core.network.DemoRole
import dz.estin.registre.core.network.Role
import dz.estin.registre.core.network.ServerConfig
import dz.estin.registre.core.ui.BusyButton
import dz.estin.registre.core.ui.ErrorBanner
import dz.estin.registre.core.ui.Secondary

@Composable
fun LoginRoute(vm: LoginViewModel, serverUrl: String) {
    val state by vm.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    LoginScreen(
        state = state,
        serverUrl = serverUrl,
        onGoogle = { vm.signInWithGoogle { id, nonce -> activity?.let { requestGoogleToken(it, id, nonce) } ?: GoogleResult.Failed } },
        onDemo = vm::signInDemo,
        onRetry = vm::connect,
        onServer = vm::changeServer,
    )
}

@Composable
fun LoginScreen(
    state: LoginState,
    serverUrl: String,
    onGoogle: () -> Unit,
    onDemo: (Role) -> Unit,
    onRetry: () -> Unit,
    onServer: (String) -> Boolean,
) {
    var editingServer by rememberSaveable { mutableStateOf(false) }
    LightSystemIcons()
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.campus), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x9909182F), Color(0xE609182F)))))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(20.dp),
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 460.dp)) {
                Image(painterResource(R.drawable.estin_logo_light), stringResource(R.string.estin), Modifier.height(44.dp))
                Slogan(Modifier.padding(top = 20.dp, bottom = 24.dp))
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineSmall)
                        if (state.connecting) LinearProgressIndicator(Modifier.fillMaxWidth())
                        state.error?.let { ErrorBanner(it) }
                        if (state.googleFailed) {
                            Text(stringResource(R.string.google_failed), color = MaterialTheme.colorScheme.error)
                        }
                        val config = state.config
                        if (config != null) {
                            SignInChoices(config, state.signingIn, onGoogle, onDemo)
                        } else if (!state.connecting) {
                            BusyButton(stringResource(R.string.retry), false, onRetry, Modifier.fillMaxWidth())
                        }
                    }
                }
                TextButton({ editingServer = true }, Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)) {
                    Text(stringResource(R.string.server_label, serverUrl.substringAfter("://")), color = Color.White)
                }
            }
        }
    }
    if (editingServer) ServerDialog(serverUrl, onServer) { editingServer = false }
}

/** This screen is dark in both themes: its status bar icons must be light, then return to the theme's. */
@Composable
private fun LightSystemIcons() {
    val window = LocalActivity.current?.window ?: return
    val dark = isSystemInDarkTheme()
    DisposableEffect(window, dark) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
}

@Composable
private fun Slogan(modifier: Modifier) {
    val end = stringResource(R.string.slogan_end)
    Text(
        buildAnnotatedString {
            append(stringResource(R.string.slogan_start) + "\n")
            withStyle(SpanStyle(color = Color(0xFFFF9D95))) { append(end) }
        },
        modifier, Color.White, style = MaterialTheme.typography.displaySmall,
    )
}

@Composable
private fun SignInChoices(config: ServerConfig, busy: Boolean, onGoogle: () -> Unit, onDemo: (Role) -> Unit) {
    if (config.googleClientId != null) {
        BusyButton(stringResource(R.string.google_button), busy, onGoogle, Modifier.fillMaxWidth().heightIn(min = 52.dp))
        Secondary(stringResource(R.string.google_hint, config.googleDomain))
    }
    if (config.demoRoles.isNotEmpty()) {
        if (config.googleClientId != null) HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Text(stringResource(R.string.demo_title), style = MaterialTheme.typography.titleMedium)
        Secondary(stringResource(R.string.demo_hint))
        config.demoRoles.forEach { DemoButton(it, !busy) { onDemo(it.role) } }
    }
    if (config.googleClientId == null && config.demoRoles.isEmpty()) Secondary(stringResource(R.string.no_sign_in))
}

@Composable
private fun DemoButton(demo: DemoRole, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick, Modifier.fillMaxWidth(), enabled, MaterialTheme.shapes.small, MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.padding(14.dp, 10.dp)) {
            Text(demo.label, style = MaterialTheme.typography.titleSmall)
            Text(demo.hint, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ServerDialog(current: String, onServer: (String) -> Boolean, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.server_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.server_help))
                OutlinedTextField(
                    text, { text = it; invalid = false }, Modifier.fillMaxWidth(), singleLine = true, isError = invalid,
                    label = { Text(stringResource(R.string.server_field)) },
                    supportingText = { if (invalid) Text(stringResource(R.string.server_invalid)) else Spacer(Modifier) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                )
            }
        },
        confirmButton = { TextButton({ if (onServer(text)) onDismiss() else invalid = true }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
