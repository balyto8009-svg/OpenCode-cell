package com.agencia.envios.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.agencia.envios.ui.screens.BagDetailScreen
import com.agencia.envios.ui.screens.BagsScreen
import com.agencia.envios.ui.screens.CombosScreen
import com.agencia.envios.ui.screens.DeliveriesScreen
import com.agencia.envios.ui.screens.DeliveryDetailScreen
import com.agencia.envios.ui.screens.MapScreen
import com.agencia.envios.ui.screens.NotificationsScreen
import com.agencia.envios.ui.screens.RemittancesScreen
import com.agencia.envios.ui.screens.RepartoScreen
import com.agencia.envios.ui.screens.SettingsScreen

private data class Destination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val destinations = listOf(
    Destination("bags", "Bultos", Icons.Default.Inventory2),
    Destination("reparto", "Reparto", Icons.Default.Route),
    Destination("remittances", "Remesas", Icons.Default.AttachMoney),
    Destination("combos", "Combos", Icons.Default.ShoppingBag),
    Destination("notifications", "Avisos", Icons.Default.Notifications),
    Destination("settings", "Ajustes", Icons.Default.Settings),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(vm: MainViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val isDetail = route?.startsWith("bag/") == true || route?.startsWith("delivery/") == true
    val snackbarHostState = remember { SnackbarHostState() }
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    val outboxCount by vm.outboxCount.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!isDetail) {
                TopAppBar(
                    title = { Text(titleFor(route)) },
                    actions = {
                        IconButton(
                            onClick = vm::syncNow,
                            enabled = !syncState.running,
                        ) {
                            BadgedBox(
                                badge = {
                                    if (outboxCount > 0) {
                                        Badge { Text(outboxCount.toString()) }
                                    }
                                },
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Sincronizar")
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (!isDetail) {
                NavigationBar {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = route == destination.route,
                            onClick = {
                                if (route != destination.route) {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            if (syncState.running) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            NavHost(
                navController = navController,
                startDestination = "bags",
                modifier = Modifier.weight(1f),
            ) {
                composable("bags") {
                    BagsScreen(vm = vm, onOpenBag = { bagId ->
                        navController.navigate("bag/$bagId")
                    })
                }
                composable("reparto") {
                    RepartoScreen(vm = vm, onOpenDelivery = { packageId ->
                        navController.navigate("delivery/$packageId")
                    })
                }
                composable("deliveries") {
                    DeliveriesScreen(vm = vm, onOpenDelivery = { packageId ->
                        navController.navigate("delivery/$packageId")
                    })
                }
                composable("deliveries") {
                    DeliveriesScreen(vm = vm, onOpenDelivery = { packageId ->
                        navController.navigate("delivery/$packageId")
                    })
                }
                composable("map") {
                    MapScreen(vm = vm)
                }
                composable("remittances") {
                    RemittancesScreen(vm = vm)
                }
                composable("combos") {
                    CombosScreen(vm = vm)
                }
                composable("notifications") {
                    NotificationsScreen(vm = vm)
                }
                composable("settings") {
                    SettingsScreen(vm = vm)
                }
                composable(
                    route = "bag/{bagId}",
                    arguments = listOf(navArgument("bagId") { type = NavType.StringType }),
                ) { entry ->
                    BagDetailScreen(
                        vm = vm,
                        bagId = entry.arguments?.getString("bagId").orEmpty(),
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = "delivery/{packageId}",
                    arguments = listOf(navArgument("packageId") { type = NavType.StringType }),
                ) { entry ->
                    DeliveryDetailScreen(
                        vm = vm,
                        packageId = entry.arguments?.getString("packageId").orEmpty(),
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

private fun titleFor(route: String?): String {
    return destinations.firstOrNull { it.route == route }?.label ?: "Agencia"
}
