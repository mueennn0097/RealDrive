package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.save.GarageCameraPreset
import com.example.save.ShowroomEnvironment
import com.example.systems.AppScreen
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.systems.GarageTab
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.GlossyTileIconBadge
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import com.example.vehicles.VehicleCatalog
import com.example.vehicles.VehicleCategory
import com.example.vehicles.VehicleCustomization
import com.example.vehicles.VehicleUpgrades

@Composable
fun GarageScreen(uiState: GameUiState, viewModel: GameViewModel) {
    BackHandler { viewModel.navigateTo(AppScreen.MAIN_MENU) }

    val c = rdColors
    val save = uiState.saveData
    val speedUnit = save.settings.speedUnit

    val previewSpec = remember(uiState.garagePreviewVehicleId) {
        VehicleCatalog.byId(uiState.garagePreviewVehicleId)
    }
    val ownedPreviewRecord = save.ownedVehicles.firstOrNull { it.vehicleId == previewSpec.id }
    val selectedRecord = save.ownedVehicles.firstOrNull { it.vehicleId == save.selectedVehicleId }
        ?: save.ownedVehicles.first()
    val selectedSpec = VehicleCatalog.byId(selectedRecord.vehicleId)

    val previewStockStats = remember(previewSpec.id) {
        VehicleCatalog.computeEffectiveStats(previewSpec, VehicleUpgrades(), VehicleCustomization())
    }
    val previewStats = remember(previewSpec.id, ownedPreviewRecord) {
        VehicleCatalog.computeEffectiveStats(
            previewSpec,
            ownedPreviewRecord?.upgrades ?: VehicleUpgrades(),
            ownedPreviewRecord?.customization ?: VehicleCustomization(paintColorHex = previewSpec.defaultColorHex)
        )
    }
    val selectedStockStats = remember(selectedSpec.id) {
        VehicleCatalog.computeEffectiveStats(selectedSpec, VehicleUpgrades(), VehicleCustomization())
    }
    val selectedCurrentStats = remember(selectedSpec.id, selectedRecord) {
        VehicleCatalog.computeEffectiveStats(selectedSpec, selectedRecord.upgrades, selectedRecord.customization)
    }

    val carouselVehicles = remember(uiState.garageCategoryFilter, uiState.garageTab, save.ownedVehicles) {
        val ownedIds = save.ownedVehicles.map { it.vehicleId }.toSet()
        val base = if (uiState.garageTab == GarageTab.DEALERSHIP) {
            VehicleCatalog.allVehicles.sortedBy { ownedIds.contains(it.id) }
        } else {
            VehicleCatalog.allVehicles.sortedByDescending { ownedIds.contains(it.id) }
        }
        base.filter { uiState.garageCategoryFilter == null || it.category == uiState.garageCategoryFilter }
            .ifEmpty { VehicleCatalog.allVehicles }
    }

    var pendingSellVehicleId by remember { mutableStateOf<String?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        val isCompact = maxHeight < 460.dp || maxWidth < 860.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
        ) {
            // TOP SHOWROOM HEADER BAR
            CarbonSurfacePanel(
                alpha = 0.78f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = if (isCompact) 3.dp else 5.dp),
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
                            IconButton(
                                onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                                modifier = Modifier.size(48.dp).testTag("garage_back_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        }
                        Surface(
                            color = c.amber.copy(alpha = 0.14f),
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder)
                        ) {
                            Icon(
                                Icons.Filled.Garage,
                                contentDescription = "3D Showroom",
                                tint = c.amber,
                                modifier = Modifier.padding(6.dp).size(if (isCompact) 18.dp else 20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                "3D AUTOMOTIVE SHOWROOM",
                                style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                color = c.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${previewSpec.name} • PI ${previewStats.performanceIndex} • ${save.settings.showroomEnvironment.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = c.cardSubsurface,
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Drive Coins", tint = c.amber, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${save.coins} DC",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = BarlowCondensedFamily),
                                    color = c.amber,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.startFreeRoam() },
                            colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
                            shape = ForzaPanelShape,
                            contentPadding = PaddingValues(horizontal = if (isCompact) 12.dp else 16.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("garage_drive_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("DRIVE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // MIDDLE 3-ZONE LANDSCAPE STAGE: LEFT (Categories & Tabs) | CENTER (Unobstructed 3D Car) | RIGHT (Specs & Actions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
            ) {
                // LEFT RAIL: Showroom Modes & Vehicle Categories
                CarbonSurfacePanel(
                    alpha = 0.78f,
                    modifier = Modifier
                        .width(if (isCompact) 156.dp else 204.dp)
                        .fillMaxHeight()
                ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    item {
                        Text("SHOWROOM SECTIONS", style = MaterialTheme.typography.labelSmall, color = c.textDim, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                    items(GarageTab.entries) { tab ->
                        val active = uiState.garageTab == tab
                        Surface(
                            color = if (active) c.amber.copy(alpha = 0.16f) else c.cardSubsurface,
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, if (active) c.amber else c.panelBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("garage_tab_${tab.name}")
                                .clickable { viewModel.setGarageTab(tab) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = garageTabIcon(tab),
                                    contentDescription = tab.label,
                                    tint = if (active) c.amber else c.textDim,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) c.textPrimary else c.textDim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("VEHICLE CATEGORIES", style = MaterialTheme.typography.labelSmall, color = c.textDim, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                    item {
                        CategoryFilterTile(
                            label = "All Vehicles (${VehicleCatalog.allVehicles.size})",
                            icon = Icons.Filled.GridView,
                            selected = uiState.garageCategoryFilter == null,
                            onClick = { viewModel.setGarageCategoryFilter(null) }
                        )
                    }
                    items(VehicleCategory.entries) { cat ->
                        CategoryFilterTile(
                            label = cat.displayName,
                            icon = vehicleCategoryIcon(cat),
                            selected = uiState.garageCategoryFilter == cat,
                            onClick = { viewModel.setGarageCategoryFilter(cat) }
                        )
                    }
                }
            }

            // CENTER STAGE: Unobstructed Interactive 3D Vehicle Turntable & Camera/Environment Controls
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Top floating Showroom Environment switcher
                LazyRow(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(ShowroomEnvironment.entries) { env ->
                        val active = save.settings.showroomEnvironment == env
                        Surface(
                            color = if (active) c.amber.copy(alpha = 0.18f) else c.panelBg,
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, if (active) c.amber else c.panelBorder),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("showroom_env_${env.name}")
                                .clickable { viewModel.setShowroomEnvironment(env) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = showroomEnvIcon(env),
                                    contentDescription = env.label,
                                    tint = if (active) c.amber else c.textDim,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = shortShowroomName(env),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) c.amber else c.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (uiState.garageAssetLoading) {
                    Surface(
                        color = c.bgMain.copy(alpha = 0.90f),
                        shape = ForzaPanelShape,
                        border = BorderStroke(1.dp, c.panelBorder),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = c.amber)
                            Text("Loading ${previewSpec.name} 3D model...", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                        }
                    }
                } else if (uiState.garageAssetError != null) {
                    CarbonSurfacePanel(
                        accentColor = c.racingRed,
                        modifier = Modifier.align(Alignment.Center).widthIn(max = 320.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = "Asset error", tint = c.racingRed, modifier = Modifier.size(28.dp))
                            Text("3D Model Unavailable", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(
                                uiState.garageAssetError.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Button(
                                onClick = { viewModel.retryGarageAssetLoad() },
                                colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                                shape = ForzaPanelShape,
                                modifier = Modifier.height(48.dp).testTag("garage_retry_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Retry Load")
                            }
                        }
                    }
                }

                // Bottom floating Camera Angle Presets + Turntable Spin + Zoom Controls
                Surface(
                    color = c.panelBg,
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.panelBorder),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GarageCameraPreset.entries.forEach { preset ->
                            val active = uiState.garageCameraPreset == preset
                            Surface(
                                onClick = { viewModel.setGarageCameraPreset(preset) },
                                color = if (active) c.amber.copy(alpha = 0.20f) else c.cardSubsurface,
                                shape = ForzaPanelShape,
                                border = BorderStroke(1.dp, if (active) c.amber else c.panelBorder),
                                modifier = Modifier.testTag("garage_cam_${preset.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = if (active) c.amber else c.textDim, modifier = Modifier.size(13.dp))
                                    Text(preset.label, style = MaterialTheme.typography.labelSmall, color = if (active) c.amber else c.textPrimary, maxLines = 1)
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.toggleGarageTurntableSpin() },
                            modifier = Modifier.size(48.dp).testTag("garage_spin_btn")
                        ) {
                            Icon(
                                imageVector = if (uiState.garageTurntableSpinning) Icons.Filled.Pause else Icons.Filled.Autorenew,
                                contentDescription = "Toggle turntable spin",
                                tint = if (uiState.garageTurntableSpinning) c.amber else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.zoomGarageCamera(0.14f) },
                            modifier = Modifier.size(48.dp).testTag("garage_zoom_out_btn")
                        ) {
                            Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { viewModel.zoomGarageCamera(-0.14f) },
                            modifier = Modifier.size(48.dp).testTag("garage_zoom_in_btn")
                        ) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // RIGHT RAIL: Vehicle Details, Purchase, Customization & Upgrades
            CarbonSurfacePanel(
                alpha = 0.78f,
                modifier = Modifier
                    .width(if (isCompact) 232.dp else 276.dp)
                    .fillMaxHeight()
            ) {
                when (uiState.garageTab) {
                    GarageTab.MY_GARAGE, GarageTab.DEALERSHIP -> GarageRightSpecPanel(
                        uiState = uiState,
                        viewModel = viewModel,
                        previewSpec = previewSpec,
                        ownedPreviewRecord = ownedPreviewRecord,
                        stockStats = previewStockStats,
                        previewStats = previewStats,
                        speedUnit = speedUnit,
                        onRequestSell = { pendingSellVehicleId = it }
                    )
                    GarageTab.SELL_CARS -> SellCarsTab(uiState) { pendingSellVehicleId = it }
                    GarageTab.PERFORMANCE -> PerformanceAnalysisTab(previewSpec, previewStockStats, previewStats, speedUnit)
                    GarageTab.CUSTOMIZE -> GarageCustomizeTab(selectedRecord.customization, save.coins, viewModel)
                    GarageTab.UPGRADES -> UpgradesTab(selectedRecord, selectedStockStats, selectedCurrentStats, speedUnit, viewModel)
                    GarageTab.VEHICLE_DETAILS -> VehicleDetailsTab(previewSpec, ownedPreviewRecord, previewStats, speedUnit)
                }
            }
        }

        // BOTTOM VEHICLE CAROUSEL WITH PREV / NEXT CONTROLS
        CarbonSurfacePanel(
            alpha = 0.78f,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 66.dp else 82.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = c.cardSubsurface,
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.panelBorder)
                ) {
                    IconButton(
                        onClick = { viewModel.stepGarageVehicle(-1, carouselVehicles) },
                        modifier = Modifier.size(48.dp).testTag("garage_prev_btn")
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous vehicle", tint = Color.White)
                    }
                }

                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(carouselVehicles, key = { it.id }) { spec ->
                        val isPreview = spec.id == uiState.garagePreviewVehicleId
                        val isOwned = save.ownedVehicles.any { it.vehicleId == spec.id }
                        val isActive = save.selectedVehicleId == spec.id
                        val isUnlocked = save.playerLevel >= spec.unlockLevel
                        val cardAccent = when {
                            isPreview || isActive -> c.amber
                            else -> c.textDim
                        }

                        Surface(
                            color = if (isPreview) c.surfaceElevated else c.cardSubsurface,
                            shape = ForzaPanelShape,
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    isPreview -> c.amber
                                    isActive -> c.emerald
                                    else -> c.panelBorder
                                }
                            ),
                            modifier = Modifier
                                .width(if (isCompact) 154.dp else 176.dp)
                                .fillMaxHeight()
                                .alpha(if (isOwned || isUnlocked) 1f else 0.60f)
                                .testTag("garage_card_${spec.id}")
                                .clickable { viewModel.previewGarageVehicle(spec.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlossyTileIconBadge(
                                    topColor = cardAccent,
                                    borderColor = cardAccent.copy(alpha = 0.35f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = vehicleCategoryIcon(spec.category),
                                        contentDescription = spec.category.displayName,
                                        tint = cardAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = spec.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isOwned) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = if (isActive) c.emerald else c.amber, modifier = Modifier.size(12.dp))
                                        } else if (!isUnlocked) {
                                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = c.textDim, modifier = Modifier.size(12.dp))
                                        }
                                        Text(
                                            text = when {
                                                isActive -> "ACTIVE"
                                                isOwned -> "OWNED"
                                                else -> "${spec.price} DC"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                            color = when {
                                                isActive -> c.emerald
                                                isOwned -> c.textPrimary
                                                else -> c.amber
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = c.cardSubsurface,
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.panelBorder)
                ) {
                    IconButton(
                        onClick = { viewModel.stepGarageVehicle(1, carouselVehicles) },
                        modifier = Modifier.size(48.dp).testTag("garage_next_btn")
                    ) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next vehicle", tint = Color.White)
                    }
                }
            }
        }
        }
    }

    pendingSellVehicleId?.let { sellId ->
        val sellSpec = VehicleCatalog.byId(sellId)
        val refund = (sellSpec.price * 0.65f).toInt()
        AlertDialog(
            onDismissRequest = { pendingSellVehicleId = null },
            containerColor = c.bgMain,
            shape = ForzaPanelShape,
            title = { Text("Sell ${sellSpec.name}?", color = c.textPrimary) },
            text = {
                Text(
                    "You will receive +$refund Drive Coins (65% resale value). Installed upgrades are included.",
                    color = c.textDim
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sellVehicle(sellId)
                        pendingSellVehicleId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.racingRed, contentColor = Color.White),
                    shape = ForzaPanelShape
                ) { Text("Sell (+$refund DC)") }
            },
            dismissButton = {
                TextButton(onClick = { pendingSellVehicleId = null }) { Text("Cancel", color = c.textDim) }
            }
        )
    }
}

@Composable
private fun CategoryFilterTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = rdColors
    Surface(
        onClick = onClick,
        color = if (selected) c.amber.copy(alpha = 0.16f) else c.cardSubsurface,
        shape = ForzaPanelShape,
        border = BorderStroke(1.dp, if (selected) c.amber else c.panelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) c.amber else c.textDim, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) c.textPrimary else c.textDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun garageTabIcon(tab: GarageTab): ImageVector = when (tab) {
    GarageTab.MY_GARAGE -> Icons.Filled.Garage
    GarageTab.DEALERSHIP -> Icons.Filled.Storefront
    GarageTab.SELL_CARS -> Icons.Filled.Sell
    GarageTab.PERFORMANCE -> Icons.Filled.Speed
    GarageTab.CUSTOMIZE -> Icons.Filled.Palette
    GarageTab.UPGRADES -> Icons.Filled.Tune
    GarageTab.VEHICLE_DETAILS -> Icons.Filled.Info
}

private fun vehicleCategoryIcon(category: VehicleCategory): ImageVector = when (category) {
    VehicleCategory.DAILY_DRIVER -> Icons.Filled.DirectionsCar
    VehicleCategory.SPORTS -> Icons.Filled.SportsScore
    VehicleCategory.HYPERCAR -> Icons.Filled.Bolt
    VehicleCategory.MUSCLE -> Icons.Filled.Speed
    VehicleCategory.LUXURY -> Icons.Filled.WorkspacePremium
    VehicleCategory.OFF_ROAD -> Icons.Filled.Terrain
}

private fun showroomEnvIcon(env: ShowroomEnvironment): ImageVector = when (env) {
    ShowroomEnvironment.LUXURY_INDOOR -> Icons.Filled.Weekend
    ShowroomEnvironment.GLASS_PAVILION -> Icons.Filled.Window
    ShowroomEnvironment.MOTORSPORT_WORKSHOP -> Icons.Filled.Build
    ShowroomEnvironment.UNDERGROUND_GARAGE -> Icons.Filled.Apartment
    ShowroomEnvironment.OUTDOOR_DISPLAY -> Icons.Filled.WbSunny
}

private fun shortShowroomName(env: ShowroomEnvironment): String = when (env) {
    ShowroomEnvironment.LUXURY_INDOOR -> "Luxury Indoor"
    ShowroomEnvironment.GLASS_PAVILION -> "Glass Pavilion"
    ShowroomEnvironment.MOTORSPORT_WORKSHOP -> "Workshop"
    ShowroomEnvironment.UNDERGROUND_GARAGE -> "Underground"
    ShowroomEnvironment.OUTDOOR_DISPLAY -> "Outdoor"
}
