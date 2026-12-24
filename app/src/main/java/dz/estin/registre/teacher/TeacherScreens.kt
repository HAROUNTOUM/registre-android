package dz.estin.registre.teacher

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dz.estin.registre.R
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.SessionDetail
import dz.estin.registre.core.ui.ActionViewModel
import dz.estin.registre.core.ui.BusyButton
import dz.estin.registre.core.ui.ConfirmDialog
import dz.estin.registre.core.ui.EmptyMessage
import dz.estin.registre.core.ui.ErrorBanner
import dz.estin.registre.core.ui.Formats
import dz.estin.registre.core.ui.LoadScreen
import dz.estin.registre.core.ui.LoadViewModel
import dz.estin.registre.core.ui.Panel
import dz.estin.registre.core.ui.RosterItem
import dz.estin.registre.core.ui.Secondary
import dz.estin.registre.core.ui.SectionTitle
import dz.estin.registre.core.ui.SessionHeader
import dz.estin.registre.core.ui.SessionRow
import dz.estin.registre.core.ui.screenViewModel

@Composable
fun TeacherSessionsScreen(api: ApiCaller, onSession: (Long) -> Unit) {
    val vm = screenViewModel("teacher-sessions") { LoadViewModel { api.call { teacherSessions() } } }
    LoadScreen(vm) { data ->
        data.monthHours?.let { month ->
            item {
                Panel {
                    Secondary(stringResource(R.string.this_month))
                    Text(Formats.hours(month.doneHours), style = MaterialTheme.typography.displaySmall)
                    Secondary(stringResource(R.string.month_detail, month.sessionsDone, Formats.hours(month.plannedHours)))
                }
            }
        }
        item { SectionTitle(stringResource(R.string.upcoming)) }
        if (data.upcoming.isEmpty()) item { EmptyMessage(stringResource(R.string.no_upcoming)) }
        items(data.upcoming, key = { it.id }) { SessionRow(it, showTeacher = false) { onSession(it.id) } }
        if (data.recent.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.recent)) }
            items(data.recent, key = { it.id }) { SessionRow(it, showTeacher = false) { onSession(it.id) } }
        }
    }
}

@Composable
fun TeacherSessionScreen(api: ApiCaller, id: Long) {
    val vm = screenViewModel("teacher-session-$id") { LoadViewModel { api.call { teacherSession(id) } } }
    val closing = screenViewModel("teacher-close-$id") { ActionViewModel<SessionDetail>() }
    val action by closing.state.collectAsStateWithLifecycle()
    var confirming by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(action.done) { action.done?.let(vm::replace) }

    LoadScreen(vm) { session ->
        item { SessionHeader(session) }
        action.error?.let { item { ErrorBanner(it) } }
        if (session.canClose) {
            item { BusyButton(stringResource(R.string.close_session), action.busy, { confirming = true }, Modifier.fillMaxWidth()) }
        }
        item { SectionTitle(stringResource(R.string.roster)) }
        items(session.roster, key = { it.studentId }) { RosterItem(it) }
    }
    if (confirming) {
        ConfirmDialog(
            stringResource(R.string.close_session), stringResource(R.string.close_warning), stringResource(R.string.close_confirm),
            { closing.run { api.call { closeSession(id) } } }, { confirming = false },
        )
    }
}
