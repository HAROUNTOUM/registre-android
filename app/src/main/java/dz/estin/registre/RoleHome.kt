package dz.estin.registre

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dz.estin.registre.admin.AdminJustificationScreen
import dz.estin.registre.admin.AdminJustificationsScreen
import dz.estin.registre.admin.AdminSessionScreen
import dz.estin.registre.admin.AdminSessionsScreen
import dz.estin.registre.admin.AlertsScreen
import dz.estin.registre.admin.DashboardScreen
import dz.estin.registre.admin.HoursScreen
import dz.estin.registre.admin.LedgerScreen
import dz.estin.registre.admin.MoreScreen
import dz.estin.registre.admin.ScansScreen
import dz.estin.registre.core.network.Role
import dz.estin.registre.core.session.Session
import dz.estin.registre.core.ui.AppIcon
import dz.estin.registre.core.ui.ConfirmDialog
import dz.estin.registre.core.ui.LoadViewModel
import dz.estin.registre.core.ui.screenViewModel
import dz.estin.registre.notifications.NotificationsScreen
import dz.estin.registre.student.JustifyScreen
import dz.estin.registre.student.StudentAbsencesScreen
import dz.estin.registre.student.StudentJustificationsScreen
import dz.estin.registre.student.StudentSummaryScreen
import dz.estin.registre.teacher.TeacherSessionScreen
import dz.estin.registre.teacher.TeacherSessionsScreen

private class Tab(
    val route: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:StringRes val shortLabel: Int = label, // must fit the bar with large text
)

private val studentTabs = listOf(
    Tab("summary", R.string.attendance, R.drawable.ic_chart),
    Tab("absences", R.string.absences, R.drawable.ic_absence),
    Tab("justifications", R.string.justifications, R.drawable.ic_file),
)
private val teacherTabs = listOf(Tab("sessions", R.string.my_sessions, R.drawable.ic_calendar))
private val adminTabs = listOf(
    Tab("dashboard", R.string.dashboard, R.drawable.ic_chart, R.string.home),
    Tab("sessions", R.string.sessions, R.drawable.ic_calendar),
    Tab("justifications", R.string.justifications, R.drawable.ic_file),
    Tab("more", R.string.more, R.drawable.ic_more),
)

private val otherTitles = mapOf(
    "justify" to R.string.justify, "notifications" to R.string.notifications, "session/{id}" to R.string.session,
    "justification/{id}" to R.string.justification, "ledger" to R.string.absences, "alerts" to R.string.alerts,
    "hours" to R.string.hours, "scans" to R.string.scans,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleHome(container: AppContainer, session: Session) {
    val tabs = when (session.role) {
        Role.STUDENT -> studentTabs
        Role.TEACHER -> teacherTabs
        Role.ADMIN -> adminTabs
    }
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route ?: tabs.first().route
    val tab = tabs.find { it.route == route }
    val me = screenViewModel("me-${session.token.hashCode()}") { LoadViewModel { container.api.call { me() } } }
    val profile by me.state.collectAsStateWithLifecycle()
    var leaving by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(route) { me.refresh() } // keeps the unread count current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(tab?.label ?: otherTitles[route] ?: R.string.app_name)) },
                navigationIcon = {
                    if (tab == null) IconButton({ nav.popBackStack() }) { AppIcon(R.drawable.ic_back, stringResource(R.string.back)) }
                },
                actions = {
                    if (route != "notifications") NotificationsButton(profile.value?.unreadNotifications ?: 0) { nav.open("notifications") }
                    if (tab != null) IconButton({ leaving = true }) { AppIcon(R.drawable.ic_logout, stringResource(R.string.sign_out)) }
                },
            )
        },
        bottomBar = { if (tabs.size > 1 && tab != null) Tabs(tabs, route, nav) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(nav, startDestination = tabs.first().route) {
                when (session.role) {
                    Role.STUDENT -> studentScreens(container, nav)
                    Role.TEACHER -> teacherScreens(container, nav)
                    Role.ADMIN -> adminScreens(container, nav)
                }
                composable("notifications") { NotificationsScreen(container.api, me::refresh) }
            }
        }
    }
    if (leaving) {
        ConfirmDialog(
            stringResource(R.string.sign_out), stringResource(R.string.sign_out_question, session.name), stringResource(R.string.sign_out),
            container::signOut, { leaving = false },
        )
    }
}

@Composable
private fun NotificationsButton(unread: Int, onClick: () -> Unit) {
    val description = if (unread == 0) stringResource(R.string.notifications) else pluralStringResource(R.plurals.unread_count, unread, unread)
    IconButton(onClick) {
        BadgedBox({ if (unread > 0) Badge { Text(if (unread > 99) "99+" else "$unread") } }) { AppIcon(R.drawable.ic_bell, description) }
    }
}

@Composable
private fun Tabs(tabs: List<Tab>, current: String, nav: NavHostController) {
    NavigationBar {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = tab.route == current, onClick = { nav.openTab(tab.route) },
                icon = { AppIcon(tab.icon) }, label = { Text(stringResource(tab.shortLabel), maxLines = 1) },
            )
        }
    }
}

private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.startDestinationId) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun NavGraphBuilder.idScreen(route: String, content: @Composable (Long) -> Unit) =
    composable("$route/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry: NavBackStackEntry ->
        content(requireNotNull(entry.arguments).getLong("id"))
    }

private fun NavGraphBuilder.studentScreens(container: AppContainer, nav: NavHostController) {
    val justify = { nav.open("justify") }
    composable("summary") { StudentSummaryScreen(container.api, justify) }
    composable("absences") { StudentAbsencesScreen(container.api, justify) }
    composable("justifications") { StudentJustificationsScreen(container.api, justify) }
    composable("justify") {
        JustifyScreen(container.api, container.documents) {
            nav.popBackStack()
            nav.openTab("justifications")
        }
    }
}

private fun NavGraphBuilder.teacherScreens(container: AppContainer, nav: NavHostController) {
    composable("sessions") { TeacherSessionsScreen(container.api) { nav.open("session/$it") } }
    idScreen("session") { TeacherSessionScreen(container.api, it) }
}

private fun NavGraphBuilder.adminScreens(container: AppContainer, nav: NavHostController) {
    composable("dashboard") { DashboardScreen(container.api, { nav.openTab("justifications") }, { nav.open("alerts") }) }
    composable("sessions") { AdminSessionsScreen(container.api) { nav.open("session/$it") } }
    idScreen("session") { id -> AdminSessionScreen(container.api, id) { nav.navigate("session/$it") } }
    composable("justifications") { AdminJustificationsScreen(container.api) { nav.open("justification/$it") } }
    idScreen("justification") { AdminJustificationScreen(container.api, container.documents, it) }
    composable("more") {
        MoreScreen({ nav.open("ledger") }, { nav.open("alerts") }, { nav.open("hours") }, { nav.open("scans") })
    }
    composable("ledger") { LedgerScreen(container.api) }
    composable("alerts") { AlertsScreen(container.api) }
    composable("hours") { HoursScreen(container.api) }
    composable("scans") { ScansScreen(container.api) }
}
