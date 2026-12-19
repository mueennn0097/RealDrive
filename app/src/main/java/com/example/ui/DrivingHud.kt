package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import com.example.map.BengaluruGeoProjection
import com.example.map.BengaluruMapLoadState
import com.example.map.BengaluruMapRenderer
import com.example.map.BengaluruMapRenderer.drawActiveGpsRoute
import com.example.map.BengaluruMapRenderer.drawCachedBaseLayer
import com.example.map.BengaluruMapRenderer.drawCarChevron
import com.example.map.BengaluruMapRenderer.drawScaleBarAndNorth
import com.example.map.BengaluruMapRenderer.drawTargetOrEdgeArrow
import com.example.map.BengaluruMapRenderer.drawVectorRoadsInBounds
import com.example.map.BengaluruMapRepository
import com.example.physics.TransmissionMode
import com.example.racing.MissionManager
import com.example.racing.RaceMode
import com.example.save.HudLayoutMode
import com.example.save.TouchControlStyle
import com.example.systems.AppScreen
import com.example.systems.CareerEventsTab
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.ui.components.AnimatedDigitalCounter
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.formatSpeed
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import com.example.vehicles.VehicleCatalog
import com.example.weather.WeatherType
import com.example.world.GpsRoute
import com.example.world.LandmarkType
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun DrivingHud(
    uiState: GameUiState,
    viewModel: GameViewModel
) {
    BackHandler { viewModel.togglePause() }

    val c = rdColors
    val p = uiState.physics
    val spec = VehicleCatalog.byId(uiState.saveData.selectedVehicleId)
    val env = uiState.environment
    val settings = uiState.saveData.settings
    val rpmNorm = (p.rpm / spec.redlineRpm).coerceIn(0f, 1f)
    val fuelNorm = (p.fuelLiters / spec.fuelCapacityLiters).coerceIn(0f, 1f)
    val hudScale = settings.hudScale.coerceIn(0.82f, 1.22f)
    val showMinimap = settings.hudLayoutMode == HudLayoutMode.FULL && settings.hudShowMinimap
    val showAssists = settings.hudLayoutMode != HudLayoutMode.MINIMAL && settings.hudShowAssists
    val showTelemetry = settings.hudLayoutMode != HudLayoutMode.MINIMAL && settings.hudShowTelemetry

    val gearText = when {
        p.currentGear < 0 -> "R"
        p.currentGear == 0 -> "N"
        else -> p.currentGear.toString()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        val isCompact = maxHeight < 460.dp || maxWidth < 860.dp
        val isUltraCompact = maxWidth < 700.dp || maxHeight < 380.dp
        val hudMaxWidth = maxWidth

        // TOP LANDSCAPE TELEMETRY BAR
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                // LEFT: Region + Weather + Time + Currency & Level
                CarbonSurfacePanel(
                    accentColor = c.panelBorder,
                    alpha = 0.72f,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = if (isCompact) 215.dp else 320.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.WbSunny, contentDescription = null, tint = c.amber, modifier = Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = uiState.currentRegion.displayName.uppercase(),
                                style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${env.formattedTime()} • Clear • ${p.currentSurface.displayName}${if (!p.isOnRoad) " (OFF-ROAD)" else if (p.isNearRoadEdge) " (EDGE)" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!p.isOnRoad) c.amber else c.textDim,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (settings.hudLayoutMode == HudLayoutMode.FULL && !isUltraCompact) {
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = c.amber, modifier = Modifier.size(12.dp))
                                    Text(
                                        "${uiState.saveData.coins} DC",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                        color = c.amber,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    "LVL ${uiState.saveData.playerLevel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                    color = c.textDim,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // CENTER: Forza Digital Speedometer + Segmented Shift-Light RPM + Square Gear Badge
                CarbonSurfacePanel(
                    accentColor = if (rpmNorm > 0.88f) c.racingRed else c.panelBorder,
                    alpha = 0.72f
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = if (isCompact) 10.dp else (16 * hudScale).dp,
                            vertical = if (isCompact) 4.dp else 6.dp
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                AnimatedDigitalCounter(
                                    targetValue = formatSpeed(p.speedKmh, settings.speedUnit),
                                    color = c.textPrimary,
                                    style = if (isCompact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium
                                )
                                Text(
                                    text = settings.speedUnit.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Surface(
                                color = when {
                                    p.currentGear < 0 -> c.racingRed
                                    rpmNorm > 0.90f -> c.amber
                                    else -> c.cardSubsurface
                                },
                                shape = ForzaPanelShape,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        p.currentGear < 0 -> c.racingRed
                                        rpmNorm > 0.90f -> c.amber
                                        else -> c.panelBorder
                                    }
                                )
                            ) {
                                Text(
                                    text = gearText,
                                    modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 11.dp, vertical = if (isCompact) 3.dp else 5.dp),
                                    style = (if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium).copy(fontFamily = BarlowCondensedFamily),
                                    color = when {
                                        p.currentGear < 0 -> Color.White
                                        rpmNorm > 0.90f -> c.textOnBrightAccent
                                        else -> c.textPrimary
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (showTelemetry) {
                                Column {
                                    Text(
                                        text = "${p.rpm.toInt()} RPM",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                        color = if (rpmNorm > 0.88f) c.racingRed else c.amber,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = uiState.cameraMode.displayName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textDim,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(3.dp))
                        SegmentedRpmBar(
                            rpmNorm = rpmNorm,
                            baseColor = c.textPrimary,
                            amber = c.amber,
                            red = c.racingRed,
                            track = c.track,
                            modifier = Modifier.width((if (isCompact) 140f else 210f * hudScale).dp).height(5.dp)
                        )
                    }
                }

                // RIGHT: Quick Cockpit Action Cluster
                CarbonSurfacePanel(
                    accentColor = c.panelBorder,
                    alpha = 0.72f,
                    modifier = Modifier.widthIn(max = hudMaxWidth * 0.42f)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.cycleCamera() },
                            modifier = Modifier.size(48.dp).testTag("hud_camera_btn")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Switch camera", tint = c.textPrimary)
                        }
                        IconButton(
                            onClick = { viewModel.toggleHeadlights() },
                            modifier = Modifier.size(48.dp).testTag("hud_lights_btn")
                        ) {
                            Icon(
                                Icons.Filled.Highlight,
                                contentDescription = "Headlights",
                                tint = if (uiState.highBeamsOn || uiState.headlightsOn) c.amber else c.textDim
                            )
                        }
                        IconButton(
                            onClick = { viewModel.cycleHudLayoutMode() },
                            modifier = Modifier.size(48.dp).testTag("hud_layout_btn")
                        ) {
                            Icon(Icons.Filled.Layers, contentDescription = "Cycle HUD layout", tint = c.textPrimary)
                        }
                        IconButton(
                            onClick = { viewModel.navigateTo(AppScreen.WORLD_MAP) },
                            modifier = Modifier.size(48.dp).testTag("hud_map_btn")
                        ) {
                            Icon(Icons.Filled.Map, contentDescription = "World map", tint = c.textPrimary)
                        }
                        IconButton(
                            onClick = { viewModel.togglePause() },
                            modifier = Modifier.size(48.dp).testTag("hud_pause_btn")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = c.textPrimary)
                        }
                    }
                }
            }

            // Active Event / Race Timing Strip
            uiState.activeEvent?.let { evt ->
                if (evt.countdownSec <= 0f) {
                    CarbonSurfacePanel(
                        accentColor = c.racingRed,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(evt.event.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = c.amber)
                            Text("TIME %.1fs".format(evt.elapsedSec), style = MaterialTheme.typography.labelMedium.copy(fontFamily = BarlowCondensedFamily), color = c.textPrimary)
                            if (evt.event.opponentCount > 0) {
                                Text("POS P${evt.playerPosition}/${evt.totalRacers}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily), color = c.amber)
                            }
                            if (evt.event.laps > 1) {
                                Text("LAP ${evt.currentLap}/${evt.event.laps}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = BarlowCondensedFamily), color = c.textPrimary)
                            }
                            if (evt.event.mode == RaceMode.DRIFT) {
                                Text("DRIFT ${evt.driftScore} (x%.1f)".format(evt.currentDriftCombo), style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily), color = c.emerald)
                            } else {
                                Text("CP ${evt.checkpointIndex + 1}/${evt.event.checkpoints.size}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = c.textDim)
                            }
                        }
                    }
                }
            }

            // Active Career Mission Compact Tracker (only shown when a mission is ACTIVE)
            val activeMission = remember(uiState.saveData) { MissionManager.getActiveMission(uiState.saveData) }
            if (activeMission != null) {
                CarbonSurfacePanel(
                    accentColor = c.panelBorder,
                    alpha = 0.72f,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = if (isCompact) 320.dp else 400.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "MISSION: ${activeMission.def.title.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                activeMission.formattedProgress(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                color = c.amber,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(c.track)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(activeMission.progressFraction)
                                    .fillMaxHeight()
                                    .background(c.amber)
                            )
                        }
                    }
                }
            }

            // Celebratory Mission Complete Strip
            uiState.missionCompleteBanner?.let { done ->
                CarbonSurfacePanel(
                    accentColor = c.emerald,
                    alpha = 0.90f,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("MISSION COMPLETE: ${done.title.uppercase()}", style = MaterialTheme.typography.labelLarge, color = c.emerald)
                        Button(
                            onClick = { viewModel.claimMissionReward(done.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                            shape = ForzaPanelShape,
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("CLAIM", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Low Fuel Warning / Interactive Landmark Prompt
            Row(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (fuelNorm < 0.16f) {
                    Surface(
                        color = c.racingRed.copy(alpha = 0.90f),
                        shape = ForzaPanelShape,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (p.fuelLiters <= 0.05f) "OUT OF FUEL! Visit Fuel Station" else "LOW FUEL (${p.fuelLiters.toInt()}L)",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
                uiState.nearbyLandmark?.let { lm ->
                    Button(
                        onClick = { viewModel.openNearbyServiceStation() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                        shape = ForzaPanelShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("interact_landmark_btn")
                    ) {
                        val icon = when (lm.type) {
                            LandmarkType.FUEL_STATION -> Icons.Filled.LocalGasStation
                            LandmarkType.GARAGE, LandmarkType.REPAIR_SERVICE -> Icons.Filled.Build
                            else -> Icons.Filled.DirectionsCar
                        }
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ENTER ${lm.name.uppercase()} [E]", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // DRAMATIC 3-2-1-GO COUNTDOWN OVERLAY
        uiState.activeEvent?.let { evt ->
            if (evt.countdownSec > 0f) {
                val count = ceil(evt.countdownSec).toInt().coerceIn(1, 3)
                CarbonSurfacePanel(
                    accentColor = if (count == 1) c.emerald else c.amber,
                    alpha = 0.88f,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 34.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(evt.event.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = c.textDim)
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.displayLarge.copy(fontFamily = BarlowCondensedFamily),
                            color = if (count == 1) c.emerald else c.amber,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("HOLD THROTTLE OR PREPARE LAUNCH", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                    }
                }
            }
        }

        // CRASH RECOVERY NOTICE
        if (uiState.isCrashed) {
            CarbonSurfacePanel(
                accentColor = c.racingRed,
                alpha = 0.90f,
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("crash_recovery_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "Crash warning",
                        tint = c.racingRed,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "VEHICLE CRASHED",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.racingRed,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Recovering to road in %.1fs".format(uiState.crashTimerSec.coerceAtLeast(0f)),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textPrimary
                        )
                    }
                }
            }
        }

        // BOTTOM LANDSCAPE TELEMETRY + MINIMAP + ERGONOMIC CONTROLS
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 8.dp)
        ) {
            if (showMinimap || showAssists || showTelemetry) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (showMinimap) {
                        val miniSize = if (isCompact) (88 * hudScale).coerceIn(72f, 108f).dp else (134 * hudScale).dp
                        CarbonSurfacePanel(
                            accentColor = c.panelBorder,
                            alpha = 0.88f,
                            modifier = Modifier.size(miniSize)
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                MinimapCanvas(uiState, viewModel, c.amber, c.emerald, c.amber, c.racingRed, c.mapRoad, Modifier.fillMaxSize())
                                uiState.activeRoute?.let { route ->
                                    Text(
                                        text = "GPS %.0fm".format(route.totalDistanceMeters),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                        color = c.amber,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .background(c.surface.copy(alpha = 0.86f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    if (showAssists || showTelemetry) {
                        CarbonSurfacePanel(
                            accentColor = c.panelBorder,
                            alpha = 0.72f,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(start = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(if (isCompact) 7.dp else 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                if (showAssists) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        AssistPill(settings.drivingMode.label, c.amber) { viewModel.cycleDrivingMode() }
                                        AssistPill(settings.transmissionMode.label, c.amber) { viewModel.toggleTransmissionMode() }
                                        AssistPill("ABS", if (settings.absEnabled) c.amber else c.textDim) { viewModel.toggleAbs() }
                                        AssistPill("TCS", if (settings.tcsEnabled) c.amber else c.textDim) { viewModel.toggleTcs() }
                                        AssistPill("ESC", if (settings.escEnabled) c.amber else c.textDim) { viewModel.toggleEsc() }
                                    }
                                }
                                if (showTelemetry) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TelemetryIconLabel(
                                            icon = Icons.Filled.LocalGasStation,
                                            text = "${p.fuelLiters.toInt()}L",
                                            color = if (fuelNorm < 0.2f) c.racingRed else c.textDim
                                        )
                                        TelemetryIconLabel(
                                            icon = Icons.Filled.Build,
                                            text = "${(p.damage.overallCondition() * 100).toInt()}%",
                                            color = if (p.damage.overallCondition() < 0.6f) c.racingRed else c.emerald
                                        )
                                        TelemetryIconLabel(
                                            icon = Icons.Filled.TireRepair,
                                            text = "${(p.tireWear * 100).toInt()}%",
                                            color = if (p.tireWear < 0.45f) c.amber else c.textDim
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Touch Driving Controls Row: Anchor Left Steering + Right Pedals; scroll middle actions if needed
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (settings.touchControlStyle == TouchControlStyle.STEERING_WHEEL) {
                    VirtualSteeringWheel(
                        sensitivity = settings.steeringSensitivity,
                        wheelSizeDp = if (isCompact) 92 else 106,
                        onSteer = { viewModel.updateControlInput(steer = it) }
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)) {
                        HoldTouchButton(
                            label = "LEFT",
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            tag = "steer_left_btn",
                            accentColor = c.textPrimary,
                            tintFill = false,
                            widthDp = if (isCompact) 60 else (70 * hudScale).toInt(),
                            heightDp = if (isCompact) 56 else (64 * hudScale).toInt(),
                            onHoldChange = { held -> viewModel.updateControlInput(steer = if (held) 1f else 0f) }
                        )
                        HoldTouchButton(
                            label = "RIGHT",
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            tag = "steer_right_btn",
                            accentColor = c.textPrimary,
                            tintFill = false,
                            widthDp = if (isCompact) 60 else (70 * hudScale).toInt(),
                            heightDp = if (isCompact) 56 else (64 * hudScale).toInt(),
                            onHoldChange = { held -> viewModel.updateControlInput(steer = if (held) -1f else 0f) }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (settings.transmissionMode == TransmissionMode.MANUAL) {
                            Button(
                                onClick = { viewModel.shiftDown() },
                                colors = ButtonDefaults.buttonColors(containerColor = c.panelBg),
                                border = BorderStroke(1.dp, c.amber),
                                shape = ForzaPanelShape,
                                modifier = Modifier.height(48.dp)
                            ) { Text("G-", color = c.amber, style = MaterialTheme.typography.labelLarge) }
                            Button(
                                onClick = { viewModel.shiftUp() },
                                colors = ButtonDefaults.buttonColors(containerColor = c.panelBg),
                                border = BorderStroke(1.dp, c.textPrimary),
                                shape = ForzaPanelShape,
                                modifier = Modifier.height(48.dp)
                            ) { Text("G+", color = c.textPrimary, style = MaterialTheme.typography.labelLarge) }
                        }
                        CarbonSurfacePanel(accentColor = c.panelBorder, alpha = 0.72f) {
                            Row {
                                IconButton(onClick = { viewModel.toggleLeftIndicator() }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Left indicator", tint = if (uiState.leftIndicatorOn) c.amber else c.textDim)
                                }
                                IconButton(onClick = { viewModel.toggleRightIndicator() }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Right indicator", tint = if (uiState.rightIndicatorOn) c.amber else c.textDim)
                                }
                                IconButton(onClick = { viewModel.setHorn(!uiState.hornActive) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Horn", tint = if (uiState.hornActive) c.amber else c.textDim)
                                }
                                IconButton(onClick = { viewModel.toggleEnterExitVehicle() }, modifier = Modifier.size(48.dp).testTag("enter_exit_btn")) {
                                    Icon(Icons.Filled.DirectionsCar, contentDescription = "Enter or exit vehicle", tint = if (uiState.onFootMode) c.amber else c.textPrimary)
                                }
                                IconButton(onClick = { viewModel.resetVehicleToNearestRoad() }, modifier = Modifier.size(48.dp).testTag("reset_car_btn")) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Reset vehicle", tint = c.textDim)
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp), verticalAlignment = Alignment.Bottom) {
                    HoldTouchButton(
                        label = "HB",
                        icon = null,
                        tag = "handbrake_btn",
                        accentColor = c.amber,
                        tintFill = false,
                        widthDp = if (isCompact) 52 else (58 * hudScale).toInt(),
                        heightDp = if (isCompact) 52 else (60 * hudScale).toInt(),
                        onHoldChange = { held -> viewModel.updateControlInput(handbrake = held) }
                    )
                    HoldTouchButton(
                        label = "BRAKE",
                        icon = null,
                        tag = "brake_btn",
                        accentColor = c.racingRed,
                        tintFill = true,
                        widthDp = if (isCompact) 60 else (68 * hudScale).toInt(),
                        heightDp = if (isCompact) 64 else (74 * hudScale).toInt(),
                        onHoldChange = { held -> viewModel.updateControlInput(brake = if (held) 1f else 0f) }
                    )
                    HoldTouchButton(
                        label = "GAS",
                        icon = null,
                        tag = "throttle_btn",
                        accentColor = c.amber,
                        tintFill = true,
                        widthDp = if (isCompact) 66 else (76 * hudScale).toInt(),
                        heightDp = if (isCompact) 76 else (90 * hudScale).toInt(),
                        onHoldChange = { held -> viewModel.updateControlInput(throttle = if (held) 1f else 0f) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryIconLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = color)
    }
}

@Composable
private fun SegmentedRpmBar(
    rpmNorm: Float,
    baseColor: Color,
    amber: Color,
    red: Color,
    track: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val segments = 16
        val gap = 3.dp.toPx()
        val segW = (size.width - gap * (segments - 1)) / segments
        val litCount = (rpmNorm * segments).toInt().coerceIn(0, segments)
        for (i in 0 until segments) {
            val active = i < litCount
            val segColor = when {
                i >= 13 -> red
                i >= 10 -> amber
                else -> baseColor
            }
            drawRect(
                color = if (active) segColor else track.copy(alpha = 0.45f),
                topLeft = Offset(i * (segW + gap), 0f),
                size = androidx.compose.ui.geometry.Size(segW, size.height)
            )
        }
    }
}

@Composable
private fun AssistPill(label: String, color: Color, onClick: () -> Unit) {
    val c = rdColors
    val isActive = color == c.amber || color == c.emerald
    Surface(
        onClick = onClick,
        color = c.cardSubsurface,
        shape = ForzaPanelShape,
        border = BorderStroke(1.dp, if (isActive) color.copy(alpha = 0.65f) else c.panelBorder)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
private fun HoldTouchButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    tag: String,
    accentColor: Color,
    tintFill: Boolean = false,
    widthDp: Int = 68,
    heightDp: Int = 64,
    onHoldChange: (Boolean) -> Unit
) {
    val c = rdColors
    var isHeld by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (isHeld) 0.97f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "hold_btn_scale"
    )
    val bgAlpha by animateFloatAsState(
        targetValue = when {
            isHeld && tintFill -> 0.56f
            isHeld -> 0.28f
            tintFill -> 0.24f
            else -> 0.72f
        },
        animationSpec = tween(durationMillis = 150),
        label = "hold_btn_bg"
    )

    val containerColor = if (tintFill) {
        accentColor.copy(alpha = bgAlpha)
    } else {
        if (isHeld) accentColor.copy(alpha = bgAlpha) else c.panelBg
    }
    val borderColor = when {
        isHeld -> accentColor
        tintFill -> accentColor.copy(alpha = 0.85f)
        else -> c.panelBorder
    }

    Surface(
        color = containerColor,
        shape = ForzaPanelShape,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .testTag(tag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isHeld = true
                        onHoldChange(true)
                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val currentPointer = event.changes.firstOrNull { it.id == pointerId }
                            if (currentPointer == null || !currentPointer.pressed) {
                                isHeld = false
                                onHoldChange(false)
                                break
                            }
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bgMain.copy(alpha = if (tintFill) 0.42f else 0f)),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = if (isHeld) accentColor else Color.White,
                    modifier = Modifier.size(32.dp)
                )
            } else {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (tintFill || isHeld) Color.White else c.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun VirtualSteeringWheel(
    sensitivity: Float,
    wheelSizeDp: Int = 106,
    onSteer: (Float) -> Unit
) {
    val c = rdColors
    var angleRad by remember { mutableFloatStateOf(0f) }
    Surface(
        color = c.panelBg,
        shape = CircleShape,
        border = BorderStroke(1.5.dp, c.panelBorder),
        modifier = Modifier
            .size(wheelSizeDp.dp)
            .testTag("virtual_steering_wheel")
            .pointerInput(sensitivity) {
                detectDragGestures(
                    onDragEnd = { angleRad = 0f; onSteer(0f) },
                    onDragCancel = { angleRad = 0f; onSteer(0f) }
                ) { change, _ ->
                    change.consume()
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val a = atan2(change.position.x - cx, cy - change.position.y)
                    angleRad = a.coerceIn(-1.2f, 1.2f)
                    onSteer((-angleRad / 1.2f * sensitivity).coerceIn(-1f, 1f))
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.36f
            drawCircle(c.textPrimary, radius = r, center = center, style = Stroke(width = 6f))
            val spokeX = center.x + sin(angleRad) * r
            val spokeY = center.y - cos(angleRad) * r
            drawLine(c.amber, center, Offset(spokeX, spokeY), strokeWidth = 5f, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun MinimapCanvas(
    uiState: GameUiState,
    viewModel: GameViewModel,
    cyan: Color,
    emerald: Color,
    amber: Color,
    red: Color,
    roadColor: Color,
    modifier: Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        BengaluruMapRepository.ensureLoaded(context)
    }
    val mapState by BengaluruMapRepository.mapState.collectAsState()
    val baseLayer by BengaluruMapRepository.baseLayer.collectAsState()
    val c = rdColors

    val px = uiState.physics.x
    val pz = uiState.physics.z
    val yaw = uiState.physics.yawRad

    // Speed-based smooth auto-zoom (0.38 px/m stopped -> 0.16 px/m at high highway speed)
    val speedFrac = (uiState.physics.speedKmh / 210f).coerceIn(0f, 1f)
    val targetScale = 0.38f - speedFrac * 0.22f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 250),
        label = "minimap_auto_zoom"
    )

    // Real Bengaluru OSM A* route synced with active destination + automatic off-route recalculation
    val rawRoute = uiState.activeRoute
    var osmRoute by remember(rawRoute?.destinationName, rawRoute?.waypoints?.lastOrNull()) {
        mutableStateOf<GpsRoute?>(null)
    }
    val readyData = (mapState as? BengaluruMapLoadState.Ready)?.data
    val dest = rawRoute?.waypoints?.lastOrNull()
    LaunchedEffect(readyData, dest, px.toInt() / 18, pz.toInt() / 18) {
        if (readyData != null && rawRoute != null && dest != null) {
            val cur = osmRoute
            val offRoute = cur == null || BengaluruGeoProjection.distanceToRouteMeters(cur, px, pz) > 40f
            if (offRoute) {
                osmRoute = BengaluruGeoProjection.calculateOsmRoute(
                    data = readyData,
                    fromX = px,
                    fromZ = pz,
                    toX = dest.first,
                    toZ = dest.second,
                    destName = rawRoute.destinationName
                )
            }
        } else {
            osmRoute = null
        }
    }

    val activeMissionTarget = remember(uiState.saveData.activeMissionId) {
        MissionManager.getActiveMission(uiState.saveData)?.def?.targetRegion?.let { it.centerX to it.centerZ }
    }
    val eventCheckpoint = uiState.activeEvent?.let { evt ->
        evt.event.checkpoints.getOrNull(evt.checkpointIndex)
    }
    val safeRespawnPoint = remember(px.toInt() / 20, pz.toInt() / 20, uiState.isCrashed, uiState.physics.isOnRoad) {
        if (uiState.isCrashed || !uiState.physics.isOnRoad) {
            val n = viewModel.world.nearestNode(px, pz)
            n.x to n.z
        } else null
    }

    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val cosY = cos(yaw)
            val sinY = sin(yaw)

            fun toMini(wx: Float, wz: Float): Offset {
                val dx = (wx - px) * scale
                val dz = (wz - pz) * scale
                val localRight = dx * cosY - dz * sinY
                val localForward = dx * sinY + dz * cosY
                return Offset(cx + localRight, cy - localForward)
            }

            val layer = baseLayer
            if (layer != null && readyData != null) {
                drawCachedBaseLayer(
                    layer = layer,
                    centerWorldX = px,
                    centerWorldZ = pz,
                    pixelsPerMeter = scale,
                    rotationDegClockwise = -BengaluruMapRenderer.radToDeg(yaw)
                )
                if (scale >= 0.28f) {
                    val viewRadiusM = hypot(w, h) * 0.55f / scale
                    drawVectorRoadsInBounds(
                        data = readyData,
                        viewMinX = px - viewRadiusM,
                        viewMinZ = pz - viewRadiusM,
                        viewMaxX = px + viewRadiusM,
                        viewMaxZ = pz + viewRadiusM,
                        pixelsPerMeter = scale,
                        toScreen = ::toMini
                    )
                }
            } else {
                drawRect(Color(0xFF14161A))
                for (seg in viewModel.world.segments) {
                    val a = viewModel.world.nodes[seg.fromId] ?: continue
                    val b = viewModel.world.nodes[seg.toId] ?: continue
                    drawLine(
                        color = roadColor.copy(alpha = 0.28f),
                        start = toMini(a.x, a.z),
                        end = toMini(b.x, b.z),
                        strokeWidth = 2.5f
                    )
                }
            }

            // Active GPS route (A* Bengaluru roads when ready, fallback straight route while loading)
            val routeToDraw = osmRoute ?: rawRoute
            routeToDraw?.let { route ->
                drawActiveGpsRoute(route.waypoints, ::toMini)
            }

            // Safe respawn marker if off-road or crashed
            safeRespawnPoint?.let { (rx, rz) ->
                val rp = toMini(rx, rz)
                drawCircle(Color.White, radius = 5.5f, center = rp)
                drawCircle(emerald, radius = 3.8f, center = rp)
            }

            // Game landmarks
            for (lm in viewModel.world.landmarks) {
                val pt = toMini(lm.x, lm.z)
                if (pt.x in 4f..(w - 4f) && pt.y in 4f..(h - 4f)) {
                    val col = when (lm.type) {
                        LandmarkType.FUEL_STATION -> amber
                        LandmarkType.GARAGE, LandmarkType.REPAIR_SERVICE -> Color(0xFF2563EB)
                        LandmarkType.RACE_HUB -> red
                        else -> emerald
                    }
                    drawCircle(Color.White, radius = 4.6f, center = pt)
                    drawCircle(col, radius = 3.2f, center = pt)
                }
            }

            // Destination / active checkpoint / mission target + clamped off-screen arrow
            val targetPt = dest ?: eventCheckpoint ?: activeMissionTarget
            targetPt?.let { (tx, tz) ->
                drawTargetOrEdgeArrow(toMini(tx, tz), marginPx = 10f)
            }

            // Player Forza amber chevron centered heading-up
            drawCarChevron(center = Offset(cx, cy), headingClockwiseRad = 0f, sizeScale = 0.78f)

            // Scale bar and rotated North indicator
            drawScaleBarAndNorth(
                pixelsPerMeter = scale,
                northAngleRad = -yaw,
                bottomLeftPaddingPx = 8f,
                topRightPaddingPx = 14f,
                compact = true
            )
        }

        if (mapState is BengaluruMapLoadState.Loading || baseLayer == null) {
            Text(
                text = "Loading map",
                style = MaterialTheme.typography.labelSmall,
                color = c.textDim,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(c.bgMain.copy(alpha = 0.80f), ForzaPanelShape)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
    }
}

