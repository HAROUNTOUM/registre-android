package dz.estin.registre.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dz.estin.registre.R
import dz.estin.registre.core.network.ApiError

val ScreenPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)

@Composable
fun ApiError.text(): String = when (this) {
    is ApiError.Refused -> message
    ApiError.Offline -> stringResource(R.string.error_offline)
    ApiError.NotRegistre -> stringResource(R.string.error_not_registre)
    ApiError.Server -> stringResource(R.string.error_server)
}

/** Loading, error and pull-to-refresh around one loaded object. Reloads each time the screen comes back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Any> LoadScreen(vm: LoadViewModel<T>, content: LazyListScope.(T) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(vm) {
        vm.refresh()
        onPauseOrDispose { }
    }
    val value = state.value
    val error = state.error
    when {
        value != null -> PullToRefreshBox(state.loading, vm::refresh, Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (error != null) item { ErrorBanner(error) }
                content(value)
            }
        }
        error != null -> FullScreenError(error, vm::refresh)
        else -> FullScreenProgress()
    }
}

/** Same for a paged collection; [header] stays above the rows, and above an empty list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Any> PagedScreen(
    vm: PagedViewModel<T>,
    emptyText: String,
    key: ((T) -> Any)? = null,
    header: LazyListScope.() -> Unit = {},
    row: @Composable (T) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(vm) {
        vm.refresh()
        onPauseOrDispose { }
    }
    PullToRefreshBox(state.loading && state.loaded, vm::refresh, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            header()
            items(state.items, key = key) { row(it) }
            val error = state.error
            when {
                error != null -> item {
                    ErrorBanner(error)
                    TextButton(vm::retry) { Text(stringResource(R.string.retry)) }
                }
                state.loaded && state.items.isEmpty() -> item { EmptyMessage(emptyText) }
                state.nextCursor != null || !state.loaded -> item {
                    if (state.loaded) LaunchedEffect(state.nextCursor) { vm.loadMore() }
                    Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
                }
            }
        }
    }
}

@Composable
fun FullScreenProgress() {
    Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun FullScreenError(error: ApiError, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(error.text(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Button(onRetry, Modifier.padding(top = 20.dp)) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
fun ErrorBanner(error: ApiError, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Text(error.text(), Modifier.padding(14.dp, 12.dp), MaterialTheme.colorScheme.onErrorContainer)
    }
}

@Composable
fun EmptyMessage(text: String) {
    Text(
        text, Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp),
        MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, Modifier.padding(top = 14.dp, bottom = 2.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val body: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().padding(16.dp), content = content) }
    val color = MaterialTheme.colorScheme.surfaceContainer
    if (onClick == null) {
        Surface(modifier.fillMaxWidth(), MaterialTheme.shapes.medium, color, content = body)
    } else {
        Surface(onClick, modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = color, content = body)
    }
}

@Composable
fun Secondary(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun StatusChip(status: String?, label: String) {
    val colors = LocalStatusColors.current
    val (text, background) = when (status) {
        "present", "accepted", "closed", "ok" -> colors.ok
        "absent", "refused", "missed" -> colors.bad
        "late", "pending", "open" -> colors.warn
        "justified", "scheduled" -> colors.info
        else -> colors.off
    }
    Text(
        label,
        Modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 10.dp, vertical = 4.dp),
        text, style = MaterialTheme.typography.labelMedium,
    )
}

/** Title and details on the left, status on the right; the status moves nowhere when the title wraps. */
@Composable
fun ItemRow(title: String, detail: String, status: String?, statusLabel: String, onClick: (() -> Unit)? = null) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (detail.isNotEmpty()) Secondary(detail)
            }
            Box(Modifier.width(12.dp))
            StatusChip(status, statusLabel)
        }
    }
}

/** Share of [part] in [total], drawn as a bar under its label. */
@Composable
fun RateBar(label: String, percent: Int, value: String = "$percent %") {
    Column(Modifier.padding(vertical = 6.dp).semantics(mergeDescendants = true) { }) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.labelLarge)
        }
        Box(
            Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).height(6.dp).background(MaterialTheme.colorScheme.primary))
        }
    }
}

@Composable
fun AppIcon(@DrawableRes id: Int, description: String? = null, modifier: Modifier = Modifier) {
    Icon(painterResource(id), description, modifier.size(24.dp))
}

@Composable
fun BusyButton(text: String, busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick, modifier, enabled = enabled && !busy) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(text)
    }
}
