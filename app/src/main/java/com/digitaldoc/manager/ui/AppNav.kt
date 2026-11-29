package com.digitaldoc.manager.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.digitaldoc.manager.R
import com.digitaldoc.manager.ui.screens.DashboardScreen
import com.digitaldoc.manager.ui.screens.DocumentDetailScreen
import com.digitaldoc.manager.ui.screens.DocumentsScreen
import com.digitaldoc.manager.ui.screens.FoldersScreen
import com.digitaldoc.manager.ui.screens.RemindersScreen
import com.digitaldoc.manager.ui.screens.ScannerScreen
import com.digitaldoc.manager.ui.screens.SearchScreen
import com.digitaldoc.manager.ui.screens.SettingsScreen

@Composable
fun AppRoot(pendingDocumentId: String?, onDocumentOpened: () -> Unit) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "dashboard"
    val showBottomBar = currentRoute != "scan" && !currentRoute.startsWith("detail")

    LaunchedEffect(pendingDocumentId) {
        if (!pendingDocumentId.isNullOrBlank()) {
            navController.navigate("detail/$pendingDocumentId") { launchSingleTop = true }
            onDocumentOpened()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                AppBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route -> navigateToTab(navController, route) }
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding())
        ) {
            composable("dashboard") {
                DashboardScreen(
                    onOpenDocuments = { navigateToTab(navController, "documents") },
                    onOpenDocument = { navController.navigate("detail/$it") },
                    onOpenFolders = { navController.navigate("folders") },
                    onOpenScan = { navController.navigate("scan") },
                    onOpenReminders = { navigateToTab(navController, "reminders") }
                )
            }
            composable(
                route = "documents?folderId={folderId}",
                arguments = listOf(
                    navArgument("folderId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val folderId = entry.arguments?.getString("folderId")
                DocumentsScreen(
                    folderId = folderId,
                    onBack = if (folderId != null) {
                        { navController.popBackStack(); Unit }
                    } else {
                        null
                    },
                    onOpenDocument = { navController.navigate("detail/$it") },
                    onOpenFolders = { navController.navigate("folders") },
                    onOpenSearch = { navController.navigate("search") },
                    onOpenSubfolder = { navController.navigate("documents?folderId=$it") }
                )
            }
            composable("folders") {
                FoldersScreen(
                    onBack = { navController.popBackStack() },
                    onOpenFolder = { navController.navigate("documents?folderId=$it") }
                )
            }
            composable("search") {
                SearchScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDocument = { navController.navigate("detail/$it") }
                )
            }
            composable("reminders") {
                RemindersScreen(
                    onOpenDocument = { navController.navigate("detail/$it") }
                )
            }
            composable("settings") {
                SettingsScreen()
            }
            composable("scan") {
                ScannerScreen(
                    onClose = { navController.popBackStack() },
                    onSaved = { documentId ->
                        navController.navigate("detail/$documentId") {
                            popUpTo("scan") { inclusive = true }
                        }
                    }
                )
            }
            composable(
                route = "detail/{docId}",
                arguments = listOf(navArgument("docId") { type = NavType.StringType })
            ) { entry ->
                val documentId = entry.arguments?.getString("docId").orEmpty()
                DocumentDetailScreen(
                    documentId = documentId,
                    onBack = { navController.popBackStack() },
                    onDeleted = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun AppBottomBar(currentRoute: String, onNavigate: (String) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = currentRoute == "dashboard",
            onClick = { onNavigate("dashboard") },
            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_dashboard), maxLines = 1) }
        )
        NavigationBarItem(
            selected = currentRoute.startsWith("documents") ||
                currentRoute == "folders" || currentRoute == "search",
            onClick = { onNavigate("documents") },
            icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_documents), maxLines = 1) }
        )
        NavigationBarItem(
            selected = currentRoute == "scan",
            onClick = { onNavigate("scan") },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_camera),
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.nav_scan), maxLines = 1) }
        )
        NavigationBarItem(
            selected = currentRoute == "reminders",
            onClick = { onNavigate("reminders") },
            icon = { Icon(Icons.Filled.Notifications, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_reminders), maxLines = 1) }
        )
        NavigationBarItem(
            selected = currentRoute == "settings",
            onClick = { onNavigate("settings") },
            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_settings), maxLines = 1) }
        )
    }
}

private fun navigateToTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
