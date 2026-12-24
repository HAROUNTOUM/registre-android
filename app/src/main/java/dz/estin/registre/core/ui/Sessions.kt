package dz.estin.registre.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dz.estin.registre.R
import dz.estin.registre.core.network.RosterRow
import dz.estin.registre.core.network.SessionDetail
import dz.estin.registre.core.network.SessionItem

@Composable
fun SessionRow(session: SessionItem, showTeacher: Boolean, onClick: () -> Unit) {
    val lines = buildList {
        add("${Formats.day(session.date)} · ${session.start}–${session.end}")
        add("${session.group} · ${session.room}")
        if (showTeacher) add(session.teacher)
        if (session.makeup) add(stringResource(R.string.makeup))
    }
    ItemRow(session.subject, lines.joinToString("\n"), session.status, session.statusLabel, onClick)
}

@Composable
fun SessionHeader(session: SessionDetail) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(session.subject, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            StatusChip(session.status, session.statusLabel)
        }
        Column(Modifier.padding(top = 6.dp)) {
            Text("${Formats.longDay(session.date)}, ${session.start}–${session.end}")
            Secondary("${session.group} · ${session.room}")
            Secondary(session.teacher)
        }
        val present = session.roster.count { it.status == "present" }
        Text(
            stringResource(R.string.present_count, present, session.roster.size), Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
fun RosterItem(row: RosterRow, onClick: (() -> Unit)? = null) {
    val late = row.late && row.status == "present"
    ItemRow(
        row.name, if (row.manual) stringResource(R.string.corrected_by_admin) else "",
        if (late) "late" else row.status, if (late) stringResource(R.string.late) else row.statusLabel, onClick,
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.back)) } },
    )
}
