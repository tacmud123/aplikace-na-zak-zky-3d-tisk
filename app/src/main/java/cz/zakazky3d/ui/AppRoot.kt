package cz.zakazky3d.ui

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import cz.zakazky3d.*

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    ORDERS("orders", "Zakázky", Icons.Rounded.Layers),
    CALC("calc", "Kalkulačka", Icons.Rounded.Calculate),
    SETTINGS("settings", "Nastavení", Icons.Rounded.Tune),
}

private fun editRoute(draft: Order) = "edit?draft=${Uri.encode(AppJson.encodeToString(draft))}"

@Composable
fun AppRoot(store: Store, target: NavTarget?, onTargetHandled: () -> Unit) {
    val data by store.data.collectAsStateWithLifecycle()
    val dark = isDark(data.settings.theme)
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(dark, activity) {
        val clear = Color.Transparent.toArgb()
        val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity?.enableEdgeToEdge(style, style)
    }
    AppTheme(data.settings.theme) {
        val nav = rememberNavController()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            NavHost(nav, startDestination = Tab.ORDERS.route) {
                composable(Tab.ORDERS.route) {
                    OrdersScreen(data, { TabBar(nav) },
                        onOpen = { nav.navigate("detail/$it") }, onNew = { nav.navigate(editRoute(Order())) })
                }
                composable(Tab.CALC.route) {
                    CalculatorTab(data, { TabBar(nav) }, onNewOrder = { nav.navigate(editRoute(Order().withCalc(it))) },
                        onAssign = { order, calc ->
                            store.save(order.withCalc(calc))
                            nav.navigate("detail/${order.id}")
                        })
                }
                composable(Tab.SETTINGS.route) { SettingsScreen(store, data) { TabBar(nav) } }
                composable("detail/{id}") { entry ->
                    val order = data.orders.find { it.id == entry.arguments?.getString("id") }
                    if (order == null) LaunchedEffect(Unit) { nav.popBackStack() }
                    else DetailScreen(order, data.settings, onBack = { nav.popBackStack() },
                        onChange = store::save, onDelete = { store.delete(order) },
                        onEdit = { nav.navigate("edit?id=${order.id}") })
                }
                composable("edit?id={id}&draft={draft}", listOf(
                    navArgument("id") { type = NavType.StringType; nullable = true },
                    navArgument("draft") { type = NavType.StringType; nullable = true },
                )) { entry ->
                    val initial = remember {
                        entry.arguments?.getString("id")?.let(store::order)
                            ?: entry.arguments?.getString("draft")?.let { AppJson.decodeFromString<Order>(it) }
                            ?: Order()
                    }
                    EditScreen(initial, isNew = store.order(initial.id) == null, data.settings,
                        onClose = { nav.popBackStack() }, onSave = { store.save(it); nav.popBackStack() })
                }
            }
        }
        LaunchedEffect(target) {
            when (target) {
                is NavTarget.Open -> nav.navigate("detail/${target.id}") { launchSingleTop = true }
                is NavTarget.Create -> nav.navigate(editRoute(target.draft))
                null -> return@LaunchedEffect
            }
            onTargetHandled()
        }
    }
}

@Composable
private fun TabBar(nav: NavHostController) {
    val current = nav.currentBackStackEntryAsState().value?.destination?.route
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = current == tab.route,
                onClick = {
                    nav.navigate(tab.route) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, null) }, label = { Text(tab.label) },
            )
        }
    }
}
