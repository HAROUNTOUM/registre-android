package dz.estin.registre.notifications

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dz.estin.registre.R
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.NotificationItem
import dz.estin.registre.core.ui.ActionViewModel
import dz.estin.registre.core.ui.Formats
import dz.estin.registre.core.ui.PagedScreen
import dz.estin.registre.core.ui.PagedViewModel
import dz.estin.registre.core.ui.Panel
import dz.estin.registre.core.ui.Secondary
import dz.estin.registre.core.ui.StatusChip
import dz.estin.registre.core.ui.screenViewModel

@Composable
fun NotificationsScreen(api: ApiCaller, onChanged: () -> Unit) {
    val vm = screenViewModel("notifications") { PagedViewModel { cursor -> api.call { notifications(cursor) } } }
    val marking = screenViewModel("notifications-read") { ActionViewModel<Unit>() }
    val list by vm.state.collectAsStateWithLifecycle()
    val action by marking.state.collectAsStateWithLifecycle()
    LaunchedEffect(action.done) {
        if (action.done != null) {
            marking.reset()
            vm.refresh()
            onChanged()
        }
    }
    PagedScreen(
        vm, stringResource(R.string.no_notification), key = NotificationItem::id,
        header = {
            if (list.items.any { !it.read }) {
                item {
                    TextButton({ marking.run { api.call { readAllNotifications() } } }, enabled = !action.busy) {
                        Text(stringResource(R.string.mark_all_read))
                    }
                }
            }
        },
    ) { item ->
        Panel(onClick = if (item.read) null else ({ marking.run { api.call { readNotification(item.id) } } })) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (!item.read) StatusChip("scheduled", stringResource(R.string.unread))
            }
            if (item.body.isNotBlank()) Text(item.body, Modifier.padding(vertical = 4.dp))
            Secondary(Formats.dateTime(item.createdAt))
        }
    }
}
