package dz.estin.registre.student

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dz.estin.registre.R
import dz.estin.registre.core.network.Absence
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.Justification
import dz.estin.registre.core.network.SubjectStats
import dz.estin.registre.core.ui.EmptyMessage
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
import dz.estin.registre.core.ui.StatusChip
import dz.estin.registre.core.ui.screenViewModel

@Composable
fun StudentSummaryScreen(api: ApiCaller, onJustify: () -> Unit) {
    val vm = screenViewModel("student-summary") { LoadViewModel { api.call { studentSummary() } } }
    LoadScreen(vm) { summary ->
        val warnings = summary.subjects.filter(SubjectStats::atThreshold)
        items(warnings) { ThresholdWarning(it) }
        if (summary.recentAbsences.any(Absence::canJustify)) {
            item { Button(onJustify, Modifier.fillMaxWidth()) { Text(stringResource(R.string.justify)) } }
        }
        item { SectionTitle(stringResource(R.string.by_subject)) }
        if (summary.subjects.isEmpty()) item { EmptyMessage(stringResource(R.string.no_closed_session)) }
        items(summary.subjects) { SubjectPanel(it) }
        if (summary.recentAbsences.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.recent_absences)) }
            items(summary.recentAbsences) { AbsenceRow(it) }
        }
    }
}

@Composable
private fun ThresholdWarning(stats: SubjectStats) {
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.errorContainer) {
        Text(
            pluralStringResource(R.plurals.threshold_warning, stats.absences, stats.absences, stats.subject, stats.threshold),
            Modifier.padding(16.dp), MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun SubjectPanel(stats: SubjectStats) {
    val percent = if (stats.held == 0) 0 else 100 * stats.present / stats.held
    Panel {
        RateBar(stats.subject, percent)
        Secondary(stringResource(R.string.subject_detail, stats.present, stats.held, stats.unjustified, stats.justified))
    }
}

@Composable
fun AbsenceRow(absence: Absence) {
    val detail = "${Formats.day(absence.date)} · ${absence.start}"
    ItemRow(
        absence.subject,
        if (absence.canJustify) detail + " · " + stringResource(R.string.can_justify) else detail,
        absence.status, absence.statusLabel,
    )
}

@Composable
fun StudentAbsencesScreen(api: ApiCaller, onJustify: () -> Unit) {
    val vm = screenViewModel("student-absences") { PagedViewModel { cursor -> api.call { studentAbsences(cursor) } } }
    PagedScreen(
        vm, stringResource(R.string.no_absence), key = Absence::id,
        header = { item { Button(onJustify, Modifier.fillMaxWidth()) { Text(stringResource(R.string.justify)) } } },
    ) { AbsenceRow(it) }
}

@Composable
fun StudentJustificationsScreen(api: ApiCaller, onJustify: () -> Unit) {
    val vm = screenViewModel("student-justifications") {
        PagedViewModel { cursor -> api.call { studentJustifications(cursor) } }
    }
    PagedScreen(
        vm, stringResource(R.string.no_justification), key = Justification::id,
        header = { item { Button(onJustify, Modifier.fillMaxWidth()) { Text(stringResource(R.string.justify)) } } },
    ) { JustificationPanel(it) }
}

@Composable
private fun JustificationPanel(item: Justification) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Secondary(stringResource(R.string.sent_on, Formats.dateTime(item.createdAt)), Modifier.weight(1f))
            StatusChip(item.status, item.statusLabel)
        }
        Text(item.reason, Modifier.padding(top = 8.dp))
        Column(Modifier.padding(top = 6.dp)) {
            item.absences.forEach { Secondary("${it.subject} · ${Formats.day(it.date)}") }
        }
        if (item.observation.isNotBlank()) {
            Text(
                stringResource(R.string.admin_answer, item.observation), Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}
