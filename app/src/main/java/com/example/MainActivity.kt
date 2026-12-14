package com.example

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.*
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StrikeOpsTheme {
                StrikeOpsApp()
            }
        }
    }
}

@Composable
fun StrikeOpsApp(vm: MainViewModel = viewModel()) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val selectedMode by vm.selectedMode.collectAsStateWithLifecycle()
    val selectedMap by vm.selectedMap.collectAsStateWithLifecycle()
    val selectedDiff by vm.selectedDifficulty.collectAsStateWithLifecycle()
    val selectedSide by vm.selectedSide.collectAsStateWithLifecycle()
    val lobbyState by vm.lobbyState.collectAsStateWithLifecycle()
    val discoveredLobbies by vm.discoveredLobbies.collectAsStateWithLifecycle()
    val activeSimulation by vm.activeSimulation.collectAsStateWithLifecycle()
    val hudState by vm.hudState.collectAsStateWithLifecycle()
    val matchSummary by vm.matchSummary.collectAsStateWithLifecycle()
    val showSettings by vm.showSettings.collectAsStateWithLifecycle()
    val showHudEditor by vm.showHudEditor.collectAsStateWithLifecycle()

    val activity = LocalContext.current as? Activity
    val shouldLockLandscape = (activeSimulation != null && profile.controls.combatLandscapeLock) || showHudEditor
    DisposableEffect(shouldLockLandscape) {
        if (shouldLockLandscape) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val sim = activeSimulation
        if (sim != null) {
            CombatHudScreen(
                simulation = sim,
                hud = hudState,
                profile = profile,
                matchSummary = matchSummary,
                onHudUpdate = { vm.updateHudFromRenderer(it) },
                onOpenSettings = { vm.openSettings() },
                onExitMatch = { vm.exitMatchEarly() },
                onDismissSummary = { vm.dismissMatchSummary() }
            )
        } else {
            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopProfileBar(
                        profile = profile,
                        onRankClick = { vm.selectTab(MainTab.PROFILE) },
                        onOpenSettings = { vm.openSettings() }
                    )
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = TacticalSurface,
                        contentColor = TextPrimary
                    ) {
                        MainTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                MainTab.HOME -> Icons.Default.SportsEsports
                                MainTab.LOBBY -> Icons.Default.Wifi
                                MainTab.INVENTORY -> Icons.Default.Inventory
                                MainTab.CASES -> Icons.Default.CardGiftcard
                                MainTab.PROFILE -> Icons.Default.Person
                            }
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { vm.selectTab(tab) },
                                icon = { Icon(icon, contentDescription = tab.titleRu) },
                                label = { Text(tab.titleRu, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TacticalGold,
                                    selectedTextColor = TacticalGold,
                                    indicatorColor = TacticalGold.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        MainTab.HOME -> HomePlayScreen(
                            profile = profile,
                            selectedMode = selectedMode,
                            selectedMap = selectedMap,
                            selectedDifficulty = selectedDiff,
                            selectedSide = selectedSide,
                            onSelectMode = { vm.setMode(it) },
                            onSelectMap = { vm.setMap(it) },
                            onSelectDifficulty = { vm.setDifficulty(it) },
                            onSelectSide = { vm.setPreferredSide(it) },
                            onStartSoloMatch = { vm.startSoloBotMatch() },
                            onOpenLanLobby = { vm.selectTab(MainTab.LOBBY) }
                        )

                        MainTab.LOBBY -> LanLobbyScreen(
                            profile = profile,
                            lobbyState = lobbyState,
                            discoveredLobbies = discoveredLobbies,
                            selectedMode = selectedMode,
                            selectedMap = selectedMap,
                            selectedDifficulty = selectedDiff,
                            localIp = remember { vm.lanManager.getLocalIpAddress() },
                            onCreateLobby = { vm.createLanLobby() },
                            onJoinIp = { vm.joinLanLobby(it) },
                            onSwitchTeam = { vm.switchMyLobbyTeam(it) },
                            onSelectMode = { vm.setMode(it) },
                            onSelectMap = { vm.setMap(it) },
                            onSelectDifficulty = { vm.setDifficulty(it) },
                            onStartMatch = { vm.startLanMatch() },
                            onLeaveLobby = { vm.leaveLanLobby() }
                        )

                        MainTab.INVENTORY -> InventoryScreen(
                            profile = profile,
                            onEquipSkin = { vm.equipSkin(it) },
                            onSellSkin = { vm.sellOwnedSkin(it) }
                        )

                        MainTab.CASES -> CasesScreen(
                            profile = profile,
                            soundEngine = vm.soundEngine,
                            onRollCase = { c, gold -> vm.rollCaseDrop(c, gold) },
                            onEquipSkin = { vm.equipSkin(it) }
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            profile = profile,
                            onUpdateNickname = { vm.updateNickname(it) },
                            onUpdateSettings = { s, snd, hap, dyn ->
                                vm.updateSettings(s, snd, hap, dyn)
                            },
                            onOpenSettings = { vm.openSettings() }
                        )
                    }
                }
            }
        }

        if (showSettings && !showHudEditor) {
            SettingsScreen(
                controls = profile.controls,
                onUpdateControls = { vm.updateControls(it) },
                onResetControls = { vm.resetControls() },
                onOpenHudEditor = { vm.openHudEditor() },
                onClose = { vm.closeSettings() }
            )
        }

        if (showHudEditor) {
            HudLayoutEditorScreen(
                controls = profile.controls,
                onSaveLayout = { newLayout ->
                    vm.updateControls { it.copy(hudLayout = newLayout) }
                },
                onClose = { vm.closeHudEditor() }
            )
        }
    }
}
