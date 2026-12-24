package dz.estin.registre.admin

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dz.estin.registre.R
import dz.estin.registre.core.files.Documents
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.DecisionRequest
import dz.estin.registre.core.network.Justification
import dz.estin.registre.core.ui.ActionViewModel
import dz.estin.registre.core.ui.BusyButton
import dz.estin.registre.core.ui.ErrorBanner
import dz.estin.registre.core.ui.Formats
import dz.estin.registre.core.ui.ItemRow
import dz.estin.registre.core.ui.LoadScreen
import dz.estin.registre.core.ui.LoadViewModel
import dz.estin.registre.core.ui.PagedScreen
import dz.estin.registre.core.ui.PagedViewModel
import dz.estin.registre.core.ui.Panel
import dz.estin.registre.core.ui.Secondary
import dz.estin.registre.core.ui.StatusChip
import dz.estin.registre.core.ui.screenViewModel

@Composable
fun AdminJustificationsScreen(api: ApiCaller, onOpen: (Long) -> Unit) {
    var status by rememberSaveable { mutableStateOf("pending") }
    val vm = screenViewModel("admin-justifications-$status") {
        val chosen = status
        PagedViewModel { cursor -> api.call { adminJustifications(cursor, chosen) } }
    }
    val options = listOf(
        "pending" to stringResource(R.string.pending), "accepted" to stringResource(R.string.accepted),
        "refused" to stringResource(R.string.refused),
    )
    PagedScreen(
        vm, stringResource(R.string.no_justification), key = Justification::id,
        header = { item { FilterRow(options, status) { status = it } } },
    ) { ItemRow(it.student, "${it.reason}\n${Formats.dateTime(it.createdAt)}", it.status, it.statusLabel) { onOpen(it.id) } }
}

/** A downloaded document, or null when its content is not a known format. */
private data class Downloaded(val uri: Uri?)

@Composable
fun AdminJustificationScreen(api: ApiCaller, documents: Documents, id: Long) {
    val vm = screenViewModel("admin-justification-$id") { LoadViewModel { api.call { adminJustification(id) } } }
    val decision = screenViewModel("admin-decision-$id") { ActionViewModel<Justification>() }
    val download = screenViewModel("admin-document-$id") { ActionViewModel<Downloaded>() }
    val deciding by decision.state.collectAsStateWithLifecycle()
    val downloading by download.state.collectAsStateWithLifecycle()
    var observation by rememberSaveable { mutableStateOf("") }
    var cannotOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(deciding.done) { deciding.done?.let(vm::replace) }
    LaunchedEffect(downloading.done) {
        val done = downloading.done ?: return@LaunchedEffect
        download.reset()
        cannotOpen = done.uri == null || !documents.view(done.uri)
    }
    fun decide(choice: String) = decision.run { api.call { decide(id, DecisionRequest(choice, observation.trim())) } }

    LoadScreen(vm) { item ->
        item { JustificationHeader(item) }
        if (item.hasDocument) {
            item {
                BusyButton(
                    stringResource(R.string.open_document), downloading.busy,
                    { download.run { api.call { Downloaded(documents.store(id, document(id).byteStream())) } } }, Modifier.fillMaxWidth(),
                )
            }
        }
        if (cannotOpen) item { Text(stringResource(R.string.cannot_open), color = MaterialTheme.colorScheme.error) }
        downloading.error?.let { item { ErrorBanner(it) } }
        deciding.error?.let { item { ErrorBanner(it) } }
        if (item.status == "pending") {
            item {
                OutlinedTextField(
                    observation, { observation = it.take(2000) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.observation)) },
                    supportingText = { Text(stringResource(R.string.observation_help)) },
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ decide("refuse") }, Modifier.weight(1f), !deciding.busy && observation.isNotBlank()) {
                        Text(stringResource(R.string.refuse))
                    }
                    BusyButton(stringResource(R.string.accept), deciding.busy, { decide("accept") }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun JustificationHeader(item: Justification) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.student, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            StatusChip(item.status, item.statusLabel)
        }
        Secondary(stringResource(R.string.sent_on, Formats.dateTime(item.createdAt)))
        Text(item.reason, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
        item.absences.forEach { Secondary("${it.subject} · ${Formats.day(it.date)} · ${it.start}") }
        if (item.observation.isNotBlank()) {
            Text(stringResource(R.string.admin_answer, item.observation), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleSmall)
        }
    }
}
