package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.save.SpeedUnit
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.systems.GarageTab
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.MultiAxisPerformanceChart
import com.example.ui.components.formatSpeed
import com.example.ui.components.themedFilterChipBorder
import com.example.ui.components.themedFilterChipColors
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import com.example.vehicles.EffectiveVehicleStats
import com.example.vehicles.OwnedVehicleRecord
import com.example.vehicles.UpgradeSlot
import com.example.vehicles.VehicleCatalog
import com.example.vehicles.VehicleCustomization
import com.example.vehicles.VehicleSpec
import com.example.vehicles.VehicleUpgrades

@Composable
fun GarageRightSpecPanel(
    uiState: GameUiState,
    viewModel: GameViewModel,
    previewSpec: VehicleSpec,
    ownedPreviewRecord: OwnedVehicleRecord?,
    stockStats: EffectiveVehicleStats,
    previewStats: EffectiveVehicleStats,
    speedUnit: SpeedUnit,
    onRequestSell: (String) -> Unit
) {
    val c = rdColors
    val save = uiState.saveData
    val isOwned = ownedPreviewRecord != null
    val isSelected = save.selectedVehicleId == previewSpec.id
    val unlocked = save.playerLevel >= previewSpec.unlockLevel
    val canAfford = save.coins >= previewSpec.price

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MotorsportSectionHeader(
            title = previewSpec.name,
            subtitle = "${previewSpec.manufacturerStyle} • ${previewSpec.category.displayName}",
            accentColor = c.amber
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Surface(
                    color = c.cardSubsurface,
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, if (isSelected) c.amber else c.panelBorder)
                ) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${previewSpec.engineConfig} • ${previewSpec.drivetrain.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = c.amber.copy(alpha = 0.14f),
                                shape = ForzaPanelShape,
                                border = BorderStroke(1.dp, c.amber.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "PI ${previewStats.performanceIndex}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                    color = c.amber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactSpecPill("POWER", "${previewStats.horsepower.toInt()} HP", c.textPrimary, Modifier.weight(1f))
                            CompactSpecPill(
                                "TOP SPD",
                                "${formatSpeed(previewStats.topSpeedKmh, speedUnit)} ${speedUnit.shortLabel}",
                                c.textPrimary,
                                Modifier.weight(1f)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactSpecPill("0-100", "%.2fs".format(previewStats.zeroToHundredSec), c.amber, Modifier.weight(1f))
                            CompactSpecPill("WEIGHT", "${previewStats.massKg.toInt()} kg", c.textPrimary, Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                PerformanceSummaryCard(
                    title = if (isOwned) "Build Radar" else "Factory Spec",
                    before = stockStats,
                    after = previewStats,
                    speedUnit = speedUnit
                )
            }

            if (isSelected) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.repairVehicleFull() },
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Repair", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.refuelFull() },
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.LocalGasStation, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Refuel", maxLines = 1)
                        }
                    }
                }
            }

            if (isOwned && save.ownedVehicles.size > 1) {
                item {
                    Button(
                        onClick = { onRequestSell(previewSpec.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.racingRed, contentColor = Color.White),
                        shape = ForzaPanelShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Sell, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Sell Vehicle (+${(previewSpec.price * 0.65f).toInt()} DC)", color = Color.White)
                    }
                }
            }
        }

        // Pinned Action Footer (always visible without scrolling)
        Surface(
            color = c.cardSubsurface,
            shape = ForzaPanelShape,
            border = BorderStroke(1.dp, if (isSelected) c.amber else c.panelBorder)
        ) {
            Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isSelected -> "ACTIVE VEHICLE"
                            isOwned -> "IN YOUR GARAGE"
                            !unlocked -> "UNLOCKS LVL ${previewSpec.unlockLevel}"
                            else -> "SHOWROOM PRICE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isSelected -> c.emerald
                            isOwned -> c.textPrimary
                            !unlocked -> c.racingRed
                            else -> c.textDim
                        }
                    )
                    Text(
                        text = if (isOwned) "OWNED" else "${previewSpec.price} DC",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = BarlowCondensedFamily),
                        color = if (isOwned) c.emerald else c.amber,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                when {
                    isSelected -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.setGarageTab(GarageTab.CUSTOMIZE) },
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                                border = BorderStroke(1.dp, c.panelBorder),
                                shape = ForzaPanelShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Palette, contentDescription = null, tint = c.amber, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Style", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { viewModel.setGarageTab(GarageTab.UPGRADES) },
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = c.bgMain, contentColor = c.textPrimary),
                                border = BorderStroke(1.dp, c.panelBorder),
                                shape = ForzaPanelShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Upgrade, contentDescription = null, tint = c.amber, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tune", maxLines = 1)
                            }
                        }
                    }

                    isOwned -> {
                        Button(
                            onClick = { viewModel.selectOwnedVehicle(previewSpec.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.amber,
                                contentColor = c.textOnBrightAccent
                            ),
                            shape = ForzaPanelShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("buy_${previewSpec.id}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SELECT VEHICLE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    else -> {
                        val buyEnabled = unlocked && canAfford
                        Button(
                            onClick = { viewModel.buyVehicle(previewSpec) },
                            enabled = buyEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.amber,
                                contentColor = c.textOnBrightAccent,
                                disabledContainerColor = c.cardSubsurface,
                                disabledContentColor = c.textDim
                            ),
                            shape = ForzaPanelShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .alpha(if (buyEnabled) 1f else 0.60f)
                                .testTag("buy_${previewSpec.id}")
                        ) {
                            Icon(
                                imageVector = if (unlocked) Icons.Filled.ShoppingCart else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (buyEnabled) c.textOnBrightAccent else c.textDim,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    !unlocked -> "REQUIRES LVL ${previewSpec.unlockLevel}"
                                    !canAfford -> "NEED ${previewSpec.price} DC"
                                    else -> "BUY (${previewSpec.price} DC)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSpecPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val c = rdColors
    Surface(
        color = c.panelBottom,
        shape = ForzaPanelShape,
        border = BorderStroke(1.dp, c.panelBorder),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.textDim)
            Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SellCarsTab(
    uiState: GameUiState,
    onRequestSell: (String) -> Unit
) {
    val c = rdColors
    val save = uiState.saveData
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            MotorsportSectionHeader(
                "Resale Desk",
                if (save.ownedVehicles.size <= 1) "Own 2+ cars to sell" else "65% instant DC payout",
                c.racingRed
            )
        }
        items(save.ownedVehicles) { rec ->
            val spec = VehicleCatalog.byId(rec.vehicleId)
            val refund = (spec.price * 0.65f).toInt()
            Surface(
                color = c.cardSubsurface,
                shape = ForzaPanelShape,
                border = BorderStroke(1.dp, c.border)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(spec.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("+$refund DC • ${rec.upgrades.totalStages()} upgrades", style = MaterialTheme.typography.labelSmall, color = c.amber)
                    }
                    val canSell = save.ownedVehicles.size > 1
                    Button(
                        onClick = { onRequestSell(rec.vehicleId) },
                        enabled = canSell,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.racingRed,
                            contentColor = Color.White,
                            disabledContainerColor = c.cardSubsurface,
                            disabledContentColor = c.textDim
                        ),
                        shape = ForzaPanelShape,
                        modifier = Modifier
                            .height(48.dp)
                            .alpha(if (canSell) 1f else 0.60f)
                    ) {
                        Icon(Icons.Filled.Sell, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sell")
                    }
                }
            }
        }
    }
}

@Composable
fun PerformanceAnalysisTab(
    spec: VehicleSpec,
    stock: EffectiveVehicleStats,
    current: EffectiveVehicleStats,
    speedUnit: SpeedUnit
) {
    val c = rdColors
    var compareId by remember { mutableStateOf(VehicleCatalog.allVehicles.last().id) }
    val compareSpec = VehicleCatalog.byId(compareId)
    val compareStats = VehicleCatalog.computeEffectiveStats(compareSpec, VehicleUpgrades(), VehicleCustomization())

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            PerformanceSummaryCard("${spec.name} (Stock vs Current)", stock, current, speedUnit)
        }
        item {
            MotorsportSectionHeader("Benchmark Comparison", "Compare against dealership", c.amber)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(VehicleCatalog.allVehicles) { candidate ->
                    val isSel = compareId == candidate.id
                    FilterChip(
                        selected = isSel,
                        onClick = { compareId = candidate.id },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(isSel),
                        label = { Text(candidate.name, maxLines = 1) }
                    )
                }
            }
        }
        item {
            Surface(
                color = c.cardSubsurface,
                shape = ForzaPanelShape,
                border = BorderStroke(1.dp, c.panelBorder)
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${spec.name} vs ${compareSpec.name}", style = MaterialTheme.typography.titleSmall, color = c.amber)
                    MultiAxisPerformanceChart(
                        stockValues = normalizeStats(compareStats),
                        currentValues = normalizeStats(current),
                        accentColor = c.amber
                    )
                    Text(
                        "Muted = ${compareSpec.name} (PI ${compareStats.performanceIndex}) • Amber = Preview (PI ${current.performanceIndex})",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textDim
                    )
                }
            }
        }
    }
}

@Composable
fun UpgradesTab(
    record: OwnedVehicleRecord,
    stock: EffectiveVehicleStats,
    current: EffectiveVehicleStats,
    speedUnit: SpeedUnit,
    viewModel: GameViewModel
) {
    val c = rdColors
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            PerformanceSummaryCard("Stock vs Tuned Build", stock, current, speedUnit)
        }
        items(UpgradeSlot.entries) { slot ->
            val stage = record.upgrades.stageOf(slot)
            val cost = slot.costForNextStage(stage)
            val canUpgrade = stage < 3
            Surface(
                color = c.cardSubsurface,
                shape = ForzaPanelShape,
                border = BorderStroke(1.dp, if (!canUpgrade) c.emerald else c.panelBorder)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(slot.displayName, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Stage $stage / 3", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                    }
                    Button(
                        onClick = { viewModel.purchaseUpgrade(slot) },
                        enabled = canUpgrade,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.amber,
                            contentColor = c.textOnBrightAccent,
                            disabledContainerColor = c.emerald.copy(alpha = 0.22f),
                            disabledContentColor = c.emerald
                        ),
                        shape = ForzaPanelShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("upgrade_${slot.name}")
                    ) {
                        Text(
                            if (stage >= 3) "MAX" else "$cost DC",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleDetailsTab(
    spec: VehicleSpec,
    record: OwnedVehicleRecord?,
    current: EffectiveVehicleStats,
    speedUnit: SpeedUnit
) {
    val c = rdColors
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            MotorsportSectionHeader(spec.name, spec.manufacturerStyle, c.amber)
        }
        item {
            Surface(
                color = c.cardSubsurface,
                shape = ForzaPanelShape,
                border = BorderStroke(1.dp, c.border)
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpecRow("Category", spec.category.displayName)
                    SpecRow("Engine", spec.engineConfig)
                    SpecRow("Drivetrain", spec.drivetrain.label)
                    SpecRow("Horsepower", "${current.horsepower.toInt()} HP")
                    SpecRow("Torque", "${current.torqueNm.toInt()} Nm")
                    SpecRow("Curb Weight", "${current.massKg.toInt()} kg")
                    SpecRow("Top Speed", "${formatSpeed(current.topSpeedKmh, speedUnit)} ${speedUnit.shortLabel}")
                    SpecRow("0–100 km/h", "%.2f s".format(current.zeroToHundredSec))
                    SpecRow("Fuel Tank", "${spec.fuelCapacityLiters.toInt()} L" + (record?.let { " (${it.fuelLiters.toInt()} L)" } ?: ""))
                    if (record != null) {
                        SpecRow("Odometer", "%.1f km".format(record.odometerKm))
                        SpecRow("Tires", record.customization.tireCompound.label)
                        SpecRow("Exhaust", record.customization.exhaustStyle.label)
                    } else {
                        SpecRow("Showroom Price", "${spec.price} DC")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    val c = rdColors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
    }
}

@Composable
fun PerformanceSummaryCard(
    title: String,
    before: EffectiveVehicleStats,
    after: EffectiveVehicleStats,
    speedUnit: SpeedUnit
) {
    val c = rdColors
    Surface(
        color = c.cardSubsurface,
        shape = ForzaPanelShape,
        border = BorderStroke(1.dp, c.panelBorder)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = c.amber, modifier = Modifier.size(15.dp))
                    Text(title, style = MaterialTheme.typography.labelLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("PI ${after.performanceIndex}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily), color = c.amber)
            }
            MultiAxisPerformanceChart(
                stockValues = normalizeStats(before),
                currentValues = normalizeStats(after),
                accentColor = c.amber
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${after.horsepower.toInt()} HP", style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = c.emerald)
                Text("${formatSpeed(after.topSpeedKmh, speedUnit)} ${speedUnit.shortLabel}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = c.textPrimary)
                Text("0-100 %.2fs".format(after.zeroToHundredSec), style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = c.amber)
            }
        }
    }
}

fun normalizeStats(s: EffectiveVehicleStats): List<Float> = listOf(
    (s.horsepower / 1350f).coerceIn(0.1f, 1f),
    (s.topSpeedKmh / 430f).coerceIn(0.1f, 1f),
    (s.tireGrip / 1.75f).coerceIn(0.1f, 1f),
    (s.brakingPower / 22f).coerceIn(0.1f, 1f),
    (0.30f + s.downforceFactor * 0.9f).coerceIn(0.1f, 1f)
)
