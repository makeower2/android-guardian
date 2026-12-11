package cz.guardian.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.ui.screens.AppDetailScreen
import cz.guardian.android.ui.screens.AppsScreen
import cz.guardian.android.ui.screens.CheckDetailScreen
import cz.guardian.android.ui.screens.ChecksScreen
import cz.guardian.android.ui.screens.GuideScreen
import cz.guardian.android.ui.screens.HistoryScreen
import cz.guardian.android.ui.screens.HomeScreen
import cz.guardian.android.ui.screens.OnboardingScreen
import cz.guardian.android.ui.screens.PeopleScreen
import cz.guardian.android.ui.screens.ProtectionScreen
import cz.guardian.android.ui.screens.FirewallScreen
import cz.guardian.android.ui.screens.CleanupScreen
import cz.guardian.android.work.Notifier
import cz.guardian.android.ui.screens.SettingsScreen

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Domů", Icons.Filled.Home),
    CHECKS("Kontroly", Icons.Filled.CheckCircle),
    PEOPLE("Přístupy", Icons.Filled.Person),
    APPS("Aplikace", Icons.AutoMirrored.Filled.List),
    HISTORY("Historie", Icons.Filled.DateRange),
    SETTINGS("Nastavení", Icons.Filled.Settings),
}

sealed interface Route {
    data class Check(val id: String) : Route
    data class App(val pkg: String) : Route
    data class GuideRoute(val id: String) : Route
    data object Protection : Route
    data object Firewall : Route
    data object Cleanup : Route
}

/** Jednoduchá navigace bez další knihovny: záložky + zásobník detailů. */
class Nav(private val stack: MutableList<Route>, val goTab: (Tab) -> Unit) {
    fun go(r: Route) { stack.add(r) }
    fun back() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

@Composable
fun GuardianRoot(vm: GuardianViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()

    if (!s.onboarded) {
        OnboardingScreen(onStart = vm::completeOnboarding)
        return
    }

    LaunchedEffect(Unit) { if (s.report == null && !s.scanning) vm.scan("Kontrola při spuštění") }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    val stack = remember { mutableStateListOf<Route>() }
    val nav = remember { Nav(stack) { t -> stack.clear(); tab = t } }
    BackHandler(enabled = stack.isNotEmpty()) { nav.back() }
    BackHandler(enabled = stack.isEmpty() && tab != Tab.HOME) { tab = Tab.HOME }

    LaunchedEffect(s.pendingTarget) {
        when (s.pendingTarget) {
            null -> return@LaunchedEffect
            Notifier.TARGET_FIREWALL -> { stack.clear(); tab = Tab.HOME; stack.add(Route.Firewall) }
            Notifier.TARGET_CLEANUP -> { stack.clear(); tab = Tab.HOME; stack.add(Route.Cleanup) }
            Notifier.TARGET_HISTORY -> { stack.clear(); tab = Tab.HISTORY }
            else -> { stack.clear(); tab = Tab.HOME }
        }
        vm.consumeTarget()
    }

    val opened: (SettingsAction) -> Unit = { a -> if (Actions.isSettings(a)) vm.leftForSettings(a.label) }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(s.message) {
        s.message?.let { snack.showSnackbar(it); vm.consumeMessage() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t && stack.isEmpty(),
                        onClick = { stack.clear(); tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (val top = stack.lastOrNull()) {
                null -> when (tab) {
                    Tab.HOME -> HomeScreen(s, vm, nav, opened)
                    Tab.CHECKS -> ChecksScreen(s, vm, nav)
                    Tab.PEOPLE -> PeopleScreen(s, nav)
                    Tab.APPS -> AppsScreen(s, vm, nav)
                    Tab.HISTORY -> HistoryScreen(s, vm)
                    Tab.SETTINGS -> SettingsScreen(s, vm, opened)
                }
                is Route.Check -> CheckDetailScreen(s, top.id, vm, nav, opened)
                is Route.App -> AppDetailScreen(s, top.pkg, nav, opened)
                is Route.GuideRoute -> GuideScreen(s, top.id, vm, nav, opened)
                Route.Protection -> ProtectionScreen(s, vm, nav, opened)
                Route.Firewall -> FirewallScreen(s, vm, nav, opened)
                Route.Cleanup -> CleanupScreen(s, vm, nav, opened)
            }
        }
    }
}
