package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.CloningProgressDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LaunchConsoleDialog
import com.example.ui.components.RootPromptDialog
import com.example.ui.screens.ConsoleLogsScreen
import com.example.ui.screens.PhoneAppsScreen
import com.example.ui.screens.SandboxDashboardScreen
import com.example.ui.screens.VirtualRootManagerScreen
import com.example.ui.theme.BorderDark
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.TerminalGreenContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBackground
import com.example.viewmodel.MainTab
import com.example.viewmodel.RootBoxViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootBoxApp(
    viewModel: RootBoxViewModel,
    modifier: Modifier = Modifier
) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val clonedApps by viewModel.clonedApps.collectAsStateWithLifecycle()
    val phoneApps by viewModel.phoneApps.collectAsStateWithLifecycle()
    val isLoadingPhoneApps by viewModel.isLoadingPhoneApps.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val isCloning by viewModel.isCloning.collectAsStateWithLifecycle()
    val cloningProgress by viewModel.cloningProgress.collectAsStateWithLifecycle()
    val cloningMessage by viewModel.cloningStatusMessage.collectAsStateWithLifecycle()
    val targetCloningApp by viewModel.cloningTargetApp.collectAsStateWithLifecycle()
    val launchingApp by viewModel.launchingApp.collectAsStateWithLifecycle()
    val launchLogs by viewModel.launchConsoleLogs.collectAsStateWithLifecycle()
    val rootPrompt by viewModel.rootPrompt.collectAsStateWithLifecycle()
    val appToDelete by viewModel.appToDelete.collectAsStateWithLifecycle()
    val storageUsage by viewModel.virtualStorageUsage.collectAsStateWithLifecycle()
    val sandboxLogs by viewModel.sandboxLogs.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        Text(
                            text = "ROOT",
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 20.sp,
                            color = TerminalGreen
                        )
                        Text(
                            text = "BOX",
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 20.sp,
                            color = TextPrimary
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(TerminalGreenContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "SANDBOX V1.0",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = TerminalGreen
                            )
                        }
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = CyberCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = storageUsage,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = TextPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceDark,
                    titleContentColor = TextPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceDark,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == MainTab.SANDBOX,
                    onClick = { viewModel.selectTab(MainTab.SANDBOX) },
                    icon = { Icon(Icons.Default.ViewInAr, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_sandbox), fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = VoidBackground,
                        selectedTextColor = TerminalGreen,
                        indicatorColor = TerminalGreen,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_sandbox_apps")
                )

                NavigationBarItem(
                    selected = currentTab == MainTab.PHONE_APPS,
                    onClick = { viewModel.selectTab(MainTab.PHONE_APPS) },
                    icon = { Icon(Icons.Default.AddCircleOutline, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_phone_apps), fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = VoidBackground,
                        selectedTextColor = CyberCyan,
                        indicatorColor = CyberCyan,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_phone_apps")
                )

                NavigationBarItem(
                    selected = currentTab == MainTab.ROOT_MANAGER,
                    onClick = { viewModel.selectTab(MainTab.ROOT_MANAGER) },
                    icon = { Icon(Icons.Default.Security, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_root_manager), fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = VoidBackground,
                        selectedTextColor = TerminalGreen,
                        indicatorColor = TerminalGreen,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_root_manager")
                )

                NavigationBarItem(
                    selected = currentTab == MainTab.CONSOLE,
                    onClick = { viewModel.selectTab(MainTab.CONSOLE) },
                    icon = { Icon(Icons.Default.Terminal, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_console), fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = VoidBackground,
                        selectedTextColor = CyberCyan,
                        indicatorColor = CyberCyan,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("tab_console_logs")
                )
            }
        },
        containerColor = VoidBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab_transition",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { tab ->
            when (tab) {
                MainTab.SANDBOX -> SandboxDashboardScreen(
                    clonedApps = clonedApps,
                    storageUsage = storageUsage,
                    onNavigateToImport = { viewModel.selectTab(MainTab.PHONE_APPS) },
                    onLaunchApp = { app -> viewModel.launchClonedApp(app) },
                    onUpdateRootPolicy = { pkg, status -> viewModel.updateRootPolicy(pkg, status) },
                    onDeleteApp = { app -> viewModel.requestDeleteApp(app) }
                )

                MainTab.PHONE_APPS -> PhoneAppsScreen(
                    phoneApps = phoneApps,
                    isLoading = isLoadingPhoneApps,
                    searchQuery = searchQuery,
                    selectedFilter = selectedFilter,
                    onSearchChange = { viewModel.onSearchQueryChange(it) },
                    onFilterChange = { viewModel.onFilterChange(it) },
                    onCloneApp = { app -> viewModel.startCloningApp(app) }
                )

                MainTab.ROOT_MANAGER -> VirtualRootManagerScreen(
                    clonedApps = clonedApps,
                    onUpdatePolicy = { pkg, status -> viewModel.updateRootPolicy(pkg, status) },
                    onSimulateSuRequest = { app -> viewModel.triggerSimulatedSuRequest(app) }
                )

                MainTab.CONSOLE -> ConsoleLogsScreen(
                    logs = sandboxLogs,
                    onClearLogs = { viewModel.clearLogs() }
                )
            }
        }

        // Active Dialogs
        if (isCloning) {
            CloningProgressDialog(
                targetApp = targetCloningApp,
                progress = cloningProgress,
                statusMessage = cloningMessage
            )
        }

        if (launchingApp != null) {
            LaunchConsoleDialog(
                app = launchingApp,
                logs = launchLogs,
                onDismiss = { viewModel.dismissLaunchDialog() }
            )
        }

        if (rootPrompt != null) {
            RootPromptDialog(
                request = rootPrompt,
                onGrant = { remember -> viewModel.grantRootPrompt(remember) },
                onDeny = { remember -> viewModel.denyRootPrompt(remember) }
            )
        }

        if (appToDelete != null) {
            ConfirmDeleteDialog(
                app = appToDelete,
                onConfirm = { viewModel.confirmDeleteApp() },
                onDismiss = { viewModel.dismissDeleteDialog() }
            )
        }
    }
}
