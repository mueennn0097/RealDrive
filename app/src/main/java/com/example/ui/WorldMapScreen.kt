package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.MathUtils
import com.example.map.BengaluruGeoProjection
import com.example.map.BengaluruMapLoadState
import com.example.map.BengaluruMapRenderer
import com.example.map.BengaluruMapRenderer.drawActiveGpsRoute
import com.example.map.BengaluruMapRenderer.drawCachedBaseLayer
import com.example.map.BengaluruMapRenderer.drawCarChevron
import com.example.map.BengaluruMapRenderer.drawScaleBarAndNorth
import com.example.map.BengaluruMapRenderer.drawTargetOrEdgeArrow
import com.example.map.BengaluruMapRenderer.drawVectorRoadsInBounds
import com.example.map.BengaluruMapRenderer.drawZoomedStreetLabels
import com.example.map.BengaluruMapRepository
import com.example.racing.MissionManager
import com.example.systems.AppScreen
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.themedFilterChipBorder
import com.example.ui.components.themedFilterChipColors
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import com.example.world.GpsRoute
import com.example.world.LandmarkType
import com.example.world.RegionId
import com.example.world.WorldLandmark

@Composable
fun WorldMapScreen(uiState: GameUiState, viewModel: GameViewModel) {
    BackHandler { viewModel.navigateTo(AppScreen.DRIVING) }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        BengaluruMapRepository.ensureLoaded(context)
    }
    val mapState by BengaluruMapRepository.mapState.collectAsState()
    val baseLayer by BengaluruMapRepository.baseLayer.collectAsState()
    val readyData = (mapState as? BengaluruMapLoadState.Ready)?.data

    val c = rdColors
    var zoom by remember { mutableFloatStateOf(0.32f) }
    var panX by remember { mutableFloatStateOf(-uiState.physics.x) }
    var panZ by remember { mutableFloatStateOf(-uiState.physics.z) }
    var selectedFilter by remember { mutableStateOf<LandmarkType?>(null) }
    var selectedLandmark by remember { mutableStateOf<WorldLandmark?>(viewModel.world.landmarks.firstOrNull()) }

    val px = uiState.physics.x
    val pz = uiState.physics.z
    val streetName = remember(readyData, px.toInt() / 12, pz.toInt() / 12) {
        if (readyData != null) {
            BengaluruGeoProjection.findNearestStreetName(readyData, px, pz)
        } else {
            uiState.currentRegion.displayName
        }
    }

    val rawRoute = uiState.activeRoute
    var osmRoute by remember(rawRoute?.destinationName, rawRoute?.waypoints?.lastOrNull(), readyData) {
        mutableStateOf<GpsRoute?>(null)
    }
    val routeDest = rawRoute?.waypoints?.lastOrNull()
    LaunchedEffect(readyData, routeDest, px.toInt() / 18, pz.toInt() / 18) {
        if (readyData != null && rawRoute != null && routeDest != null) {
            val cur = osmRoute
            if (cur == null || BengaluruGeoProjection.distanceToRouteMeters(cur, px, pz) > 40f) {
                osmRoute = BengaluruGeoProjection.calculateOsmRoute(
                    data = readyData,
                    fromX = px,
                    fromZ = pz,
                    toX = routeDest.first,
                    toZ = routeDest.second,
                    destName = rawRoute.destinationName
                )
            }
        } else {
            osmRoute = null
        }
    }
    val displayRoute = osmRoute ?: rawRoute

    val activeMissionTarget = remember(uiState.saveData.activeMissionId) {
        MissionManager.getActiveMission(uiState.saveData)?.def?.targetRegion?.let { it.centerX to it.centerZ }
    }
    val safeRespawnPoint = remember(px.toInt() / 20, pz.toInt() / 20, uiState.isCrashed, uiState.physics.isOnRoad) {
        if (uiState.isCrashed || !uiState.physics.isOnRoad) {
            val n = viewModel.world.nearestNode(px, pz)
            n.x to n.z
        } else null
    }

    val lmLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E2229.toInt()
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
    }
    val lmHaloPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEBFFFFFF.toInt()
            textSize = 23f
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFECE9E1))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isCompact = maxHeight < 460.dp || maxWidth < 860.dp
        // FULLSCREEN INTERACTIVE BENGALURU OSM GPS CANVAS
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        zoom = (zoom * zoomChange).coerceIn(0.10f, 1.80f)
                        panX += pan.x / zoom
                        panZ -= pan.y / zoom
                    }
                }
                .pointerInput(selectedFilter, readyData) {
                    detectTapGestures { offset ->
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val wx = (offset.x - cx) / zoom - panX
                        val wz = (cy - offset.y) / zoom - panZ
                        val visible = viewModel.world.landmarks.filter {
                            selectedFilter == null || it.type == selectedFilter
                        }
                        val tapRadius = (46f / zoom).coerceAtLeast(55f)
                        val nearestGameLm = visible.minByOrNull { MathUtils.distXZ(wx, wz, it.x, it.z) }
                        if (nearestGameLm != null && MathUtils.distXZ(wx, wz, nearestGameLm.x, nearestGameLm.z) < tapRadius) {
                            selectedLandmark = nearestGameLm
                            viewModel.playClickSfx()
                        } else {
                            val nearestOsm = readyData?.landmarks
                                ?.filter { it.category in setOf("park", "historic", "station", "suburb", "attraction", "stadium", "water", "road") }
                                ?.minByOrNull { MathUtils.distXZ(wx, wz, it.x, it.z) }
                            if (nearestOsm != null && MathUtils.distXZ(wx, wz, nearestOsm.x, nearestOsm.z) < tapRadius) {
                                viewModel.setGpsDestination(nearestOsm.x, nearestOsm.z, nearestOsm.name)
                            } else {
                                viewModel.setGpsDestination(wx, wz, "Bengaluru Waypoint")
                            }
                        }
                    }
                }
        ) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val centerWorldX = -panX
            val centerWorldZ = -panZ
            fun toScreen(wx: Float, wz: Float): Offset = Offset(
                cx + (wx + panX) * zoom,
                cy - (wz + panZ) * zoom
            )

            val halfW = size.width * 0.5f / zoom
            val halfH = size.height * 0.5f / zoom
            val viewMinX = centerWorldX - halfW
            val viewMaxX = centerWorldX + halfW
            val viewMinZ = centerWorldZ - halfH
            val viewMaxZ = centerWorldZ + halfH

            val layer = baseLayer
            if (layer != null && readyData != null) {
                drawCachedBaseLayer(
                    layer = layer,
                    centerWorldX = centerWorldX,
                    centerWorldZ = centerWorldZ,
                    pixelsPerMeter = zoom,
                    rotationDegClockwise = 0f
                )
                if (zoom >= 0.40f) {
                    drawVectorRoadsInBounds(
                        data = readyData,
                        viewMinX = viewMinX,
                        viewMinZ = viewMinZ,
                        viewMaxX = viewMaxX,
                        viewMaxZ = viewMaxZ,
                        pixelsPerMeter = zoom,
                        toScreen = ::toScreen
                    )
                }
                drawZoomedStreetLabels(
                    data = readyData,
                    viewMinX = viewMinX,
                    viewMinZ = viewMinZ,
                    viewMaxX = viewMaxX,
                    viewMaxZ = viewMaxZ,
                    pixelsPerMeter = zoom,
                    toScreen = ::toScreen
                )

                // Key Bengaluru landmarks
                val nc = drawContext.canvas.nativeCanvas
                var drawnLm = 0
                for (blm in readyData.landmarks) {
                    val important = blm.category in setOf("park", "historic", "station", "suburb", "attraction", "stadium", "water", "road")
                    if (!important && zoom < 0.70f) continue
                    val pt = toScreen(blm.x, blm.z)
                    if (pt.x !in 24f..(size.width - 60f) || pt.y !in 70f..(size.height - 90f)) continue
                    drawCircle(Color.White, radius = 5.5f, center = pt)
                    drawCircle(Color(0xFF475569), radius = 3.5f, center = pt)
                    if (zoom >= 0.16f || blm.category in setOf("park", "historic", "suburb", "station", "road")) {
                        nc.drawText(blm.name, pt.x + 8f, pt.y + 6f, lmHaloPaint)
                        nc.drawText(blm.name, pt.x + 8f, pt.y + 6f, lmLabelPaint)
                    }
                    drawnLm++
                    if (drawnLm >= 28) break
                }
            } else {
                // Clean map fallback while JSON loads
                drawRect(Color(0xFFECE9E1))
                for (seg in viewModel.world.segments) {
                    val a = viewModel.world.nodes[seg.fromId] ?: continue
                    val b = viewModel.world.nodes[seg.toId] ?: continue
                    drawLine(
                        color = Color.White,
                        start = toScreen(a.x, a.z),
                        end = toScreen(b.x, b.z),
                        strokeWidth = (seg.width * zoom * 0.42f).coerceIn(2.2f, 13f)
                    )
                }
            }

            // Active GPS Route (Bengaluru A* shortest path when loaded)
            displayRoute?.let { route ->
                drawActiveGpsRoute(route.waypoints, ::toScreen)
            }

            // Safe respawn marker when crashed or off-road
            safeRespawnPoint?.let { (rx, rz) ->
                val rp = toScreen(rx, rz)
                drawCircle(Color.White, radius = 9f, center = rp)
                drawCircle(BengaluruMapRenderer.SafeGreen, radius = 6f, center = rp)
            }

            // Interactive Game Landmarks
            val visibleLandmarks = viewModel.world.landmarks.filter {
                selectedFilter == null || it.type == selectedFilter
            }
            for (lm in visibleLandmarks) {
                val pt = toScreen(lm.x, lm.z)
                val color = landmarkColor(lm.type, c)
                val isSelected = selectedLandmark?.id == lm.id
                drawCircle(Color.White, radius = if (isSelected) 13f else 9.5f, center = pt)
                drawCircle(color, radius = if (isSelected) 10f else 7f, center = pt)
                if (isSelected) {
                    drawCircle(Color(0xFF14161A), radius = 15f, center = pt, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                }
            }

            // Active GPS or mission target marker + clamped edge arrow when off-screen
            val targetPt = routeDest ?: activeMissionTarget
            targetPt?.let { (tx, tz) ->
                drawTargetOrEdgeArrow(toScreen(tx, tz), marginPx = 22f)
            }

            // Player Live Forza Amber Heading Chevron
            drawCarChevron(
                center = toScreen(px, pz),
                headingClockwiseRad = uiState.physics.yawRad,
                sizeScale = 1.05f
            )

            // Scale bar & North indicator placed inside safe visual band
            drawScaleBarAndNorth(
                pixelsPerMeter = zoom,
                northAngleRad = 0f,
                bottomLeftPaddingPx = if (isCompact) 145f else 170f,
                topRightPaddingPx = 28f,
                compact = isCompact
            )
        }

        // Non-blocking loading indicator while OSM JSON/bitmap loads
        if (mapState is BengaluruMapLoadState.Loading || baseLayer == null) {
            Surface(
                color = c.panelBg,
                shape = ForzaPanelShape,
                border = BorderStroke(1.dp, c.panelBorder),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Loading map",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // TOP GPS HEADER & VECTOR FILTER CHIPS
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(if (isCompact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)
        ) {
            CarbonSurfacePanel(accentColor = c.panelBorder, modifier = Modifier.fillMaxWidth()) {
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
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder)
                        ) {
                            IconButton(
                                onClick = { viewModel.navigateTo(AppScreen.DRIVING) },
                                modifier = Modifier.size(48.dp).testTag("map_back_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to driving", tint = Color.White)
                            }
                        }
                        Icon(Icons.Filled.Map, contentDescription = null, tint = c.amber, modifier = Modifier.size(if (isCompact) 18.dp else 22.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                "BENGALURU GPS NAVIGATOR",
                                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "$streetName • ${uiState.saveData.discoveredRegions.size}/${RegionId.entries.size} Regions • Tap map for waypoint",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { panX = -uiState.physics.x; panZ = -uiState.physics.z },
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                            border = BorderStroke(1.dp, c.panelBorder),
                            shape = ForzaPanelShape,
                            contentPadding = PaddingValues(horizontal = if (isCompact) 10.dp else 14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("map_center_player_btn")
                        ) {
                            Icon(Icons.Filled.MyLocation, contentDescription = "Center on vehicle", tint = c.amber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Center", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                        Surface(
                            color = c.bgMain,
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder)
                        ) {
                            IconButton(
                                onClick = { zoom = (zoom * 1.25f).coerceAtMost(1.80f) },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = c.textPrimary) }
                        }
                        Surface(
                            color = c.bgMain,
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder)
                        ) {
                            IconButton(
                                onClick = { zoom = (zoom * 0.8f).coerceAtLeast(0.10f) },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = c.textPrimary) }
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(selectedFilter == null),
                        leadingIcon = { Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("All Icons") }
                    )
                }
                items(LandmarkType.entries) { type ->
                    val col = landmarkColor(type, c)
                    val isSel = selectedFilter == type
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedFilter = if (selectedFilter == type) null else type },
                        colors = themedFilterChipColors(col),
                        border = themedFilterChipBorder(isSel, col),
                        leadingIcon = {
                            Icon(landmarkIcon(type), contentDescription = type.label, tint = col, modifier = Modifier.size(15.dp))
                        },
                        label = { Text(type.label) }
                    )
                }
            }
        }

        // BOTTOM LANDSCAPE ROW: Map Legend + Active Route (Left) & Selected Landmark Actions (Right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(if (isCompact) 8.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier.weight(0.85f).widthIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                displayRoute?.let { route ->
                    CarbonSurfacePanel(accentColor = c.amber) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("ACTIVE GPS: ${route.destinationName}", style = MaterialTheme.typography.labelLarge, color = c.amber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "%.0fm • ETA %.1f min".format(route.totalDistanceMeters, route.estimatedMinutes),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = BarlowCondensedFamily),
                                    color = c.textPrimary,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { viewModel.clearGpsRoute() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear GPS", tint = c.textDim)
                            }
                        }
                    }
                }

                // Compact Map Vector Icon Legend + OSM Attribution
                CarbonSurfacePanel(accentColor = c.panelBorder, alpha = 0.72f) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LandmarkType.entries.take(4).forEach { type ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(landmarkIcon(type), contentDescription = type.label, tint = landmarkColor(type, c), modifier = Modifier.size(14.dp))
                                    Text(type.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = c.textDim, maxLines = 1)
                                }
                            }
                        }
                        Text(
                            text = "© OpenStreetMap contributors",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textDim,
                            maxLines = 1
                        )
                    }
                }
            }

            selectedLandmark?.let { lm ->
                val discovered = uiState.saveData.discoveredLandmarks.contains(lm.id) ||
                    uiState.saveData.discoveredRegions.contains(lm.region.name)
                val unlocked = uiState.saveData.playerLevel >= lm.region.unlockLevel
                val lmColor = landmarkColor(lm.type, c)
                CarbonSurfacePanel(
                    accentColor = lmColor,
                    modifier = Modifier.weight(1.15f).widthIn(max = 480.dp)
                ) {
                    if (isCompact) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(landmarkIcon(lm.type), contentDescription = lm.type.label, tint = lmColor, modifier = Modifier.size(22.dp))
                                Column(Modifier.weight(1f)) {
                                    MotorsportSectionHeader(lm.name, "${lm.type.label} • ${lm.region.displayName}", lmColor)
                                    if (!unlocked) {
                                        Text("Unlocks at Driver Level ${lm.region.unlockLevel}", style = MaterialTheme.typography.labelSmall, color = c.racingRed)
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.setGpsDestination(lm.x, lm.z, lm.name) },
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                                    border = BorderStroke(1.dp, c.panelBorder),
                                    shape = ForzaPanelShape,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("map_set_gps_btn")
                                ) {
                                    Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Waypoint", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                                val canTravel = unlocked && discovered
                                Button(
                                    onClick = { viewModel.fastTravelTo(lm) },
                                    enabled = canTravel,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.amber,
                                        contentColor = c.textOnBrightAccent,
                                        disabledContainerColor = c.bgMain,
                                        disabledContentColor = c.textDim
                                    ),
                                    border = BorderStroke(1.dp, if (canTravel) c.amber else c.panelBorder),
                                    shape = ForzaPanelShape,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .alpha(if (canTravel) 1f else 0.60f)
                                        .testTag("map_fast_travel_btn")
                                ) {
                                    Icon(Icons.Filled.FlightTakeoff, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Travel", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(landmarkIcon(lm.type), contentDescription = lm.type.label, tint = lmColor, modifier = Modifier.size(26.dp))
                                Column {
                                    MotorsportSectionHeader(lm.name, "${lm.type.label} • ${lm.region.displayName}", lmColor)
                                    if (!unlocked) {
                                        Text("Unlocks at Driver Level ${lm.region.unlockLevel}", style = MaterialTheme.typography.labelSmall, color = c.racingRed)
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.setGpsDestination(lm.x, lm.z, lm.name) },
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                                    border = BorderStroke(1.dp, c.panelBorder),
                                    shape = ForzaPanelShape,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("map_set_gps_btn")
                                ) {
                                    Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Waypoint", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                                val canTravel = unlocked && discovered
                                Button(
                                    onClick = { viewModel.fastTravelTo(lm) },
                                    enabled = canTravel,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.amber,
                                        contentColor = c.textOnBrightAccent,
                                        disabledContainerColor = c.bgMain,
                                        disabledContentColor = c.textDim
                                    ),
                                    border = BorderStroke(1.dp, if (canTravel) c.amber else c.panelBorder),
                                    shape = ForzaPanelShape,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .alpha(if (canTravel) 1f else 0.60f)
                                        .testTag("map_fast_travel_btn")
                                ) {
                                    Icon(Icons.Filled.FlightTakeoff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Travel", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun landmarkColor(type: LandmarkType, c: com.example.ui.theme.RealDrivePalette): Color = when (type) {
    LandmarkType.GARAGE -> c.cyan
    LandmarkType.FUEL_STATION -> c.amber
    LandmarkType.REPAIR_SERVICE -> c.emerald
    LandmarkType.RACE_HUB -> c.racingRed
    LandmarkType.VIEWPOINT -> c.violet
    LandmarkType.PARKING -> c.gold
}

private fun landmarkIcon(type: LandmarkType): ImageVector = when (type) {
    LandmarkType.GARAGE -> Icons.Filled.Garage
    LandmarkType.FUEL_STATION -> Icons.Filled.LocalGasStation
    LandmarkType.REPAIR_SERVICE -> Icons.Filled.Build
    LandmarkType.RACE_HUB -> Icons.Filled.EmojiEvents
    LandmarkType.VIEWPOINT -> Icons.Filled.Landscape
    LandmarkType.PARKING -> Icons.Filled.LocalParking
}
