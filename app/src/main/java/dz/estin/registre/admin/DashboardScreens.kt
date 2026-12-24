package dz.estin.registre.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dz.estin.registre.R
import dz.estin.registre.core.network.Alert
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.HourRow
import dz.estin.registre.core.network.ScanItem
import dz.estin.registre.core.ui.Formats
import dz.estin.registre.core.ui.ItemRow
import dz.estin.registre.core.ui.LoadScreen
import dz.estin.registre.core.ui.LoadViewModel
import dz.estin.registre.core.ui.PagedScreen
import dz.estin.registre.core.ui.PagedViewModel
import dz.estin.registre.core.ui.Panel
import dz.estin.registre.core.ui.RateBar
import dz.estin.registre.core.ui.Secondary
import dz.estin.registre.core.ui.SectionTitle
import dz.estin.registre.core.ui.screenViewModel

@Composable
fun DashboardScreen(api: ApiCaller, onJustifications: () -> Unit, onAlerts: () -> Unit) {
    val vm = screenViewModel("admin-dashboard") { LoadViewModel { api.call { dashboard() } } }
    LoadScreen(vm) { d ->
        item {
            Panel {
                Secondary(stringResource(R.string.overall_rate))
                Text("${d.overallRate} %", style = MaterialTheme.typography.displaySmall)
                Secondary(stringResource(R.string.sessions_done, d.sessionsDone, d.sessionsScheduled))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Counter(d.pendingJustifications, stringResource(R.string.to_review), onJustifications)
                Counter(d.alertCount, stringResource(R.string.alerts), onAlerts)
            }
        }
        item {
            Panel {
                Text(stringResource(R.string.absences_summary, d.unjustified, d.justified), style = MaterialTheme.typography.titleSmall)
                Secondary(stringResource(R.string.school_summary, d.students, d.teachers, d.groups, d.subjects))
            }
        }
        listOf(R.string.by_group to d.byGroup, R.string.by_subject to d.bySubject).forEach { (title, rates) ->
            if (rates.isNotEmpty()) {
                item { SectionTitle(stringResource(title)) }
                item {
                    Panel {
                        rates.forEach { RateBar(it.name, it.rate, if (it.total == 0) "—" else "${it.rate} %") }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Counter(value: Int, label: String, onClick: () -> Unit) {
    Panel(Modifier.weight(1f), onClick) {
        Text("$value", style = MaterialTheme.typography.headlineMedium)
        Secondary(label)
    }
}

@Composable
fun MoreScreen(onLedger: () -> Unit, onAlerts: () -> Unit, onHours: () -> Unit, onScans: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        listOf(
            Triple(R.string.absences, R.string.ledger_help, onLedger),
            Triple(R.string.alerts, R.string.alerts_help, onAlerts),
            Triple(R.string.hours, R.string.hours_help, onHours),
            Triple(R.string.scans, R.string.scans_help, onScans),
        ).forEach { (title, help, open) ->
            Panel(onClick = open) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Secondary(stringResource(help))
            }
        }
        Secondary(stringResource(R.string.web_only), Modifier.padding(top = 8.dp))
    }
}

/** One choice among [options] (value to label). */
@Composable
fun FilterRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) -> FilterChip(value == selected, { onSelect(value) }, { Text(label) }) }
    }
}

@Composable
fun LedgerScreen(api: ApiCaller) {
    var filter by rememberSaveable { mutableStateOf("") }
    val vm = screenViewModel("admin-ledger-$filter") {
        val atThreshold = filter.toIntOrNull()
        PagedViewModel { cursor -> api.call { ledger(cursor, atThreshold) } }
    }
    val options = listOf("" to stringResource(R.string.all_students), "1" to stringResource(R.string.at_threshold))
    PagedScreen(vm, stringResource(R.string.no_absence), header = { item { FilterRow(options, filter) { filter = it } } }) { row ->
        ItemRow(
            row.student,
            "${row.subject} · ${row.group}\n" + stringResource(R.string.subject_detail, row.present, row.held, row.unjustified, row.justified),
            if (row.atThreshold) "absent" else null, stringResource(R.string.absence_short, row.absences),
        )
    }
}

@Composable
fun AlertsScreen(api: ApiCaller) {
    val vm = screenViewModel("admin-alerts") { PagedViewModel { cursor -> api.call { alerts(cursor) } } }
    PagedScreen(vm, stringResource(R.string.no_alert), key = Alert::id) {
        ItemRow(it.student, "${it.subject}\n${Formats.dateTime(it.createdAt)}", "absent", stringResource(R.string.absence_short, it.absences))
    }
}

@Composable
fun HoursScreen(api: ApiCaller) {
    var granularity by rememberSaveable { mutableStateOf("total") }
    val vm = screenViewModel("admin-hours-$granularity") {
        val chosen = granularity
        PagedViewModel { cursor -> api.call { hours(cursor, chosen) } }
    }
    val options = listOf(
        "total" to stringResource(R.string.total), "week" to stringResource(R.string.week),
        "month" to stringResource(R.string.month), "semester" to stringResource(R.string.semester),
    )
    PagedScreen(vm, stringResource(R.string.no_hours), header = { item { FilterRow(options, granularity) { granularity = it } } }) {
        HoursPanel(it)
    }
}

@Composable
private fun HoursPanel(row: HourRow) {
    val percent = if (row.plannedHours <= 0.0) 0 else (100 * row.doneHours / row.plannedHours).toInt()
    Panel {
        RateBar(row.teacher, percent, stringResource(R.string.done_of_planned, Formats.hours(row.doneHours), Formats.hours(row.plannedHours)))
        Secondary("${row.period} · " + stringResource(R.string.hours_to_come, Formats.hours(row.upcomingHours)))
    }
}

@Composable
fun ScansScreen(api: ApiCaller) {
    var filter by rememberSaveable { mutableStateOf("") }
    val vm = screenViewModel("admin-scans-$filter") {
        val refused = filter.toIntOrNull()
        PagedViewModel { cursor -> api.call { scans(cursor, refused) } }
    }
    val options = listOf("" to stringResource(R.string.all_scans), "1" to stringResource(R.string.refused_scans))
    PagedScreen(vm, stringResource(R.string.no_scan), key = ScanItem::id, header = { item { FilterRow(options, filter) { filter = it } } }) {
        val detail = listOfNotNull(Formats.dateTime(it.at), it.reader, it.message.ifBlank { null }).joinToString("\n")
        ItemRow(
            it.user ?: stringResource(R.string.unknown_card), detail, if (it.ok) "ok" else "refused",
            stringResource(if (it.ok) R.string.scan_ok else R.string.scan_refused),
        )
    }
}
