package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.systems.GameViewModel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.MotorsportSlider
import com.example.ui.components.themedFilterChipBorder
import com.example.ui.components.themedFilterChipColors
import com.example.ui.components.themedSwitchColors
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import com.example.vehicles.AeroKitType
import com.example.vehicles.DecalStyle
import com.example.vehicles.ExhaustStyle
import com.example.vehicles.HeadlightStyle
import com.example.vehicles.PaintFinish
import com.example.vehicles.SpoilerType
import com.example.vehicles.TireCompound
import com.example.vehicles.VehicleCustomization
import com.example.vehicles.WheelStyle

private data class PaintColorSwatch(val name: String, val family: String, val hex: Long)

private val paintPalette = listOf(
    PaintColorSwatch("Corsa Rosso", "Reds", 0xFFD50000L),
    PaintColorSwatch("Crimson Cherry", "Reds", 0xFF9B111EL),
    PaintColorSwatch("Electric Cyan", "Blues", 0xFF00E5FFL),
    PaintColorSwatch("Cobalt Velocity", "Blues", 0xFF1E88E5L),
    PaintColorSwatch("Midnight Sapphire", "Blues", 0xFF0D2C54L),
    PaintColorSwatch("Emerald Track", "Greens", 0xFF00C853L),
    PaintColorSwatch("British Racing", "Greens", 0xFF1B5E20L),
    PaintColorSwatch("Solar Yellow", "Yellows", 0xFFFFD600L),
    PaintColorSwatch("Papaya Orange", "Oranges", 0xFFFF6D00L),
    PaintColorSwatch("Ultraviolet", "Purples", 0xFF8E24AAL),
    PaintColorSwatch("Glacier White", "Whites", 0xFFF5F5F5L),
    PaintColorSwatch("Obsidian Matte", "Blacks", 0xFF16191FL),
    PaintColorSwatch("Liquid Silver", "Silvers", 0xFFB0BEC5L),
    PaintColorSwatch("Titanium Gold", "Golds", 0xFFD4AF37L)
)

@Composable
fun GarageCustomizeTab(
    custom: VehicleCustomization,
    playerCoins: Int,
    viewModel: GameViewModel
) {
    val c = rdColors
    val curColor = Color(custom.paintColorHex)
    var redChannel by remember(custom.paintColorHex) { mutableFloatStateOf(curColor.red) }
    var greenChannel by remember(custom.paintColorHex) { mutableFloatStateOf(curColor.green) }
    var blueChannel by remember(custom.paintColorHex) { mutableFloatStateOf(curColor.blue) }

    fun applyCustomRgb() {
        val r = (redChannel * 255f).toInt().coerceIn(0, 255)
        val g = (greenChannel * 255f).toInt().coerceIn(0, 255)
        val b = (blueChannel * 255f).toInt().coerceIn(0, 255)
        val hex = 0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
        viewModel.updateSelectedCustomization { it.copy(paintColorHex = hex) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MotorsportSectionHeader("Paint & Finish Studio", "Live 3D metallic & pearl", c.violet)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(paintPalette) { swatch ->
                    val selected = custom.paintColorHex == swatch.hex
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.hex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) c.gold else c.border,
                                    shape = CircleShape
                                )
                                .clickable { viewModel.updateSelectedCustomization { it.copy(paintColorHex = swatch.hex) } },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = swatch.name, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(swatch.family, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                color = c.cardSubsurface,
                shape = ForzaPanelShape,
                border = BorderStroke(1.dp, c.panelBorder)
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Custom RGB Paint Mixer", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    Text(
                        "R ${(redChannel * 255).toInt()} • G ${(greenChannel * 255).toInt()} • B ${(blueChannel * 255).toInt()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                        color = c.textDim
                    )
                    MotorsportSlider(value = redChannel, onValueChange = { redChannel = it; applyCustomRgb() })
                    MotorsportSlider(value = greenChannel, onValueChange = { greenChannel = it; applyCustomRgb() })
                    MotorsportSlider(value = blueChannel, onValueChange = { blueChannel = it; applyCustomRgb() })
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Surface Finish", style = MaterialTheme.typography.labelLarge, color = c.textDim)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(PaintFinish.entries) { fin ->
                    val isSel = custom.paintFinish == fin
                    FilterChip(
                        selected = isSel,
                        onClick = { viewModel.updateSelectedCustomization { it.copy(paintFinish = fin) } },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(isSel),
                        label = { Text(fin.label) }
                    )
                }
            }
        }

        item {
            MotorsportSectionHeader("Wheels & Tires", "3D rims & grip compound", c.gold)
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(WheelStyle.entries) { ws ->
                    val isSel = custom.wheelStyle == ws
                    FilterChip(
                        selected = isSel,
                        onClick = { viewModel.updateSelectedCustomization { it.copy(wheelStyle = ws) } },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(isSel),
                        label = { Text(ws.label) }
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                items(
                    listOf(
                        0xFFD0D7E2L to "Alloy",
                        0xFF1A1D22L to "Gloss Black",
                        0xFFD4AF37L to "Bronze Gold",
                        0xFF90A4AEL to "Gunmetal"
                    )
                ) { (hex, lbl) ->
                    val isSel = custom.wheelColorHex == hex
                    FilterChip(
                        selected = isSel,
                        onClick = { viewModel.updateSelectedCustomization { it.copy(wheelColorHex = hex) } },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(isSel),
                        label = { Text(lbl) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Tire Compound", style = MaterialTheme.typography.labelLarge, color = c.textDim)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TireCompound.entries) { tc ->
                    val equipped = custom.tireCompound == tc
                    FilterChip(
                        selected = equipped,
                        onClick = {
                            if (!equipped) {
                                viewModel.purchaseCustomization(tc.priceDc, tc.label) {
                                    it.copy(tireCompound = tc)
                                }
                            }
                        },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(equipped),
                        label = {
                            Text(if (tc.priceDc == 0 || equipped) tc.label else "${tc.label} (${tc.priceDc} DC)")
                        }
                    )
                }
            }
        }

        item {
            MotorsportSectionHeader("Aero, Kits & Exhaust", "Downforce & HP", c.amber)
            Spacer(Modifier.height(4.dp))
            Text("Rear Spoiler", style = MaterialTheme.typography.labelLarge, color = c.textDim)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SpoilerType.entries) { sp ->
                    val cost = sp.ordinal * 450
                    val equipped = custom.spoiler == sp
                    FilterChip(
                        selected = equipped,
                        onClick = {
                            if (!equipped) {
                                viewModel.purchaseCustomization(cost, sp.label) { it.copy(spoiler = sp) }
                            }
                        },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(equipped),
                        label = { Text(if (cost == 0 || equipped) sp.label else "${sp.label} ($cost DC)") }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Body Kit", style = MaterialTheme.typography.labelLarge, color = c.textDim)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AeroKitType.entries) { kit ->
                    val cost = kit.ordinal * 650
                    val equipped = custom.bumperKit == kit
                    FilterChip(
                        selected = equipped,
                        onClick = {
                            if (!equipped) {
                                viewModel.purchaseCustomization(cost, kit.label) { it.copy(bumperKit = kit, sideSkirts = kit) }
                            }
                        },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(equipped),
                        label = { Text(if (cost == 0 || equipped) kit.label else "${kit.label} ($cost DC)") }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Exhaust System", style = MaterialTheme.typography.labelLarge, color = c.textDim)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ExhaustStyle.entries) { ex ->
                    val equipped = custom.exhaustStyle == ex
                    FilterChip(
                        selected = equipped,
                        onClick = {
                            if (!equipped) {
                                viewModel.purchaseCustomization(ex.priceDc, ex.label) { it.copy(exhaustStyle = ex) }
                            }
                        },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(equipped),
                        label = { Text(if (ex.priceDc == 0 || equipped) ex.label else "${ex.label} (${ex.priceDc} DC)") }
                    )
                }
            }
        }

        item {
            MotorsportSectionHeader("Lights, Tint & Plate", "Headlights & decals", c.amber)
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(HeadlightStyle.entries) { hl ->
                    val isSel = custom.headlightStyle == hl
                    FilterChip(
                        selected = isSel,
                        onClick = { viewModel.updateSelectedCustomization { it.copy(headlightStyle = hl) } },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(isSel),
                        label = { Text(hl.label) }
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DecalStyle.entries) { dc ->
                    val isSel = custom.decalStyle == dc
                    FilterChip(
                        selected = isSel,
                        onClick = { viewModel.updateSelectedCustomization { it.copy(decalStyle = dc) } },
                        colors = themedFilterChipColors(),
                        border = themedFilterChipBorder(isSel),
                        label = { Text(dc.label) }
                    )
                }
            }
            Text("Window Tint (${(custom.windowTint * 100).toInt()}%)", style = MaterialTheme.typography.labelLarge, color = c.textDim)
            MotorsportSlider(
                value = custom.windowTint,
                onValueChange = { v -> viewModel.updateSelectedCustomization { it.copy(windowTint = v) } }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Smoked Taillights", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                Switch(
                    checked = custom.smokedTaillights,
                    onCheckedChange = { v -> viewModel.updateSelectedCustomization { it.copy(smokedTaillights = v) } },
                    colors = themedSwitchColors()
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = custom.licensePlate,
                    onValueChange = { txt -> viewModel.updateSelectedCustomization { it.copy(licensePlate = txt.take(9).uppercase()) } },
                    label = { Text("Plate") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { viewModel.startFreeRoam() },
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                    shape = ForzaPanelShape,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("customize_confirm_drive")
                ) {
                    Text("Save & Drive", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Balance: $playerCoins DC", style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = c.amber)
        }
    }
}
