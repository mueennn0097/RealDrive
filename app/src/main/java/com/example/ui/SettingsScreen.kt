package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.save.AppThemeMode
import com.example.save.GraphicsPreset
import com.example.save.HudLayoutMode
import com.example.save.InputControlMode
import com.example.save.ShowroomEnvironment
import com.example.save.SpeedUnit
import com.example.save.TouchControlStyle
import com.example.systems.AppScreen
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.MotorsportSectionBackdrop
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.MotorsportSlider
import com.example.ui.components.themedFilterChipBorder
import com.example.ui.components.themedFilterChipColors
import com.example.ui.components.themedSwitchColors
import com.example.ui.theme.rdColors
import com.example.weather.WeatherType

private enum class SettingsCategory(val label: String, val icon: ImageVector) {
    APPEARANCE("Appearance & Theme", Icons.Filled.Palette),
    GRAPHICS("Graphics", Icons.Filled.Tune),
    CONTROLS("Controls", Icons.Filled.Gamepad),
    CAMERA("Camera", Icons.Filled.CameraAlt),
    AUDIO("Audio", Icons.Filled.GraphicEq),
    DISPLAY("Display & HUD", Icons.Filled.DisplaySettings),
    WORLD("Time & Weather", Icons.Filled.WbSunny)
}

@Composable
fun SettingsScreen(uiState: GameUiState, viewModel: GameViewModel) {
    BackHandler { viewModel.navigateTo(AppScreen.MAIN_MENU) }
    val c = rdColors
    val s = uiState.saveData.settings
    val env = uiState.environment
    var selectedCat by remember { mutableStateOf(SettingsCategory.APPEARANCE) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxHeight < 460.dp || maxWidth < 860.dp

        MotorsportSectionBackdrop(
            drawableRes = R.drawable.ic_app_emblem_1797358375999,
            contentDescription = "Simulator Settings Backdrop",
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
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
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = c.amber, modifier = Modifier.size(if (isCompact) 18.dp else 22.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                "SIMULATOR SETTINGS",
                                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Theme (${s.themeMode.label}), Graphics, Controls, Camera & HUD",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Quick Header Theme Switcher Pill
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val isDark = s.themeMode == AppThemeMode.PREMIUM_DARK
                        FilterChip(
                            selected = isDark,
                            onClick = { viewModel.setThemeMode(AppThemeMode.PREMIUM_DARK) },
                            colors = themedFilterChipColors(),
                            border = themedFilterChipBorder(isDark),
                            leadingIcon = { Icon(Icons.Filled.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Dark", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = !isDark,
                            onClick = { viewModel.setThemeMode(AppThemeMode.PREMIUM_LIGHT) },
                            colors = themedFilterChipColors(),
                            border = themedFilterChipBorder(!isDark),
                            leadingIcon = { Icon(Icons.Filled.LightMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Light", maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)) {
                CarbonSurfacePanel(alpha = 0.78f, modifier = Modifier.weight(0.34f).fillMaxHeight()) {
                    LazyColumn(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SettingsCategory.entries.filter { it != SettingsCategory.WORLD }) { cat ->
                            val active = selectedCat == cat
                            Surface(
                                color = if (active) c.amber.copy(alpha = 0.16f) else c.cardSubsurface,
                                shape = ForzaPanelShape,
                                border = BorderStroke(1.dp, if (active) c.amber else c.panelBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_cat_${cat.name}")
                                    .clickable {
                                        viewModel.playClickSfx()
                                        selectedCat = cat
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(cat.icon, contentDescription = cat.label, tint = if (active) c.amber else c.textDim, modifier = Modifier.size(20.dp))
                                    Text(cat.label, style = MaterialTheme.typography.titleSmall, color = if (active) c.textPrimary else c.textDim)
                                }
                            }
                        }
                    }
                }

                CarbonSurfacePanel(accentColor = c.panelBorder, modifier = Modifier.weight(0.66f).fillMaxHeight()) {
                    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (selectedCat) {
                            SettingsCategory.APPEARANCE -> {
                                item {
                                    MotorsportSectionHeader(
                                        "UI Theme Mode",
                                        "Switch between Premium Dark & Premium Light without affecting 3D world lighting",
                                        c.gold
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        ThemeModeCard(
                                            mode = AppThemeMode.PREMIUM_DARK,
                                            selected = s.themeMode == AppThemeMode.PREMIUM_DARK,
                                            icon = Icons.Filled.DarkMode,
                                            tag = "theme_dark_btn",
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.setThemeMode(AppThemeMode.PREMIUM_DARK) }
                                        )
                                        ThemeModeCard(
                                            mode = AppThemeMode.PREMIUM_LIGHT,
                                            selected = s.themeMode == AppThemeMode.PREMIUM_LIGHT,
                                            icon = Icons.Filled.LightMode,
                                            tag = "theme_light_btn",
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.setThemeMode(AppThemeMode.PREMIUM_LIGHT) }
                                        )
                                    }
                                }
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Filled.Contrast, contentDescription = null, tint = c.cyan, modifier = Modifier.size(20.dp))
                                            Column {
                                                Text("High-Contrast UI Borders & Labels", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                                Text("Boosts panel borders and secondary text readability", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                            }
                                        }
                                        Switch(
                                            checked = s.highContrastUi,
                                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(highContrastUi = v) } },
                                            colors = themedSwitchColors(),
                                            modifier = Modifier.testTag("high_contrast_switch")
                                        )
                                    }
                                }
                                item {
                                    MotorsportSectionHeader("Garage Showroom Environment", "Studio lighting & architecture for 3D vehicle inspection", c.cyanBright)
                                    Spacer(Modifier.height(6.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(ShowroomEnvironment.entries) { envChoice ->
                                            val isSel = s.showroomEnvironment == envChoice
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { viewModel.setShowroomEnvironment(envChoice) },
                                                colors = themedFilterChipColors(),
                                                border = themedFilterChipBorder(isSel),
                                                leadingIcon = { Icon(Icons.Filled.Garage, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                                label = { Text(envChoice.label) },
                                                modifier = Modifier.testTag("settings_showroom_${envChoice.name}")
                                            )
                                        }
                                    }
                                }
                            }

                            SettingsCategory.GRAPHICS -> {
                                item {
                                    MotorsportSectionHeader("Graphics Quality", "Presets & OpenGL Shader Controls", c.cyanBright)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        GraphicsPreset.entries.forEach { preset ->
                                            val isSel = s.graphicsPreset == preset
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { viewModel.applyGraphicsPreset(preset) },
                                                colors = themedFilterChipColors(),
                                                border = themedFilterChipBorder(isSel),
                                                label = { Text(preset.label) }
                                            )
                                        }
                                    }
                                }
                                item {
                                    Text("Resolution Scale: ${(s.resolutionScale * 100).toInt()}%", color = c.textDim)
                                    MotorsportSlider(value = s.resolutionScale, valueRange = 0.5f..1.0f, onValueChange = { v -> viewModel.updateSettings { it.copy(resolutionScale = v) } })
                                    SettingToggle("Dynamic Shadows", s.shadowsEnabled) { v -> viewModel.updateSettings { it.copy(shadowsEnabled = v) } }
                                    SettingToggle("Dynamic Paint Reflections", s.reflectionsEnabled) { v -> viewModel.updateSettings { it.copy(reflectionsEnabled = v) } }
                                    SettingToggle("Anti-Aliasing", s.antiAliasingEnabled) { v -> viewModel.updateSettings { it.copy(antiAliasingEnabled = v) } }
                                    SettingToggle("Speed Motion Blur", s.motionBlurEnabled) { v -> viewModel.updateSettings { it.copy(motionBlurEnabled = v) } }
                                }
                            }

                            SettingsCategory.CONTROLS -> {
                                item {
                                    MotorsportSectionHeader("Input & Driving Controls", "Touch, Gamepad & Steering Assists", c.cyanBright)
                                    Spacer(Modifier.height(6.dp))
                                    Text("Touch Control Layout", color = c.textDim)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TouchControlStyle.entries.forEach { style ->
                                            val isSel = s.touchControlStyle == style
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { viewModel.updateSettings { it.copy(touchControlStyle = style) } },
                                                colors = themedFilterChipColors(),
                                                border = themedFilterChipBorder(isSel),
                                                label = { Text(style.label) }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("Primary Input Preference", color = c.textDim)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(InputControlMode.entries) { mode ->
                                            val isSel = s.inputControlMode == mode
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { viewModel.updateSettings { it.copy(inputControlMode = mode) } },
                                                colors = themedFilterChipColors(),
                                                border = themedFilterChipBorder(isSel),
                                                label = { Text(mode.label) }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("Steering Sensitivity: %.2fx".format(s.steeringSensitivity), color = c.textDim)
                                    MotorsportSlider(value = s.steeringSensitivity, valueRange = 0.5f..1.8f, onValueChange = { v -> viewModel.updateSettings { it.copy(steeringSensitivity = v) } })
                                    Text("Steering Counter-Steer Assist: ${(s.steeringAssistance * 100).toInt()}%", color = c.textDim)
                                    MotorsportSlider(value = s.steeringAssistance, valueRange = 0f..1f, onValueChange = { v -> viewModel.updateSettings { it.copy(steeringAssistance = v) } })
                                }
                            }

                            SettingsCategory.CAMERA -> {
                                item {
                                    MotorsportSectionHeader("Camera Rig & Field of View", "Live 3D Chase & Cockpit Framing", c.cyanBright)
                                    Spacer(Modifier.height(6.dp))
                                    Text("Follow Camera Distance: %.2fx".format(s.cameraDistance), color = c.textDim)
                                    MotorsportSlider(value = s.cameraDistance, valueRange = 0.75f..1.45f, onValueChange = { v -> viewModel.updateSettings { it.copy(cameraDistance = v) } })
                                    Text("Field of View Offset: ${if (s.cameraFovOffset >= 0) "+" else ""}${s.cameraFovOffset.toInt()}°", color = c.textDim)
                                    MotorsportSlider(value = s.cameraFovOffset, valueRange = -10f..16f, onValueChange = { v -> viewModel.updateSettings { it.copy(cameraFovOffset = v) } })
                                    Text("Camera Orbit Sensitivity: %.2fx".format(s.cameraSensitivity), color = c.textDim)
                                    MotorsportSlider(value = s.cameraSensitivity, valueRange = 0.5f..1.8f, onValueChange = { v -> viewModel.updateSettings { it.copy(cameraSensitivity = v) } })
                                    SettingToggle("High-Speed Camera Shake", s.cameraShakeEnabled) { v -> viewModel.updateSettings { it.copy(cameraShakeEnabled = v) } }
                                }
                            }

                            SettingsCategory.AUDIO -> {
                                item {
                                    MotorsportSectionHeader("Audio Engineering Mixer", "Synthesized Engine, Environment & UI SFX", c.gold)
                                    Spacer(Modifier.height(6.dp))
                                    Text("Master Volume: ${(s.masterVolume * 100).toInt()}%", color = c.textDim)
                                    MotorsportSlider(value = s.masterVolume, onValueChange = { v -> viewModel.updateSettings { it.copy(masterVolume = v) } })
                                    Text("Engine & Exhaust: ${(s.engineVolume * 100).toInt()}%", color = c.textDim)
                                    MotorsportSlider(value = s.engineVolume, onValueChange = { v -> viewModel.updateSettings { it.copy(engineVolume = v) } })
                                    Text("Tire, Collision & Horn SFX: ${(s.sfxVolume * 100).toInt()}%", color = c.textDim)
                                    MotorsportSlider(value = s.sfxVolume, onValueChange = { v -> viewModel.updateSettings { it.copy(sfxVolume = v) } })
                                    Text("Wind & Gravel Ambience: ${(s.environmentVolume * 100).toInt()}%", color = c.textDim)
                                    MotorsportSlider(value = s.environmentVolume, onValueChange = { v -> viewModel.updateSettings { it.copy(environmentVolume = v) } })
                                    SettingToggle("Subtle UI Interaction Audio", s.uiAudioEnabled) { v -> viewModel.updateSettings { it.copy(uiAudioEnabled = v) } }
                                }
                            }

                            SettingsCategory.DISPLAY -> {
                                item {
                                    MotorsportSectionHeader("Display, Units & HUD Layout", "Speedometer Units, Scale & Immersive Mode", c.cyanBright)
                                    Spacer(Modifier.height(6.dp))
                                    Text("Speed Units", color = c.textDim)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SpeedUnit.entries.forEach { u ->
                                            val isSel = s.speedUnit == u
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { viewModel.updateSettings { it.copy(speedUnit = u) } },
                                                colors = themedFilterChipColors(),
                                                border = themedFilterChipBorder(isSel),
                                                label = { Text("${u.shortLabel} (${u.label})") }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("HUD Preset Mode", color = c.textDim)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HudLayoutMode.entries.forEach { m ->
                                            val isSel = s.hudLayoutMode == m
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { viewModel.updateSettings { it.copy(hudLayoutMode = m) } },
                                                colors = themedFilterChipColors(),
                                                border = themedFilterChipBorder(isSel),
                                                label = { Text(m.label) }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("HUD Scale: ${(s.hudScale * 100).toInt()}%", color = c.textDim)
                                    MotorsportSlider(value = s.hudScale, valueRange = 0.82f..1.20f, onValueChange = { v -> viewModel.updateSettings { it.copy(hudScale = v) } })
                                    SettingToggle("Immersive Fullscreen Mode", s.fullscreenMode) { v -> viewModel.updateSettings { it.copy(fullscreenMode = v) } }
                                    SettingToggle("Show Minimap Radar", s.hudShowMinimap) { v -> viewModel.updateSettings { it.copy(hudShowMinimap = v) } }
                                    SettingToggle("Show Vehicle Telemetry & Wear", s.hudShowTelemetry) { v -> viewModel.updateSettings { it.copy(hudShowTelemetry = v) } }
                                    SettingToggle("Show ABS/TCS/ESC Assist Pills", s.hudShowAssists) { v -> viewModel.updateSettings { it.copy(hudShowAssists = v) } }
                                }
                            }

                            SettingsCategory.WORLD -> {
                                item {
                                    MotorsportSectionHeader("World Atmosphere & Time", "Dynamic Weather & 24h Day/Night Cycle", c.cyanBright)
                                    Spacer(Modifier.height(6.dp))
                                    Text("Time of Day: ${env.formattedTime()} (${env.timePhase().label})", color = c.textDim)
                                    MotorsportSlider(value = env.timeOfDayHours, valueRange = 0f..23.9f, onValueChange = { viewModel.setTimeOfDay(it) })
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(WeatherType.entries) { w ->
                                            val isSel = env.weather == w
                                            FilterChip(
                                                selected = isSel,
                                                onClick = { viewModel.setWeather(w) },
                                                colors = themedFilterChipColors(),
                                                border = themedFilterChipBorder(isSel),
                                                label = { Text(w.displayName) }
                                            )
                                        }
                                    }
                                    SettingToggle("Automatic Weather Transitions", env.autoWeather) { viewModel.toggleAutoWeather() }
                                    SettingToggle("Automatic Day/Night Cycle", env.autoTimeCycle) { viewModel.toggleAutoTime() }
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
private fun ThemeModeCard(
    mode: AppThemeMode,
    selected: Boolean,
    icon: ImageVector,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = rdColors
    Surface(
        color = if (selected) c.amber.copy(alpha = 0.16f) else c.cardSubsurface,
        shape = ForzaPanelShape,
        border = BorderStroke(1.dp, if (selected) c.amber else c.panelBorder),
        modifier = modifier
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = c.amber.copy(alpha = 0.14f),
                shape = ForzaPanelShape
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = mode.label,
                    tint = if (selected) c.amber else c.textDim,
                    modifier = Modifier.padding(8.dp).size(22.dp)
                )
            }
            Column {
                Text(mode.label, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                Text(mode.subtitle, style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = rdColors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = themedSwitchColors())
    }
}
