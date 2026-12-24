package dz.estin.registre.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dz.estin.registre.R
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.CorrectionRequest
import dz.estin.registre.core.network.MakeupRequest
import dz.estin.registre.core.network.RosterRow
import dz.estin.registre.core.network.SessionDetail
import dz.estin.registre.core.network.SessionItem
import dz.estin.registre.core.ui.ActionViewModel
import dz.estin.registre.core.ui.ConfirmDialog
import dz.estin.registre.core.ui.ErrorBanner
import dz.estin.registre.core.ui.LoadScreen
import dz.estin.registre.core.ui.LoadViewModel
import dz.estin.registre.core.ui.PagedScreen
import dz.estin.registre.core.ui.PagedViewModel
import dz.estin.registre.core.ui.RosterItem
import dz.estin.registre.core.ui.Secondary
import dz.estin.registre.core.ui.SectionTitle
import dz.estin.registre.core.ui.SessionHeader
import dz.estin.registre.core.ui.SessionRow
import dz.estin.registre.core.ui.screenViewModel
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun AdminSessionsScreen(api: ApiCaller, onSession: (Long) -> Unit) {
    var status by rememberSaveable { mutableStateOf("") }
    val vm = screenViewModel("admin-sessions-$status") {
        val chosen = status.ifEmpty { null }
        // Without a filter the list stops today; planned sessions have their own filter.
        PagedViewModel { cursor ->
            api.call { adminSessions(cursor, chosen, if (chosen == null) LocalDate.now().toString() else null) }
        }
    }
    val options = listOf(
        "" to stringResource(R.string.until_today), "open" to stringResource(R.string.status_open),
        "scheduled" to stringResource(R.string.status_scheduled), "closed" to stringResource(R.string.status_closed),
        "missed" to stringResource(R.string.status_missed), "cancelled" to stringResource(R.string.status_cancelled),
    )
    PagedScreen(
        vm, stringResource(R.string.no_session), key = SessionItem::id,
        header = { item { FilterRow(options, status) { status = it } } },
    ) { SessionRow(it, showTeacher = true) { onSession(it.id) } }
}

@Composable
fun AdminSessionScreen(api: ApiCaller, id: Long, onSession: (Long) -> Unit) {
    val vm = screenViewModel("admin-session-$id") { LoadViewModel { api.call { adminSession(id) } } }
    val actions = screenViewModel("admin-session-action-$id") { ActionViewModel<SessionDetail>() }
    val action by actions.state.collectAsStateWithLifecycle()
    var cancelling by rememberSaveable { mutableStateOf(false) }
    var planning by rememberSaveable { mutableStateOf(false) }
    var correcting by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(action.done) {
        val done = action.done ?: return@LaunchedEffect
        actions.reset()
        if (done.id == id) vm.replace(done) else onSession(done.id) // a makeup is a new session
    }
    val state by vm.state.collectAsStateWithLifecycle()

    LoadScreen(vm) { session ->
        item { SessionHeader(session) }
        action.error?.let { item { ErrorBanner(it) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (session.canCancel) {
                    OutlinedButton({ cancelling = true }, enabled = !action.busy) { Text(stringResource(R.string.cancel_session)) }
                }
                OutlinedButton({ planning = true }, enabled = !action.busy) { Text(stringResource(R.string.plan_makeup)) }
            }
        }
        item { SectionTitle(stringResource(R.string.roster)) }
        if (session.canCorrect) item { Secondary(stringResource(R.string.tap_to_correct)) }
        items(session.roster, key = { it.studentId }) { row ->
            RosterItem(row, if (session.canCorrect && !action.busy) ({ correcting = row.studentId }) else null)
        }
    }

    if (cancelling) {
        ConfirmDialog(
            stringResource(R.string.cancel_session), stringResource(R.string.cancel_warning), stringResource(R.string.cancel_session),
            { actions.run { api.call { cancelSession(id) } } }, { cancelling = false },
        )
    }
    if (planning) {
        MakeupDialog({ request -> actions.run { api.call { planMakeup(id, request) } } }) { planning = false }
    }
    state.value?.roster?.find { it.studentId == correcting }?.let { row ->
        CorrectionDialog(row, { request -> actions.run { api.call { correctAttendance(id, request) } } }) { correcting = null }
    }
}

private val typedDate = DateTimeFormatter.ofPattern("d/M/yyyy")
private val typedTime = DateTimeFormatter.ofPattern("H:mm")

/** What the user typed, in the server's format, or null when it is not a valid slot. */
fun makeupRequest(date: String, start: String, end: String): MakeupRequest? = try {
    val from = LocalTime.parse(start.trim(), typedTime)
    val to = LocalTime.parse(end.trim(), typedTime)
    if (to > from) MakeupRequest(LocalDate.parse(date.trim(), typedDate).toString(), from.toString(), to.toString()) else null
} catch (_: DateTimeException) {
    null
}

@Composable
private fun MakeupDialog(onConfirm: (MakeupRequest) -> Unit, onDismiss: () -> Unit) {
    var date by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf("") }
    var end by rememberSaveable { mutableStateOf("") }
    val request = makeupRequest(date, start, end)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plan_makeup)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.makeup_help))
                OutlinedTextField(date, { date = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.date_field)) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(start, { start = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.start_field)) }, singleLine = true)
                    OutlinedTextField(end, { end = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.end_field)) }, singleLine = true)
                }
            }
        },
        confirmButton = {
            TextButton({ request?.let(onConfirm); onDismiss() }, enabled = request != null) { Text(stringResource(R.string.plan)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.back)) } },
    )
}

@Composable
private fun CorrectionDialog(row: RosterRow, onConfirm: (CorrectionRequest) -> Unit, onDismiss: () -> Unit) {
    var status by rememberSaveable { mutableStateOf(row.status ?: "present") }
    var reason by rememberSaveable { mutableStateOf("") }
    val options = listOf("present" to R.string.present, "absent" to R.string.absent, "justified" to R.string.justified)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(row.name) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(status == value, role = Role.RadioButton) { status = value }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(status == value, onClick = null, Modifier.padding(end = 12.dp))
                        Text(stringResource(label))
                    }
                }
                OutlinedTextField(
                    reason, { reason = it.take(500) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.correction_reason)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                { onConfirm(CorrectionRequest(row.studentId, status, reason.trim())); onDismiss() }, enabled = reason.isNotBlank(),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
