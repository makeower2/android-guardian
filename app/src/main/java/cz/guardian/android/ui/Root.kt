package cz.guardian.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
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
import cz.guardian.android.ui.screens.IdentityScreen
import cz.guardian.android.ui.screens.IdItemsScreen
import cz.guardian.android.ui.screens.IdSearchScreen
import cz.guardian.android.ui.screens.IdFindingsScreen
import cz.guardian.android.ui.screens.IdFindingEditScreen
import cz.guardian.android.ui.screens.IdCatalogScreen
import cz.guardian.android.ui.screens.IdServiceScreen
import cz.guardian.android.ui.screens.IdRequestsScreen
import cz.guardian.android.ui.screens.IdRequestEditScreen
import cz.guardian.android.ui.screens.IdHistoryScreen

enum class Tab(val label: String, val icon: ImageVector, val inBar: Boolean = true) {
    HOME("Domů", Icons.Filled.Home),
    CHECKS("Kontroly", Icons.Filled.CheckCircle),
    PEOPLE("Přístupy", Icons.Filled.Person),
    IDENTITY("Identita", Icons.Filled.AccountCircle),
    APPS("Aplikace", Icons.AutoMirrored.Filled.List),
    HISTORY("Historie", Icons.Filled.DateRange),
    /** Nastavení je od verze 0.3 v ikoně ⚙ na Domů, aby dolní lišta měla 6 položek. */
    SETTINGS("Nastavení", Icons.Filled.Settings, inBar = false),
}

sealed interface Route {
    data class Check(val id: String) : Route
    data class App(val pkg: String) : Route
    data class GuideRoute(val id: String) : Route
    data object Protection : Route
    data object Firewall : Route
    data object Cleanup : Route
    // ---- Ochrana identity ----
    data object IdItems : Route
    data class IdSearch(val type: cz.guardian.android.identity.IdType) : Route
    data object IdFindings : Route
    data class IdFinding(val id: Long, val url: String?, val category: String?) : Route
    data object IdCatalog : Route
    data class IdService(val id: String) : Route
    data object IdRequests : Route
    data class IdRequest(val id: Long, val findingId: Long?, val serviceId: String?) : Route
    data object IdHistory : Route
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
            Notifier.TARGET_IDENTITY -> { stack.clear(); tab = Tab.IDENTITY }
            Notifier.TARGET_REQUESTS -> { stack.clear(); tab = Tab.IDENTITY; stack.add(Route.IdRequests) }
            Notifier.TARGET_UPDATE -> { stack.clear(); tab = Tab.SETTINGS }
            else -> { stack.clear(); tab = Tab.HOME }
        }
        vm.consumeTarget()
    }

    // Odkaz sdílený z prohlížeče → nový nález v modulu identity.
    LaunchedEffect(s.pendingShare) {
        val url = s.pendingShare ?: return@LaunchedEffect
        stack.clear(); tab = Tab.IDENTITY; stack.add(Route.IdFinding(0, url, null))
        vm.consumeShare()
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
                Tab.entries.filter { it.inBar }.forEach { t ->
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
                    Tab.IDENTITY -> IdentityScreen(s, vm, nav)
                }
                is Route.Check -> CheckDetailScreen(s, top.id, vm, nav, opened)
                is Route.App -> AppDetailScreen(s, top.pkg, nav, opened)
                is Route.GuideRoute -> GuideScreen(s, top.id, vm, nav, opened)
                Route.Protection -> ProtectionScreen(s, vm, nav, opened)
                Route.Firewall -> FirewallScreen(s, vm, nav, opened)
                Route.Cleanup -> CleanupScreen(s, vm, nav, opened)
                Route.IdItems -> IdItemsScreen(s, vm, nav)
                is Route.IdSearch -> IdSearchScreen(s, vm, nav, top.type)
                Route.IdFindings -> IdFindingsScreen(s, vm, nav)
                is Route.IdFinding -> IdFindingEditScreen(s, vm, nav, top.id, top.url, top.category)
                Route.IdCatalog -> IdCatalogScreen(s, nav)
                is Route.IdService -> IdServiceScreen(s, vm, nav, top.id)
                Route.IdRequests -> IdRequestsScreen(s, nav)
                is Route.IdRequest -> IdRequestEditScreen(s, vm, nav, top.id, top.findingId, top.serviceId)
                Route.IdHistory -> IdHistoryScreen(s, nav)
            }
        }
    }
}
