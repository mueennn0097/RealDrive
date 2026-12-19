package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.economy.LevelUpBanner
import com.example.racing.MissionRewardSummary
import com.example.save.SaveRepository
import com.example.systems.AppScreen
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.formatSpeed
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors

@Composable
fun PauseModal(uiState: GameUiState, viewModel: GameViewModel) {
    val c = rdColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        CarbonSurfacePanel(
            accentColor = c.panelBorder,
            alpha = 0.92f,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(0.86f)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MotorsportSectionHeader(
                        "SIMULATOR PAUSED",
                        "${uiState.currentRegion.displayName} • ${uiState.saveData.coins} DC",
                        c.amber
                    )
                    Text(
                        "LVL ${uiState.saveData.playerLevel}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily),
                        color = c.amber
                    )
                }

                Button(
                    onClick = { viewModel.togglePause() },
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                    shape = ForzaPanelShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pause_resume_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("RESUME DRIVING", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }

                if (uiState.activeEvent != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.restartActiveEvent() },
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                            border = BorderStroke(1.dp, c.panelBorder),
                            shape = ForzaPanelShape,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = c.amber)
                            Spacer(Modifier.width(6.dp))
                            Text("Restart Event")
                        }
                        Button(
                            onClick = { viewModel.exitActiveEvent() },
                            colors = ButtonDefaults.buttonColors(containerColor = c.racingRed, contentColor = Color.White),
                            shape = ForzaPanelShape,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Abandon Event")
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.WORLD_MAP) },
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                        border = BorderStroke(1.dp, c.panelBorder),
                        shape = ForzaPanelShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, tint = c.textPrimary); Spacer(Modifier.width(6.dp)); Text("World Map")
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.GARAGE) },
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                        border = BorderStroke(1.dp, c.panelBorder),
                        shape = ForzaPanelShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = c.textPrimary); Spacer(Modifier.width(6.dp)); Text("3D Garage")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.SETTINGS) },
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                        border = BorderStroke(1.dp, c.panelBorder),
                        shape = ForzaPanelShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = c.textPrimary); Spacer(Modifier.width(6.dp)); Text("Settings")
                    }
                    OutlinedButton(
                        onClick = { viewModel.triggerSave(SaveRepository.SLOT_MANUAL) },
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                        border = BorderStroke(1.dp, c.panelBorder),
                        shape = ForzaPanelShape,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_save_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = c.emerald); Spacer(Modifier.width(6.dp)); Text("Save Game")
                    }
                }
                TextButton(
                    onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, tint = c.racingRed)
                    Spacer(Modifier.width(6.dp))
                    Text("Return to Main Menu", color = c.racingRed)
                }
            }
        }
    }
}

@Composable
fun ServiceStationModal(uiState: GameUiState, viewModel: GameViewModel) {
    val c = rdColors
    AlertDialog(
        onDismissRequest = { viewModel.closeServiceModal() },
        containerColor = c.bgMain,
        shape = ForzaPanelShape,
        title = { Text(uiState.nearbyLandmark?.name ?: "Service Station", color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Drive Coins: ${uiState.saveData.coins} DC", color = c.amber)
                Text(
                    "Fuel: ${uiState.physics.fuelLiters.toInt()}L • Condition: ${(uiState.physics.damage.overallCondition() * 100).toInt()}% • Tires: ${(uiState.physics.tireWear * 100).toInt()}%",
                    color = c.textDim
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { viewModel.refuelFull() },
                    shape = ForzaPanelShape,
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent)
                ) { Text("Refuel") }
                OutlinedButton(
                    onClick = { viewModel.repairVehicleFull() },
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.panelBorder),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = c.cardSubsurface, contentColor = c.textPrimary)
                ) { Text("Repair") }
                OutlinedButton(
                    onClick = { viewModel.replaceTires() },
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.panelBorder),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = c.cardSubsurface, contentColor = c.textPrimary)
                ) { Text("Tires") }
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.closeServiceModal() }) { Text("Close", color = c.textDim) }
        }
    )
}

@Composable
fun RaceResultsModal(uiState: GameUiState, viewModel: GameViewModel) {
    val c = rdColors
    val sess = uiState.activeEvent ?: return
    if (!sess.finished) return
    val speedUnit = uiState.saveData.settings.speedUnit
    val coins = if (sess.won) sess.event.rewardCoins else (sess.event.rewardCoins * 0.2f).toInt()
    val xp = if (sess.won) sess.event.rewardXp else (sess.event.rewardXp * 0.25f).toInt()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        CarbonSurfacePanel(
            accentColor = if (sess.won) c.panelBorder else c.racingRed,
            alpha = 0.92f,
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(0.84f).padding(12.dp)
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotorsportSectionHeader(
                    if (sess.won) "EVENT VICTORY" else "EVENT FINISHED",
                    sess.event.title,
                    if (sess.won) c.emerald else c.amber
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Elapsed Time", color = c.textDim)
                    Text("%.2fs".format(sess.elapsedSec), color = c.textPrimary, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                }
                if (sess.event.opponentCount > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Position", color = c.textDim)
                        Text("P${sess.playerPosition} / ${sess.totalRacers}", color = c.amber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                    }
                }
                if (sess.driftScore > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Drift Score", color = c.textDim)
                        Text("${sess.driftScore} pts", color = c.emerald, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Top Speed", color = c.textDim)
                    Text("${formatSpeed(sess.maxSpeedReachedKmh, speedUnit)} ${speedUnit.shortLabel}", color = c.textPrimary, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                }
                sess.reactionTimeSec?.let { rt ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Drag Reaction", color = c.textDim)
                        Text("%.3fs".format(rt), color = c.amber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                    }
                }
                sess.failedReason?.let { Text(it, color = c.racingRed) }
                Text("Rewards Earned: +$coins DC • +$xp XP", color = c.amber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.exitActiveEvent() },
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                        border = BorderStroke(1.dp, c.panelBorder),
                        shape = ForzaPanelShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Continue Roaming", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { viewModel.restartActiveEvent() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                        shape = ForzaPanelShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Race Again", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
fun LevelUpModal(banner: LevelUpBanner, onDismiss: () -> Unit) {
    val c = rdColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgMain,
        shape = ForzaPanelShape,
        title = { Text("LEVEL UP! ${banner.previousLevel} -> ${banner.newLevel}", color = c.amber) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("+${banner.xpGained} XP Gained", color = c.emerald)
                banner.rewardsUnlocked.forEach { Text("• $it", color = c.textPrimary) }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = ForzaPanelShape,
                colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent)
            ) { Text("Continue", fontWeight = FontWeight.SemiBold) }
        }
    )
}

@Composable
fun MissionRewardModal(summary: MissionRewardSummary, onCollect: () -> Unit) {
    val c = rdColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        CarbonSurfacePanel(
            accentColor = c.amber,
            alpha = 0.92f,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.84f).padding(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MotorsportSectionHeader("MISSION PRIZE DELIVERED", summary.missionTitle, c.amber)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Mission Payout", color = c.textDim)
                    Text("+${summary.baseCoinsAwarded} DC", color = c.amber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                }
                if (summary.bonusCarCoinsAwarded > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Owned Car Bonus Payout", color = c.textDim)
                        Text("+${summary.bonusCarCoinsAwarded} DC", color = c.amber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                    }
                }
                summary.unlockedCarName?.let { carName ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Vehicle Unlocked", color = c.textDim)
                        Text(carName, color = c.emerald, style = MaterialTheme.typography.titleMedium)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Driver XP Gained", color = c.textDim)
                    Text("+${summary.xpAwarded} XP (LVL ${summary.newLevel})", color = c.textPrimary, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Updated Balance", color = c.textSecondary)
                    Text("${summary.newTotalCoins} DC", color = c.amber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = BarlowCondensedFamily), fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onCollect,
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                    shape = ForzaPanelShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("collect_mission_reward_btn")
                ) {
                    Text("COLLECT PRIZE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

