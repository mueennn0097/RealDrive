package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.save.AppThemeMode
import com.example.save.GarageCameraPreset
import com.example.save.ShowroomEnvironment
import com.example.systems.AppScreen
import com.example.systems.GameViewModel
import com.example.ui.CareerEventsScreen
import com.example.ui.GarageScreen
import com.example.ui.MainMenuScreen
import com.example.ui.ProfileEconomyScreen
import com.example.ui.SettingsScreen
import com.example.ui.theme.RealDriveTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w960dp-h540dp-land")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("RealDrive", appName)
    }

    @Test
    fun `settings screen toggles premium dark and premium light themes`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = GameViewModel(app)

        composeRule.setContent {
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            RealDriveTheme(themeMode = uiState.saveData.settings.themeMode, highContrast = uiState.saveData.settings.highContrastUi) {
                SettingsScreen(uiState = uiState, viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("theme_light_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.PREMIUM_LIGHT, vm.uiState.value.saveData.settings.themeMode)

        composeRule.onNodeWithTag("theme_dark_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.PREMIUM_DARK, vm.uiState.value.saveData.settings.themeMode)
    }

    @Test
    fun `garage screen previews unowned cars switches camera presets and buys vehicle`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = GameViewModel(app)
        vm.navigateTo(AppScreen.GARAGE)

        composeRule.setContent {
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            RealDriveTheme(themeMode = uiState.saveData.settings.themeMode) {
                GarageScreen(uiState = uiState, viewModel = vm)
            }
        }

        composeRule.onNodeWithText("3D AUTOMOTIVE SHOWROOM").assertIsDisplayed()
        composeRule.onNodeWithTag("garage_cam_FRONT").performClick()
        assertEquals(GarageCameraPreset.FRONT, vm.uiState.value.garageCameraPreset)

        composeRule.onNodeWithTag("showroom_env_GLASS_PAVILION").performClick()
        assertEquals(ShowroomEnvironment.GLASS_PAVILION, vm.uiState.value.saveData.settings.showroomEnvironment)

        // Step to next car in carousel and verify preview updates
        composeRule.onNodeWithTag("garage_next_btn").performClick()
        composeRule.waitForIdle()
        val previewId = vm.uiState.value.garagePreviewVehicleId
        assertTrue(previewId != "urban_pulse_hatch")

        // Claim daily reward so balance exceeds 18,500 DC, then preview and purchase Horizon Touring Sedan
        vm.claimDailyReward()
        composeRule.waitForIdle()
        val affordable = com.example.vehicles.VehicleCatalog.byId("horizon_sedan")
        vm.previewGarageVehicle(affordable.id)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("buy_${affordable.id}").performClick()
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.saveData.ownedVehicles.any { it.vehicleId == affordable.id })
        assertEquals(affordable.id, vm.uiState.value.saveData.selectedVehicleId)
    }

    @Test
    fun `main menu career and profile screens render icons and backdrops in light theme`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = GameViewModel(app)
        vm.setThemeMode(AppThemeMode.PREMIUM_LIGHT)

        composeRule.setContent {
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            RealDriveTheme(themeMode = uiState.saveData.settings.themeMode) {
                when (uiState.screen) {
                    AppScreen.CAREER_EVENTS -> CareerEventsScreen(uiState, vm)
                    AppScreen.STATISTICS -> ProfileEconomyScreen(uiState, vm)
                    else -> MainMenuScreen(uiState, vm) {}
                }
            }
        }

        composeRule.onNodeWithTag("continue_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_garage").assertIsDisplayed()

        vm.navigateTo(AppScreen.CAREER_EVENTS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("MOTORSPORT EVENTS & CAREER").assertIsDisplayed()

        vm.navigateTo(AppScreen.STATISTICS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DRIVER PROFILE, STATS & ECONOMY").assertIsDisplayed()
    }
}
