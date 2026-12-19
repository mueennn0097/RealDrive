package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.economy.ProgressionRules
import com.example.systems.AppScreen
import com.example.systems.CareerEventsTab
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.systems.GarageTab
import com.example.systems.ProfileEconomyTab
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.GlossyTileIconBadge
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.formatSpeed
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import com.example.vehicles.VehicleCatalog

private data class DockItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String,
    val accent: Color,
    val onClick: () -> Unit
)

@Composable
fun MainMenuScreen(
    uiState: GameUiState,
    viewModel: GameViewModel,
    onQuit: () -> Unit
) {
    val c = rdColors
    val save = uiState.saveData
    val ownedRecord = save.ownedVehicles.firstOrNull { it.vehicleId == save.selectedVehicleId }
        ?: save.ownedVehicles.first()
    val selectedSpec = VehicleCatalog.byId(ownedRecord.vehicleId)
    val effectiveStats = VehicleCatalog.computeEffectiveStats(
        selectedSpec, ownedRecord.upgrades, ownedRecord.customization
    )
    val (_, xpIntoLevel) = ProgressionRules.calculateLevelFromTotalXp(save.totalXp)
    val xpNeeded = ProgressionRules.xpRequiredForLevel(save.playerLevel).coerceAtLeast(1)
    val speedUnit = save.settings.speedUnit

    val daylightTextShadow = Shadow(
        color = Color(0x99000000),
        offset = Offset(0f, 1.5f),
        blurRadius = 3f
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Keep bright 3D daylight scene clear; only subtle top and bottom edge scrims for readability
            .drawBehind {
                val topH = size.height * 0.18f
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
                        startY = 0f,
                        endY = topH
                    ),
                    size = Size(size.width, topH)
                )
                val botH = size.height * 0.22f
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                        startY = size.height - botH,
                        endY = size.height
                    ),
                    topLeft = Offset(0f, size.height - botH),
                    size = Size(size.width, botH)
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        val isCompact = maxHeight < 460.dp || maxWidth < 860.dp
        val showHeaderSubtitle = maxWidth >= 880.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP HEADER: Brand Emblem + World Atmosphere + Driver Profile & Drive Coins
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_app_emblem_1797358375999),
                        contentDescription = "REALDRIVE Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (isCompact) 36.dp else 44.dp)
                            .clip(ForzaPanelShape)
                            .border(1.dp, c.panelBorder, ForzaPanelShape)
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(if (isCompact) 20.dp else 26.dp)
                                    .background(c.amber, RoundedCornerShape(2.dp))
                            )
                            Text(
                                text = "REALDRIVE",
                                style = (if (isCompact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium).copy(
                                    shadow = daylightTextShadow
                                ),
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (showHeaderSubtitle) {
                            Text(
                                text = "OPEN-WORLD MOTORSPORT & DRIVING SIMULATOR",
                                style = MaterialTheme.typography.labelSmall.copy(shadow = daylightTextShadow),
                                color = Color(0xFFE5E8EC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    CarbonSurfacePanel(
                        alpha = 0.72f,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Public, contentDescription = null, tint = c.textDim, modifier = Modifier.size(14.dp))
                            Text(
                                text = uiState.currentRegion.displayName.uppercase(),
                                style = if (isCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                                color = c.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(Icons.Filled.WbSunny, contentDescription = null, tint = c.amber, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${uiState.environment.formattedTime()} ${uiState.environment.weather.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Driver Level, XP Progress, Drive Coins, Daily Bonus, Exit
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CarbonSurfacePanel(
                        alpha = 0.72f,
                        modifier = Modifier.clickable {
                            viewModel.navigateTo(AppScreen.STATISTICS, profileTab = ProfileEconomyTab.OVERVIEW)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = "Driver Profile", tint = c.textDim, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    text = "LVL ${save.playerLevel}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily),
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(Modifier.height(2.dp))
                                LinearProgressIndicator(
                                    progress = { (xpIntoLevel.toFloat() / xpNeeded.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.width(if (isCompact) 56.dp else 86.dp).height(3.dp),
                                    color = c.amber,
                                    trackColor = c.track
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = c.amber, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "${save.coins} DC",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily),
                                        color = c.amber,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = "${save.ownedVehicles.size}/21 CARS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                    color = c.textDim,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    val dailyInteraction = remember { MutableInteractionSource() }
                    val dailyPressed by dailyInteraction.collectIsPressedAsState()
                    val dailyAlpha by animateFloatAsState(if (dailyPressed) 0.84f else 1f, tween(150), label = "daily_alpha")

                    Button(
                        onClick = { viewModel.claimDailyReward() },
                        interactionSource = dailyInteraction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.amber,
                            contentColor = c.textOnBrightAccent
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
                        shape = ForzaPanelShape,
                        contentPadding = PaddingValues(horizontal = if (isCompact) 10.dp else 14.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .graphicsLayer { alpha = dailyAlpha }
                            .testTag("daily_reward_button")
                    ) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = "Claim daily reward", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("DAILY", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }

                    Surface(
                        color = c.racingRed,
                        shape = ForzaPanelShape,
                        border = BorderStroke(1.dp, c.panelBorder)
                    ) {
                        IconButton(
                            onClick = onQuit,
                            modifier = Modifier.size(48.dp).testTag("menu_quit")
                        ) {
                            Icon(Icons.Filled.ExitToApp, contentDescription = "Quit simulator", tint = Color.White)
                        }
                    }
                }
            }

            // MIDDLE HERO STAGE: Left Vehicle Telemetry & Primary Launch Controls; Right Open 3D World Showcase
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = if (isCompact) 4.dp else 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = if (isCompact) 360.dp else 420.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center
                ) {
                    CarbonSurfacePanel(alpha = 0.72f) {
                        Column(
                            modifier = Modifier.padding(if (isCompact) 10.dp else 14.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 9.dp)
                        ) {
                            MotorsportSectionHeader(
                                title = selectedSpec.name,
                                subtitle = "${selectedSpec.category.displayName} • ${selectedSpec.drivetrain.label} • PI ${effectiveStats.performanceIndex}",
                                accentColor = c.amber
                            )
                            if (!isCompact) {
                                Text(
                                    text = "${selectedSpec.engineConfig} • ${selectedSpec.manufacturerStyle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textDim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HeroStatChip("POWER", "${effectiveStats.horsepower.toInt()} HP", c.textPrimary, Modifier.weight(1f))
                                HeroStatChip(
                                    "TOP SPD",
                                    "${formatSpeed(effectiveStats.topSpeedKmh, speedUnit)} ${speedUnit.shortLabel}",
                                    c.textPrimary,
                                    Modifier.weight(1f)
                                )
                                HeroStatChip("0-100", "%.1fs".format(effectiveStats.zeroToHundredSec), c.amber, Modifier.weight(1f))
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val driveInteraction = remember { MutableInteractionSource() }
                                val drivePressed by driveInteraction.collectIsPressedAsState()
                                val driveAlpha by animateFloatAsState(if (drivePressed) 0.85f else 1f, tween(150), label = "drive_alpha")

                                Button(
                                    onClick = { viewModel.continueGame() },
                                    interactionSource = driveInteraction,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(if (isCompact) 44.dp else 50.dp)
                                        .graphicsLayer { alpha = driveAlpha }
                                        .testTag("continue_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.amber,
                                        contentColor = c.textOnBrightAccent
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
                                    shape = ForzaPanelShape
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (uiState.hasSavedGame) "CONTINUE" else "DRIVE NOW",
                                        style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                val roamInteraction = remember { MutableInteractionSource() }
                                val roamPressed by roamInteraction.collectIsPressedAsState()
                                val roamAlpha by animateFloatAsState(if (roamPressed) 0.80f else 1f, tween(150), label = "roam_alpha")

                                OutlinedButton(
                                    onClick = { viewModel.startFreeRoam() },
                                    interactionSource = roamInteraction,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(if (isCompact) 44.dp else 50.dp)
                                        .graphicsLayer { alpha = roamAlpha }
                                        .testTag("free_roam_button"),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = c.bgMain.copy(alpha = 0.88f),
                                        contentColor = c.textPrimary
                                    ),
                                    border = BorderStroke(1.dp, c.panelBorder),
                                    shape = ForzaPanelShape,
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Filled.Explore, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("FREE ROAM", color = c.textPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { viewModel.navigateTo(AppScreen.GARAGE, GarageTab.MY_GARAGE) },
                                    modifier = Modifier.minimumInteractiveComponentSize().height(48.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = c.amber, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CHANGE VEHICLE", color = c.textPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                TextButton(
                                    onClick = { viewModel.requestNewGame() },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .testTag("menu_new_game"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = c.textDim, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("NEW CAREER", color = c.textDim, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                // Right-side unobtrusive live 3D camera orbit cue
                Surface(
                    color = c.panelBg,
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.panelBorder),
                    modifier = Modifier.align(Alignment.Bottom)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = c.textDim, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (isCompact) "DRAG TO ORBIT 3D" else "LIVE 3D WORLD • DRAG TO ORBIT CAMERA",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textDim,
                            maxLines = 1
                        )
                    }
                }
            }

            // BOTTOM HORIZONTAL NAVIGATION DOCK: Flat charcoal Forza cards with subtle category-tinted square
            val dockItems = listOf(
                DockItem("Career", "Mission tiers", Icons.Filled.Flag, "menu_career", c.amber) {
                    viewModel.navigateTo(AppScreen.CAREER_EVENTS, careerTab = CareerEventsTab.CAREER_TIERS)
                },
                DockItem("Racing Events", "6 race modes", Icons.Filled.EmojiEvents, "menu_events", Color(0xFFE5453B)) {
                    viewModel.navigateTo(AppScreen.CAREER_EVENTS, careerTab = CareerEventsTab.RACING_EVENTS)
                },
                DockItem("Challenges", "Daily bonuses", Icons.Filled.MilitaryTech, "menu_challenges", Color(0xFF4CC36A)) {
                    viewModel.navigateTo(AppScreen.CAREER_EVENTS, careerTab = CareerEventsTab.CHALLENGES)
                },
                DockItem("World Map", "GPS & Bengaluru", Icons.Filled.Map, "menu_world_map", Color(0xFF7CA4CC)) {
                    viewModel.navigateTo(AppScreen.WORLD_MAP)
                },
                DockItem("Garage", "3D Showroom", Icons.Filled.Garage, "menu_garage", c.amber) {
                    viewModel.navigateTo(AppScreen.GARAGE, garageTab = GarageTab.MY_GARAGE)
                },
                DockItem("Collection", "21 real cars", Icons.Filled.Storefront, "menu_collection", Color(0xFFD6A84E)) {
                    viewModel.navigateTo(AppScreen.GARAGE, garageTab = GarageTab.DEALERSHIP)
                },
                DockItem("Customize", "Paint & aero", Icons.Filled.Palette, "menu_customize", Color(0xFF9C88B8)) {
                    viewModel.navigateTo(AppScreen.GARAGE, garageTab = GarageTab.CUSTOMIZE)
                },
                DockItem("Profile", "Driver career", Icons.Filled.Person, "menu_profile", Color(0xFF8C97A4)) {
                    viewModel.navigateTo(AppScreen.STATISTICS, profileTab = ProfileEconomyTab.OVERVIEW)
                },
                DockItem("Statistics", "Telemetry & wins", Icons.Filled.BarChart, "menu_stats", Color(0xFF7CA4CC)) {
                    viewModel.navigateTo(AppScreen.STATISTICS, profileTab = ProfileEconomyTab.OVERVIEW)
                },
                DockItem("Achievements", "Trophies", Icons.Filled.EmojiEvents, "menu_achievements", c.amber) {
                    viewModel.navigateTo(AppScreen.STATISTICS, profileTab = ProfileEconomyTab.ACHIEVEMENTS)
                },
                DockItem("Economy", "Drive Coins", Icons.Filled.AccountBalanceWallet, "menu_economy", Color(0xFF4CC36A)) {
                    viewModel.navigateTo(AppScreen.STATISTICS, profileTab = ProfileEconomyTab.ECONOMY)
                },
                DockItem("Settings", "Theme & sim", Icons.Filled.Settings, "menu_settings", Color(0xFF8C97A4)) {
                    viewModel.navigateTo(AppScreen.SETTINGS)
                }
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(dockItems) { item ->
                    val dockInteraction = remember { MutableInteractionSource() }
                    val dockPressed by dockInteraction.collectIsPressedAsState()
                    val dockBg = if (dockPressed) c.surfaceElevated else c.bgMain.copy(alpha = 0.86f)
                    Surface(
                        color = dockBg,
                        shape = ForzaPanelShape,
                        border = BorderStroke(1.dp, c.panelBorder),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .width(if (isCompact) 136.dp else 146.dp)
                            .height(if (isCompact) 54.dp else 64.dp)
                            .testTag(item.tag)
                            .clickable(interactionSource = dockInteraction, indication = null, onClick = item.onClick)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            GlossyTileIconBadge(
                                topColor = item.accent,
                                borderColor = item.accent.copy(alpha = 0.35f),
                                modifier = Modifier.size(if (isCompact) 32.dp else 36.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = item.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textDim,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.confirmNewGameOpen) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissNewGameDialog() },
            containerColor = c.bgMain,
            shape = ForzaPanelShape,
            title = { Text("Start New Career?", color = c.textPrimary) },
            text = {
                Text(
                    "This will permanently reset your Drive Coins, owned vehicles, performance upgrades, and career records.",
                    color = c.textDim
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmNewGame() },
                    colors = ButtonDefaults.buttonColors(containerColor = c.racingRed, contentColor = Color.White),
                    shape = ForzaPanelShape
                ) { Text("Reset & Start") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissNewGameDialog() }) { Text("Cancel", color = c.textDim) }
            }
        )
    }
}

@Composable
private fun HeroStatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val c = rdColors
    Surface(
        color = c.cardSubsurface,
        shape = ForzaPanelShape,
        border = BorderStroke(1.dp, c.panelBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.textDim)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = BarlowCondensedFamily),
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
