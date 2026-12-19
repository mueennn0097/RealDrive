package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.systems.AppScreen
import com.example.systems.GameViewModel
import com.example.ui.CareerEventsScreen
import com.example.ui.DrivingHud
import com.example.ui.GarageScreen
import com.example.ui.LevelUpModal
import com.example.ui.MainMenuScreen
import com.example.ui.MissionRewardModal
import com.example.ui.OpenGlViewport
import com.example.ui.PauseModal
import com.example.ui.ProfileEconomyScreen
import com.example.ui.RaceResultsModal
import com.example.ui.ServiceStationModal
import com.example.ui.SettingsScreen
import com.example.ui.WorldMapScreen
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.PortraitRotateGate
import com.example.ui.theme.RealDriveTheme
import com.example.ui.theme.rdColors
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        setContent {
            val vm: GameViewModel = viewModel()
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val settings = uiState.saveData.settings

            RealDriveTheme(
                themeMode = settings.themeMode,
                highContrast = settings.highContrastUi
            ) {
                val c = rdColors

                val fullscreen = settings.fullscreenMode
                LaunchedEffect(fullscreen) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (fullscreen) {
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                LaunchedEffect(uiState.toastBanner) {
                    if (uiState.toastBanner != null) {
                        delay(2800)
                        vm.dismissToast()
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isPortrait = maxHeight > maxWidth

                    if (isPortrait) {
                        PortraitRotateGate()
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Keep OpenGL surface alive across screens so GLB models & textures stay warm in VRAM
                            OpenGlViewport(viewModel = vm, screen = uiState.screen)

                            AnimatedContent(
                                targetState = uiState.screen,
                                transitionSpec = {
                                    (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 20 })
                                        .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 24 })
                                },
                                label = "screen_transition"
                            ) { currentScreen ->
                                when (currentScreen) {
                                    AppScreen.MAIN_MENU -> MainMenuScreen(
                                        uiState = uiState,
                                        viewModel = vm,
                                        onQuit = { finish() }
                                    )
                                    AppScreen.DRIVING -> DrivingHud(uiState = uiState, viewModel = vm)
                                    AppScreen.WORLD_MAP -> WorldMapScreen(uiState = uiState, viewModel = vm)
                                    AppScreen.GARAGE -> GarageScreen(uiState = uiState, viewModel = vm)
                                    AppScreen.CAREER_EVENTS -> CareerEventsScreen(uiState = uiState, viewModel = vm)
                                    AppScreen.SETTINGS -> SettingsScreen(uiState = uiState, viewModel = vm)
                                    AppScreen.STATISTICS -> ProfileEconomyScreen(uiState = uiState, viewModel = vm)
                                }
                            }

                            if (uiState.screen == AppScreen.DRIVING && uiState.isPaused) {
                                PauseModal(uiState = uiState, viewModel = vm)
                            }
                            if (uiState.serviceModalOpen) {
                                ServiceStationModal(uiState = uiState, viewModel = vm)
                            }
                            if (uiState.activeEvent?.finished == true) {
                                RaceResultsModal(uiState = uiState, viewModel = vm)
                            }
                            uiState.missionRewardModal?.let { summary ->
                                MissionRewardModal(summary = summary, onCollect = { vm.dismissMissionRewardModal() })
                            }
                            uiState.levelUpBanner?.let { banner ->
                                LevelUpModal(banner = banner, onDismiss = { vm.dismissLevelUpBanner() })
                            }
                            uiState.saveCorruptedMessage?.let { msg ->
                                AlertDialog(
                                    onDismissRequest = { vm.dismissCorruptionAlert() },
                                    containerColor = c.bgMain,
                                    shape = ForzaPanelShape,
                                    title = { Text("Save Recovery", color = c.amber) },
                                    text = { Text(msg, color = c.textDim) },
                                    confirmButton = {
                                        Button(onClick = { vm.dismissCorruptionAlert() }, shape = ForzaPanelShape) { Text("OK") }
                                    }
                                )
                            }

                            AnimatedVisibility(
                                visible = uiState.toastBanner != null,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 14.dp)
                            ) {
                                Surface(
                                    color = c.panelBg,
                                    shape = ForzaPanelShape,
                                    border = BorderStroke(1.dp, c.panelBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.NotificationsActive,
                                            contentDescription = null,
                                            tint = c.amber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = uiState.toastBanner.orEmpty(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = c.textPrimary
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
