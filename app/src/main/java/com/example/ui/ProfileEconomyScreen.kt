package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.economy.AchievementId
import com.example.economy.ProgressionRules
import com.example.systems.AppScreen
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.systems.ProfileEconomyTab
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.MotorsportSectionBackdrop
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.formatSpeed
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors

@Composable
fun ProfileEconomyScreen(uiState: GameUiState, viewModel: GameViewModel) {
    BackHandler { viewModel.navigateTo(AppScreen.MAIN_MENU) }
    val c = rdColors
    val save = uiState.saveData
    val stats = save.stats
    val speedUnit = save.settings.speedUnit
    val (_, xpIntoLevel) = ProgressionRules.calculateLevelFromTotalXp(save.totalXp)
    val xpNeeded = ProgressionRules.xpRequiredForLevel(save.playerLevel).coerceAtLeast(1)

    val backdropRes = R.drawable.ic_app_emblem_1797358375999

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxHeight < 460.dp || maxWidth < 860.dp

        MotorsportSectionBackdrop(
            drawableRes = backdropRes,
            contentDescription = "Driver Statistics and Achievements Backdrop",
            accentGlow = c.bgGlow
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(if (isCompact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
        ) {
            CarbonSurfacePanel(alpha = 0.80f, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = if (isCompact) 4.dp else 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = c.racingRed,
                            shape = ForzaPanelShape
                        ) {
                            IconButton(onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        }
                        Icon(Icons.Filled.Person, contentDescription = null, tint = c.amber, modifier = Modifier.size(if (isCompact) 18.dp else 22.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                "DRIVER PROFILE, STATS & ECONOMY",
                                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Level ${save.playerLevel} • Skill Rating ${stats.drivingSkillRating} • ${save.coins} DC",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.claimDailyReward() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                        shape = ForzaPanelShape,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Daily Bonus", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }

            CarbonSurfacePanel(alpha = 0.78f) {
                TabRow(
                    selectedTabIndex = uiState.profileEconomyTab.ordinal,
                    containerColor = Color.Transparent,
                    contentColor = c.amber
                ) {
                    ProfileEconomyTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            ProfileEconomyTab.OVERVIEW -> Icons.Filled.BarChart
                            ProfileEconomyTab.ACHIEVEMENTS -> Icons.Filled.EmojiEvents
                            ProfileEconomyTab.ECONOMY -> Icons.Filled.AccountBalanceWallet
                        }
                        if (isCompact) {
                            Tab(
                                selected = uiState.profileEconomyTab == tab,
                                onClick = { viewModel.setProfileEconomyTab(tab) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(tab.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Tab(
                                selected = uiState.profileEconomyTab == tab,
                                onClick = { viewModel.setProfileEconomyTab(tab) },
                                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) }
                            )
                        }
                    }
                }
            }

            when (uiState.profileEconomyTab) {
                ProfileEconomyTab.OVERVIEW -> {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)) {
                        CarbonSurfacePanel(accentColor = c.cyan, modifier = Modifier.weight(1f)) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MotorsportSectionHeader("Driver Telemetry", "Level ${save.playerLevel} Career", c.cyanBright)
                                Text("$xpIntoLevel / $xpNeeded XP to next level", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                                LinearProgressIndicator(
                                    progress = { (xpIntoLevel.toFloat() / xpNeeded.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = c.fill,
                                    trackColor = c.track
                                )
                                StatLine(Icons.Filled.Route, "Total Distance", "%.2f km".format(stats.totalDistanceMeters / 1000f), c.textPrimary)
                                StatLine(Icons.Filled.Speed, "Top Speed Recorded", "${formatSpeed(stats.highestSpeedKmh, speedUnit)} ${speedUnit.shortLabel}", c.gold)
                                StatLine(Icons.Filled.EmojiEvents, "Race Win / Loss", "${stats.totalWins} W / ${stats.totalLosses} L", c.emerald)
                                StatLine(Icons.Filled.TrendingUp, "Best Drift Score", "${stats.bestDriftScore} pts", c.cyan)
                                StatLine(Icons.Filled.MilitaryTech, "Skill Rating", "${stats.drivingSkillRating} / 999", c.gold)
                            }
                        }

                        CarbonSurfacePanel(accentColor = c.emerald, modifier = Modifier.weight(1f)) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MotorsportSectionHeader("Career Milestones", "${save.completedEventIds.size} Events Won", c.emerald)
                                StatLine(Icons.Filled.DirectionsCar, "Vehicles Owned", "${save.ownedVehicles.size} / 21", c.gold)
                                StatLine(Icons.Filled.Explore, "Regions Explored", "${save.discoveredRegions.size} / 6", c.cyan)
                                StatLine(Icons.Filled.EmojiEvents, "Achievements", "${save.unlockedAchievements.size} / ${AchievementId.entries.size}", c.emerald)
                                StatLine(Icons.Filled.AccountBalanceWallet, "Lifetime Earnings", "${stats.totalCoinsEarned} DC", c.gold)
                                Spacer(Modifier.height(6.dp))
                                Text("Session Mode", style = MaterialTheme.typography.labelLarge, color = c.cyan)
                                Text(uiState.multiplayerOfflineReason, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                            }
                        }
                    }
                }

                ProfileEconomyTab.ACHIEVEMENTS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(AchievementId.entries) { ach ->
                            val unlocked = save.unlockedAchievements.contains(ach.name)
                            CarbonSurfacePanel(accentColor = if (unlocked) c.gold else c.border) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(ach.title, style = MaterialTheme.typography.titleMedium, color = if (unlocked) c.gold else c.textPrimary)
                                        Text("${ach.description} (+${ach.rewardCoins} DC)", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                                    }
                                    Icon(
                                        Icons.Filled.EmojiEvents,
                                        contentDescription = ach.title,
                                        tint = if (unlocked) c.gold else c.textMuted.copy(alpha = 0.55f),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                ProfileEconomyTab.ECONOMY -> {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CarbonSurfacePanel(accentColor = c.gold, modifier = Modifier.weight(0.85f)) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MotorsportSectionHeader("Drive Coins Balance", "Official Career Currency", c.gold)
                                Text("${save.coins} DC", style = MaterialTheme.typography.displayMedium, color = c.gold, fontWeight = FontWeight.Bold)
                                Text("Lifetime Earned: ${stats.totalCoinsEarned} DC", style = MaterialTheme.typography.bodyMedium, color = c.emerald)
                                Spacer(Modifier.height(4.dp))
                                Text("Daily Challenges", style = MaterialTheme.typography.titleMedium, color = c.cyan)
                                viewModel.dailyChallenges.forEach { ch ->
                                    val claimed = save.claimedDailyChallengeIds.contains(ch.id)
                                    Surface(
                                        color = c.cardSubsurface,
                                        shape = ForzaPanelShape,
                                        border = BorderStroke(1.dp, c.border)
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(ch.title, style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                                                Text("+${ch.rewardCoins} DC", style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = c.amber)
                                            }
                                            Button(
                                                onClick = { viewModel.claimDailyChallenge(ch) },
                                                enabled = !claimed,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = c.amber,
                                                    contentColor = c.textOnBrightAccent,
                                                    disabledContainerColor = c.cardSubsurface,
                                                    disabledContentColor = c.textDim
                                                ),
                                                shape = ForzaPanelShape,
                                                modifier = Modifier.height(48.dp)
                                            ) { Text(if (claimed) "Done" else "Claim", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold) }
                                        }
                                    }
                                }
                            }
                        }

                        CarbonSurfacePanel(modifier = Modifier.weight(1.15f)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MotorsportSectionHeader("Transaction Ledger", "Recent Drive Coin Activity", c.emerald)
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(save.transactions) { tx ->
                                        Surface(
                                            color = c.cardSubsurface,
                                            shape = ForzaPanelShape,
                                            border = BorderStroke(1.dp, c.panelBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(tx.title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                                Text(
                                                    "${if (tx.amount >= 0) "+" else ""}${tx.amount} DC",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily),
                                                    color = if (tx.amount >= 0) c.emerald else c.racingRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(icon: ImageVector, label: String, value: String, color: Color) {
    val c = rdColors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        }
        Text(value, style = MaterialTheme.typography.labelLarge, color = color)
    }
}
