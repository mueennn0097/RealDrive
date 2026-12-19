package com.example.systems

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioTelemetry
import com.example.audio.SoundEngine
import com.example.audio.UiSfx
import com.example.economy.AchievementId
import com.example.economy.CoinTransaction
import com.example.economy.DailyChallenge
import com.example.economy.LevelUpBanner
import com.example.economy.PlayerStatsRecord
import com.example.economy.ProgressionRules
import com.example.engine.CameraMode
import com.example.engine.MathUtils
import com.example.engine.RenderSceneSnapshot
import com.example.multiplayer.OfflineMultiplayerStub
import com.example.physics.DrivingMode
import com.example.physics.TransmissionMode
import com.example.physics.VehicleControlInput
import com.example.physics.VehicleDamageState
import com.example.physics.VehiclePhysicsEngine
import com.example.physics.VehiclePhysicsState
import com.example.racing.ActiveEventSession
import com.example.racing.EventCatalog
import com.example.racing.MissionCatalog
import com.example.racing.MissionDef
import com.example.racing.MissionManager
import com.example.racing.MissionRewardSummary
import com.example.racing.RaceEngine
import com.example.racing.RaceEventDef
import com.example.save.AppThemeMode
import com.example.save.GameSettings
import com.example.save.GarageCameraPreset
import com.example.save.GraphicsPreset
import com.example.save.HudLayoutMode
import com.example.save.LoadSaveResult
import com.example.save.RealDriveDatabase
import com.example.save.SaveGamePayload
import com.example.save.SaveRepository
import com.example.save.ShowroomEnvironment
import com.example.traffic.TrafficSystem
import com.example.vehicles.OwnedVehicleRecord
import com.example.vehicles.UpgradeSlot
import com.example.vehicles.VehicleCatalog
import com.example.vehicles.VehicleCategory
import com.example.vehicles.VehicleCustomization
import com.example.vehicles.VehicleSpec
import com.example.weather.EnvironmentController
import com.example.weather.EnvironmentState
import com.example.weather.WeatherType
import com.example.world.GpsRoute
import com.example.world.LandmarkType
import com.example.world.OpenWorldData
import com.example.world.RegionId
import com.example.world.WorldLandmark
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

enum class AppScreen {
    MAIN_MENU,
    DRIVING,
    WORLD_MAP,
    GARAGE,
    CAREER_EVENTS,
    SETTINGS,
    STATISTICS
}

enum class GarageTab(val label: String) {
    MY_GARAGE("My Vehicles"),
    DEALERSHIP("Buy Cars"),
    SELL_CARS("Sell Cars"),
    PERFORMANCE("Performance"),
    CUSTOMIZE("Customize"),
    UPGRADES("Upgrades"),
    VEHICLE_DETAILS("Specs")
}

enum class CareerEventsTab(val label: String) {
    RACING_EVENTS("Racing Events"),
    CAREER_TIERS("Career Tiers"),
    CHALLENGES("Challenges")
}

enum class ProfileEconomyTab(val label: String) {
    OVERVIEW("Driver Profile"),
    ACHIEVEMENTS("Achievements"),
    ECONOMY("Drive Coins")
}

data class GameUiState(
    val screen: AppScreen = AppScreen.MAIN_MENU,
    val garageTab: GarageTab = GarageTab.MY_GARAGE,
    val careerEventsTab: CareerEventsTab = CareerEventsTab.RACING_EVENTS,
    val profileEconomyTab: ProfileEconomyTab = ProfileEconomyTab.OVERVIEW,
    val isPaused: Boolean = false,
    val hasSavedGame: Boolean = false,
    val toastBanner: String? = null,
    val levelUpBanner: LevelUpBanner? = null,
    val saveCorruptedMessage: String? = null,
    val saveData: SaveGamePayload = SaveGamePayload(),
    val physics: VehiclePhysicsState = VehiclePhysicsState(),
    val environment: EnvironmentState = EnvironmentState(),
    val cameraMode: CameraMode = CameraMode.CHASE,
    val headlightsOn: Boolean = false,
    val highBeamsOn: Boolean = false,
    val leftIndicatorOn: Boolean = false,
    val rightIndicatorOn: Boolean = false,
    val hornActive: Boolean = false,
    val onFootMode: Boolean = false,
    val footX: Float = 0f,
    val footZ: Float = 28f,
    val footYawRad: Float = 0f,
    val currentRegion: RegionId = RegionId.MEGACITY,
    val nearbyLandmark: WorldLandmark? = null,
    val activeRoute: GpsRoute? = null,
    val activeEvent: ActiveEventSession? = null,
    val serviceModalOpen: Boolean = false,
    val confirmNewGameOpen: Boolean = false,
    val garageOrbitYaw: Float = GarageCameraPreset.THREE_QUARTER.yawRad,
    val garageOrbitPitch: Float = GarageCameraPreset.THREE_QUARTER.pitchRad,
    val garageOrbitDist: Float = 1.0f,
    val garagePreviewVehicleId: String = "urban_pulse_hatch",
    val garageCategoryFilter: VehicleCategory? = null,
    val garageCameraPreset: GarageCameraPreset = GarageCameraPreset.THREE_QUARTER,
    val garageTurntableSpinning: Boolean = true,
    val garageAssetLoading: Boolean = false,
    val garageAssetError: String? = null,
    val garageRetryNonce: Int = 0,
    val currentSpeedKmh: Float = 0f,
    val missionRewardModal: MissionRewardSummary? = null,
    val missionCompleteBanner: MissionDef? = null,
    val isCrashed: Boolean = false,
    val crashTimerSec: Float = 0f,
    val multiplayerOfflineReason: String = ""
)

class GameViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    val world = OpenWorldData()
    private val physicsEngine = VehiclePhysicsEngine(world)
    private val trafficSystem = TrafficSystem(world)
    private val raceEngine = RaceEngine(world)
    private val envController = EnvironmentController()
    private val soundEngine = SoundEngine()
    val multiplayerStub = OfflineMultiplayerStub()

    private val saveRepo = SaveRepository(RealDriveDatabase.getInstance(application).saveSlotDao())

    private val _uiState = MutableStateFlow(
        GameUiState(
            saveData = MissionManager.normalize(SaveGamePayload()),
            multiplayerOfflineReason = "Single-player build (online servers offline)."
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    val dailyChallenges = listOf(
        DailyChallenge("dc_speed", "200 km/h Club", "Reach 200 km/h anywhere on the map.", 200f, 3500, 300),
        DailyChallenge("dc_dist", "Road Warrior", "Drive 3 km in a single career profile.", 3000f, 2800, 250),
        DailyChallenge("dc_drift", "Tire Smoke", "Score 1,500+ drift points in any Drift event.", 1500f, 4000, 350)
    )

    @Volatile
    private var currentInput = VehicleControlInput()

    @Volatile
    private var lastAutosaveTimeMs = System.currentTimeMillis()

    @Volatile
    private var lastUiSyncTimeMs = 0L

    @Volatile
    private var physicsState = VehiclePhysicsState(
        x = 0f,
        y = world.getTerrainHeight(0f, 28f),
        z = 28f,
        fuelLiters = VehicleCatalog.byId("urban_pulse_hatch").fuelCapacityLiters
    )

    @Volatile
    private var envState = EnvironmentState()

    @Volatile
    private var activeEventSession: ActiveEventSession? = null

    @Volatile
    private var userEditedSettingsBeforeLoad = false

    @Volatile
    private var lastSafeRoadX: Float = 0f

    @Volatile
    private var lastSafeRoadZ: Float = 28f

    @Volatile
    private var lastSafeRoadYawRad: Float = 0f

    @Volatile
    private var crashCooldownSec: Float = 0f

    init {
        soundEngine.start()
        viewModelScope.launch {
            val hasSave = saveRepo.hasExistingSave()
            if (hasSave) {
                when (val res = saveRepo.loadGame()) {
                    is LoadSaveResult.Loaded -> applyLoadedSave(res.payload, null)
                    is LoadSaveResult.CorruptedRecovered -> applyLoadedSave(res.fallback, res.reason)
                    LoadSaveResult.Empty -> {}
                }
            } else {
                _uiState.update { it.copy(hasSavedGame = false) }
            }
        }
    }

    private fun applyLoadedSave(payload: SaveGamePayload, corruptionMsg: String?) {
        val selectedRecord = payload.ownedVehicles.firstOrNull { it.vehicleId == payload.selectedVehicleId }
            ?: payload.ownedVehicles.first()
        physicsState = VehiclePhysicsState(
            x = payload.playerX,
            y = world.getTerrainHeight(payload.playerX, payload.playerZ),
            z = payload.playerZ,
            yawRad = payload.playerYawRad,
            fuelLiters = selectedRecord.fuelLiters,
            tireWear = selectedRecord.tireWear,
            damage = VehicleDamageState(
                engineHealth = selectedRecord.engineCondition,
                front = (1f - selectedRecord.bodyCondition).coerceIn(0f, 1f)
            )
        )
        resetVehicleToNearestRoad()
        crashCooldownSec = 0f
        lastSafeRoadX = physicsState.x
        lastSafeRoadZ = physicsState.z
        lastSafeRoadYawRad = physicsState.yawRad
        val dayHour = payload.timeOfDayHours.takeIf { it in 10.0f..16.0f } ?: 14.0f
        envState = EnvironmentState(
            timeOfDayHours = dayHour,
            autoTimeCycle = false,
            weather = WeatherType.CLEAR,
            targetWeather = WeatherType.CLEAR,
            weatherTransition = 1f,
            autoWeather = false,
            roadWetness = 0f,
            lightningFlash = 0f,
            wiperPhase = 0f
        )
        val normalizedPayload = MissionManager.normalize(payload)
        _uiState.update { current ->
            val resolvedSave = if (userEditedSettingsBeforeLoad) {
                normalizedPayload.copy(settings = current.saveData.settings)
            } else normalizedPayload
            current.copy(
                hasSavedGame = true,
                saveCorruptedMessage = corruptionMsg,
                saveData = resolvedSave,
                physics = physicsState,
                environment = envState,
                currentRegion = world.regionAt(resolvedSave.playerX, resolvedSave.playerZ),
                garagePreviewVehicleId = resolvedSave.selectedVehicleId
            )
        }
    }

    fun updateControlInput(
        throttle: Float? = null,
        brake: Float? = null,
        steer: Float? = null,
        handbrake: Boolean? = null
    ) {
        val prev = currentInput
        currentInput = prev.copy(
            throttle = throttle ?: prev.throttle,
            brake = brake ?: prev.brake,
            steer = steer ?: prev.steer,
            handbrake = handbrake ?: prev.handbrake
        )
    }

    /** Called every frame by OpenGL GLSurfaceView thread. */
    fun onGlFrameTick(dtSec: Float): RenderSceneSnapshot {
        val ui = _uiState.value
        val save = ui.saveData
        val settings = save.settings
        val activeRecord = save.ownedVehicles.firstOrNull { it.vehicleId == save.selectedVehicleId }
            ?: save.ownedVehicles.first()
        val isGarage = ui.screen == AppScreen.GARAGE
        val shownVehicleId = if (isGarage) ui.garagePreviewVehicleId else activeRecord.vehicleId
        val ownedPreviewRec = save.ownedVehicles.firstOrNull { it.vehicleId == shownVehicleId }
        val spec = VehicleCatalog.byId(shownVehicleId)
        val shownCustomization = ownedPreviewRec?.customization ?: VehicleCustomization(paintColorHex = spec.defaultColorHex)
        val stats = VehicleCatalog.computeEffectiveStats(spec, activeRecord.upgrades, activeRecord.customization)

        val renderViewportVisible = ui.screen == AppScreen.MAIN_MENU ||
            ui.screen == AppScreen.DRIVING ||
            ui.screen == AppScreen.GARAGE
        val isPlaying = ui.screen == AppScreen.DRIVING && !ui.isPaused && !ui.serviceModalOpen
        val isMenuBackdrop = ui.screen == AppScreen.MAIN_MENU
        if (isMenuBackdrop) {
            envState = envController.update(envState, dtSec * 0.45f)
            trafficSystem.update(dtSec, physicsState.x, physicsState.z, envState.timeOfDayHours)
        } else if (isPlaying) {
            envState = envController.update(envState, dtSec)
            trafficSystem.update(dtSec, physicsState.x, physicsState.z, envState.timeOfDayHours)

            if (ui.onFootMode) {
                // On-foot walking controls
                val walkSpeed = 5.5f
                val turnSpeed = 2.4f
                val ny = MathUtils.normalizeAngleRad(ui.footYawRad + currentInput.steer * turnSpeed * dtSec)
                val move = (currentInput.throttle - currentInput.brake) * walkSpeed * dtSec
                val nx = (ui.footX + sin(ny) * move).coerceIn(-940f, 1400f)
                val nz = (ui.footZ + cos(ny) * move).coerceIn(-1400f, 1400f)
                _uiState.update { it.copy(footX = nx, footZ = nz, footYawRad = ny) }
            } else {
                val aiBoxes = activeEventSession?.aiRacers?.map { Triple(it.x, it.z, 2.2f) }.orEmpty()
                val trafficBoxes = trafficSystem.collisionBoxesNear(physicsState.x, physicsState.z)
                val obstacles = aiBoxes + trafficBoxes

                val activeEvt = activeEventSession
                if (crashCooldownSec > 0f) {
                    crashCooldownSec = (crashCooldownSec - dtSec).coerceAtLeast(0f)
                    physicsState = physicsState.copy(
                        vx = 0f,
                        vz = 0f,
                        speedMs = 0f,
                        speedKmh = 0f,
                        yawRate = 0f,
                        lastImpactIntensity = 0f
                    )
                    if (crashCooldownSec <= 0f) {
                        physicsState = physicsState.copy(
                            x = lastSafeRoadX,
                            y = world.getTerrainHeight(lastSafeRoadX, lastSafeRoadZ) + 0.35f,
                            z = lastSafeRoadZ,
                            yawRad = lastSafeRoadYawRad,
                            vx = 0f,
                            vy = 0f,
                            vz = 0f,
                            yawRate = 0f,
                            speedMs = 0f,
                            speedKmh = 0f,
                            currentGear = 1,
                            lastImpactIntensity = 0f,
                            crashed = false
                        )
                        lastUiSyncTimeMs = 0L
                    }
                } else {
                    val effectiveInput = if (activeEvt != null && activeEvt.countdownSec > 0f) {
                        currentInput.copy(throttle = 0f, brake = 1f)
                    } else currentInput

                    val prevGear = physicsState.currentGear
                    val prevCrashed = physicsState.crashed
                    physicsState = physicsEngine.step(
                        state = physicsState,
                        spec = spec,
                        stats = stats,
                        input = effectiveInput,
                        drivingMode = settings.drivingMode,
                        transmissionMode = settings.transmissionMode,
                        absEnabled = settings.absEnabled,
                        tcsEnabled = settings.tcsEnabled,
                        escEnabled = settings.escEnabled,
                        weatherGripMult = 1.0f,
                        roadWetness = 0f,
                        opponentBoxes = obstacles,
                        dt = dtSec,
                        steeringAssistance = settings.steeringAssistance
                    )

                    if (physicsState.crashed && !prevCrashed) {
                        crashCooldownSec = 1.9f
                        soundEngine.triggerCollision(1.0f)
                        onVehicleHardCrash()
                        lastUiSyncTimeMs = 0L
                    } else if (physicsState.lastImpactIntensity > 0.05f) {
                        soundEngine.triggerCollision(physicsState.lastImpactIntensity)
                    }
                    if (!physicsState.crashed) {
                        recordSafeRoadPointIfValid()
                    }
                    if (physicsState.currentGear != prevGear && physicsState.currentGear > 0) {
                        soundEngine.triggerGearShift()
                    }
                }

                // Update active race/mission session
                if (activeEvt != null && !activeEvt.finished) {
                    val prevSecCeil = if (activeEvt.countdownSec > 0f) ceil(activeEvt.countdownSec).toInt() else 0
                    val bestPrev = save.personalBestTimesSec[activeEvt.event.id]
                    val nextEvt = raceEngine.updateSession(
                        activeEvt,
                        physicsState,
                        currentInput.throttle > 0.1f,
                        bestPrev,
                        dtSec
                    )
                    val nextSecCeil = if (nextEvt.countdownSec > 0f) ceil(nextEvt.countdownSec).toInt() else 0
                    if (prevSecCeil > 0 && nextSecCeil != prevSecCeil) {
                        soundEngine.triggerUiSound(if (nextSecCeil <= 0) UiSfx.RACE_GO else UiSfx.COUNTDOWN_TICK)
                    }
                    activeEventSession = nextEvt
                    if (nextEvt.finished) {
                        onEventFinished(nextEvt)
                    }
                }
            }
        }

        soundEngine.telemetry = AudioTelemetry(
            rpm = physicsState.rpm,
            redlineRpm = spec.redlineRpm,
            throttle = currentInput.throttle,
            speedKmh = physicsState.speedKmh,
            tireSlip = maxOf(physicsState.wheelSpin, physicsState.lateralSlip),
            surface = physicsState.currentSurface,
            rainIntensity = 0f,
            braking = physicsState.isBraking,
            profile = spec.audioProfile,
            masterVolume = settings.masterVolume,
            engineVolume = settings.engineVolume,
            sfxVolume = settings.sfxVolume,
            environmentVolume = settings.environmentVolume,
            uiAudioEnabled = settings.uiAudioEnabled,
            isDriving = isPlaying && !ui.onFootMode,
            hornActive = ui.hornActive,
            indicatorActive = ui.leftIndicatorOn || ui.rightIndicatorOn
        )

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastUiSyncTimeMs >= 65L) {
            lastUiSyncTimeMs = nowMs
            syncStateToCompose(dtSec)
        }
        if (isPlaying && nowMs - lastAutosaveTimeMs >= 15_000L) {
            lastAutosaveTimeMs = nowMs
            triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
        }

        val cp = activeEventSession?.let { sess ->
            sess.event.checkpoints.getOrNull(sess.checkpointIndex)
        } ?: ui.activeRoute?.waypoints?.lastOrNull()

        return RenderSceneSnapshot(
            player = physicsState,
            spec = spec,
            customization = shownCustomization,
            cameraMode = when (ui.screen) {
                AppScreen.GARAGE, AppScreen.MAIN_MENU -> CameraMode.GARAGE_ORBIT
                else -> ui.cameraMode
            },
            headlightsOn = ui.headlightsOn,
            highBeamsOn = ui.highBeamsOn,
            leftIndicatorOn = ui.leftIndicatorOn,
            rightIndicatorOn = ui.rightIndicatorOn,
            onFootMode = ui.onFootMode,
            footX = ui.footX,
            footZ = ui.footZ,
            footYawRad = ui.footYawRad,
            environment = envState,
            settings = settings,
            traffic = trafficSystem.vehicles.toList(),
            aiRacers = activeEventSession?.aiRacers.orEmpty(),
            nextCheckpoint = cp,
            garageOrbitYaw = ui.garageOrbitYaw,
            garageOrbitPitch = ui.garageOrbitPitch,
            garageOrbitDist = ui.garageOrbitDist,
            garageCameraPreset = ui.garageCameraPreset,
            garageTurntableSpinning = ui.garageTurntableSpinning,
            garageCustomizeCloseUp = isGarage && ui.garageTab == GarageTab.CUSTOMIZE,
            garageRetryNonce = ui.garageRetryNonce,
            isInGarageShowroom = isGarage,
            isInMainMenuBackdrop = ui.screen == AppScreen.MAIN_MENU,
            renderViewportVisible = renderViewportVisible,
            isCrashed = crashCooldownSec > 0f || physicsState.crashed,
            crashTimerSec = crashCooldownSec
        )
    }

    private fun recordSafeRoadPointIfValid() {
        val contact = world.getRoadContact(physicsState.x, physicsState.z, false)
        val seg = contact.nearestRoadSegment ?: return
        if (!contact.isOnRoad || contact.isNearEdge || contact.distToEdgeMeters < 1.6f) return
        val a = world.nodes[seg.fromId] ?: return
        val b = world.nodes[seg.toId] ?: return
        val (_, t) = MathUtils.distanceToSegmentXZ(physicsState.x, physicsState.z, a.x, a.z, b.x, b.z)
        val dx = b.x - a.x
        val dz = b.z - a.z
        val len = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
        val ux = dx / len
        val uz = dz / len
        val fx = sin(physicsState.yawRad)
        val fz = cos(physicsState.yawRad)
        val dot = fx * ux + fz * uz
        lastSafeRoadX = a.x + dx * t.coerceIn(0.08f, 0.92f)
        lastSafeRoadZ = a.z + dz * t.coerceIn(0.08f, 0.92f)
        lastSafeRoadYawRad = if (dot >= 0f) {
            MathUtils.headingFromVector(ux, uz)
        } else {
            MathUtils.headingFromVector(-ux, -uz)
        }
    }

    private fun onVehicleHardCrash() {
        _uiState.update { state ->
            val (nextSave, missionReset) = MissionManager.onVehicleCrash(state.saveData)
            state.copy(
                saveData = nextSave,
                physics = physicsState,
                isCrashed = true,
                crashTimerSec = crashCooldownSec,
                toastBanner = if (missionReset) {
                    "Crash! Clean-drive mission progress reset."
                } else state.toastBanner
            )
        }
    }

    private fun syncStateToCompose(dtSec: Float) {
        val region = world.regionAt(physicsState.x, physicsState.z)
        val nearby = world.landmarks.firstOrNull {
            MathUtils.distXZ(physicsState.x, physicsState.z, it.x, it.z) <= it.radius
        }
        _uiState.update { state ->
            var save = state.saveData
            val newDiscoveredRegions = if (!save.discoveredRegions.contains(region.name)) {
                save = save.copy(
                    discoveredRegions = save.discoveredRegions + region.name,
                    totalXp = save.totalXp + 120
                )
                save.discoveredRegions
            } else save.discoveredRegions

            val newDiscoveredLandmarks = if (nearby != null && !save.discoveredLandmarks.contains(nearby.id)) {
                save = save.copy(discoveredLandmarks = save.discoveredLandmarks + nearby.id)
                save.discoveredLandmarks
            } else save.discoveredLandmarks

            // Update stats & achievements
            val oldStats = save.stats
            val topSpeed = maxOf(oldStats.highestSpeedKmh, physicsState.speedKmh)
            val updatedStats = oldStats.copy(
                totalDistanceMeters = oldStats.totalDistanceMeters + (physicsState.speedMs * dtSec),
                totalDrivingTimeSec = oldStats.totalDrivingTimeSec + dtSec,
                highestSpeedKmh = topSpeed
            )
            save = save.copy(
                discoveredRegions = newDiscoveredRegions,
                discoveredLandmarks = newDiscoveredLandmarks,
                stats = updatedStats
            )
            save = checkAndAwardAchievements(save)

            var newlyCompletedMission: MissionDef? = null
            if (state.screen == AppScreen.DRIVING && !state.isPaused && !state.onFootMode) {
                val (missionSave, completed) = MissionManager.updateDriveProgress(
                    rawSave = save,
                    speedMs = physicsState.speedMs,
                    speedKmh = physicsState.speedKmh,
                    isDrifting = physicsState.isDrifting,
                    driftAngleDeg = physicsState.driftAngleDeg,
                    currentRegion = region,
                    dt = dtSec
                )
                save = missionSave
                newlyCompletedMission = completed
            }
            if (newlyCompletedMission != null) {
                soundEngine.triggerUiSound(UiSfx.ACHIEVEMENT)
            }

            // Clear GPS route when arrived within 28m
            val route = state.activeRoute?.let { r ->
                val dest = r.waypoints.lastOrNull()
                if (dest != null && MathUtils.distXZ(physicsState.x, physicsState.z, dest.first, dest.second) < 28f) null else r
            }

            state.copy(
                saveData = save,
                physics = physicsState,
                environment = envState,
                currentRegion = region,
                nearbyLandmark = nearby,
                activeRoute = route,
                activeEvent = activeEventSession,
                currentSpeedKmh = physicsState.speedKmh,
                isCrashed = crashCooldownSec > 0f || physicsState.crashed,
                crashTimerSec = crashCooldownSec,
                missionCompleteBanner = newlyCompletedMission ?: state.missionCompleteBanner,
                toastBanner = if (newlyCompletedMission != null) {
                    "Mission Complete: ${newlyCompletedMission.title}! Claim your prize in Career."
                } else state.toastBanner
            )
        }
    }

    private fun onEventFinished(session: ActiveEventSession) {
        _uiState.update { state ->
            var save = state.saveData
            val ev = session.event
            val prevLevel = save.playerLevel
            var coinsEarned = if (session.won) ev.rewardCoins else (ev.rewardCoins * 0.2f).toInt()
            var xpEarned = if (session.won) ev.rewardXp else (ev.rewardXp * 0.25f).toInt()

            val newStats = save.stats.copy(
                totalWins = save.stats.totalWins + if (session.won) 1 else 0,
                totalLosses = save.stats.totalLosses + if (!session.won) 1 else 0,
                totalCoinsEarned = save.stats.totalCoinsEarned + coinsEarned,
                bestDriftScore = maxOf(save.stats.bestDriftScore, session.driftScore),
                drivingSkillRating = (save.stats.drivingSkillRating + if (session.won) 18 else 3).coerceAtMost(999)
            )
            val newBestMap = save.personalBestTimesSec.toMutableMap()
            if (session.won && session.personalBestBeat) {
                newBestMap[ev.id] = session.elapsedSec
            }
            val newCompleted = if (session.won) save.completedEventIds + ev.id else save.completedEventIds

            val tx = CoinTransaction(
                id = "tx_${System.currentTimeMillis()}",
                title = "${ev.title} (${if (session.won) "Victory" else "Finish"})",
                amount = coinsEarned,
                balanceAfter = save.coins + coinsEarned
            )

            val totalXp = save.totalXp + xpEarned
            val (newLevel, _) = ProgressionRules.calculateLevelFromTotalXp(totalXp)
            val banner = if (newLevel > prevLevel) {
                LevelUpBanner(prevLevel, newLevel, xpEarned, ProgressionRules.unlocksForLevel(newLevel))
            } else null

            save = save.copy(
                coins = save.coins + coinsEarned,
                totalXp = totalXp,
                playerLevel = newLevel,
                completedEventIds = newCompleted,
                personalBestTimesSec = newBestMap,
                stats = newStats,
                transactions = (listOf(tx) + save.transactions).take(40)
            )
            save = checkAndAwardAchievements(save)
            var completedRaceMission: MissionDef? = null
            if (session.won) {
                val (mSave, mDone) = MissionManager.onRaceWon(save)
                save = mSave
                completedRaceMission = mDone
                if (mDone != null) soundEngine.triggerUiSound(UiSfx.ACHIEVEMENT)
            }

            if (banner != null) soundEngine.triggerUiSound(UiSfx.LEVEL_UP)

            state.copy(
                saveData = save,
                activeEvent = session,
                levelUpBanner = banner ?: state.levelUpBanner,
                missionCompleteBanner = completedRaceMission ?: state.missionCompleteBanner
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    private fun checkAndAwardAchievements(input: SaveGamePayload): SaveGamePayload {
        var save = input
        fun grant(a: AchievementId) {
            if (!save.unlockedAchievements.contains(a.name)) {
                val tx = CoinTransaction("ach_${a.name}", "Achievement: ${a.title}", a.rewardCoins, save.coins + a.rewardCoins)
                val newXp = save.totalXp + a.rewardXp
                val (lvl, _) = ProgressionRules.calculateLevelFromTotalXp(newXp)
                save = save.copy(
                    unlockedAchievements = save.unlockedAchievements + a.name,
                    coins = save.coins + a.rewardCoins,
                    totalXp = newXp,
                    playerLevel = lvl,
                    transactions = (listOf(tx) + save.transactions).take(40)
                )
                soundEngine.triggerUiSound(UiSfx.ACHIEVEMENT)
            }
        }
        if (save.stats.totalWins + save.stats.totalLosses >= 1) grant(AchievementId.FIRST_RACE)
        if (save.stats.totalWins >= 1) grant(AchievementId.FIRST_VICTORY)
        if (save.stats.highestSpeedKmh >= 260f) grant(AchievementId.SPEED_DEMON)
        if (save.stats.bestDriftScore >= 3000) grant(AchievementId.PERFECT_DRIFT)
        if (save.stats.totalDistanceMeters >= 25_000f) grant(AchievementId.LONG_DISTANCE)
        if (save.discoveredRegions.size >= RegionId.entries.size) grant(AchievementId.EXPLORER)
        if (save.completedEventIds.contains("ev_champ_apex")) grant(AchievementId.CHAMPIONSHIP_WINNER)
        if (save.ownedVehicles.size >= 4) grant(AchievementId.VEHICLE_COLLECTOR)
        return save
    }

    // Navigation & Game Flow Actions
    fun playClickSfx() = soundEngine.triggerUiSound(UiSfx.CLICK)

    private fun clearCrashBeforeDrive() {
        if (crashCooldownSec > 0f || physicsState.crashed) {
            crashCooldownSec = 0f
            physicsState = physicsState.copy(
                x = lastSafeRoadX,
                y = world.getTerrainHeight(lastSafeRoadX, lastSafeRoadZ) + 0.35f,
                z = lastSafeRoadZ,
                yawRad = lastSafeRoadYawRad,
                vx = 0f,
                vy = 0f,
                vz = 0f,
                speedMs = 0f,
                speedKmh = 0f,
                currentGear = 1,
                crashed = false
            )
        }
    }

    fun continueGame() {
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        clearCrashBeforeDrive()
        _uiState.update {
            it.copy(
                screen = AppScreen.DRIVING,
                isPaused = false,
                isCrashed = false,
                crashTimerSec = 0f,
                physics = physicsState
            )
        }
    }

    fun startFreeRoam() {
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        clearCrashBeforeDrive()
        activeEventSession = null
        _uiState.update {
            it.copy(
                screen = AppScreen.DRIVING,
                isPaused = false,
                isCrashed = false,
                crashTimerSec = 0f,
                physics = physicsState,
                activeEvent = null
            )
        }
    }

    fun requestNewGame() {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { it.copy(confirmNewGameOpen = true) }
    }

    fun confirmNewGame() {
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        viewModelScope.launch {
            saveRepo.resetAllSaves()
            val fresh = SaveGamePayload()
            applyLoadedSave(fresh, null)
            activeEventSession = null
            _uiState.update {
                it.copy(
                    confirmNewGameOpen = false,
                    hasSavedGame = true,
                    screen = AppScreen.DRIVING,
                    isPaused = false,
                    activeEvent = null,
                    activeRoute = null,
                    toastBanner = "New career started!"
                )
            }
            saveRepo.saveGame(fresh, SaveRepository.SLOT_AUTOSAVE)
        }
    }

    fun dismissNewGameDialog() {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { it.copy(confirmNewGameOpen = false) }
    }

    fun navigateTo(
        screen: AppScreen,
        garageTab: GarageTab = GarageTab.MY_GARAGE,
        careerTab: CareerEventsTab = CareerEventsTab.RACING_EVENTS,
        profileTab: ProfileEconomyTab = ProfileEconomyTab.OVERVIEW
    ) {
        soundEngine.triggerUiSound(UiSfx.NAVIGATE)
        _uiState.update { state ->
            val nextPreview = when {
                screen == AppScreen.GARAGE && garageTab == GarageTab.DEALERSHIP -> {
                    val firstUnowned = VehicleCatalog.allVehicles.firstOrNull { spec ->
                        state.saveData.ownedVehicles.none { o -> o.vehicleId == spec.id }
                    }
                    firstUnowned?.id ?: state.saveData.selectedVehicleId
                }
                screen == AppScreen.GARAGE -> state.saveData.selectedVehicleId
                else -> state.garagePreviewVehicleId
            }
            state.copy(
                screen = screen,
                garageTab = garageTab,
                careerEventsTab = careerTab,
                profileEconomyTab = profileTab,
                garagePreviewVehicleId = nextPreview,
                garageAssetError = null,
                isPaused = false
            )
        }
    }

    fun setGarageTab(tab: GarageTab) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { state ->
            val preview = if (tab == GarageTab.CUSTOMIZE || tab == GarageTab.UPGRADES || tab == GarageTab.MY_GARAGE) {
                state.saveData.selectedVehicleId
            } else state.garagePreviewVehicleId
            state.copy(garageTab = tab, garagePreviewVehicleId = preview)
        }
    }

    fun setCareerEventsTab(tab: CareerEventsTab) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { it.copy(careerEventsTab = tab) }
    }

    fun setProfileEconomyTab(tab: ProfileEconomyTab) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { it.copy(profileEconomyTab = tab) }
    }

    fun cycleHudLayoutMode() {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        val modes = HudLayoutMode.entries
        updateSettings { it.copy(hudLayoutMode = modes[(modes.indexOf(it.hudLayoutMode) + 1) % modes.size]) }
    }

    fun togglePause() {
        soundEngine.triggerUiSound(UiSfx.NAVIGATE)
        _uiState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun cycleCamera() {
        val modes = listOf(
            CameraMode.CHASE,
            CameraMode.CLOSE_CHASE,
            CameraMode.COCKPIT,
            CameraMode.HOOD,
            CameraMode.BUMPER,
            CameraMode.CINEMATIC
        )
        _uiState.update {
            val next = modes[(modes.indexOf(it.cameraMode) + 1) % modes.size]
            it.copy(cameraMode = next)
        }
    }

    fun toggleHeadlights() {
        _uiState.update {
            when {
                !it.headlightsOn -> it.copy(headlightsOn = true, highBeamsOn = false)
                !it.highBeamsOn -> it.copy(highBeamsOn = true)
                else -> it.copy(headlightsOn = false, highBeamsOn = false)
            }
        }
    }

    fun toggleLeftIndicator() = _uiState.update { it.copy(leftIndicatorOn = !it.leftIndicatorOn, rightIndicatorOn = false) }
    fun toggleRightIndicator() = _uiState.update { it.copy(rightIndicatorOn = !it.rightIndicatorOn, leftIndicatorOn = false) }
    fun setHorn(active: Boolean) = _uiState.update { it.copy(hornActive = active) }

    fun toggleEnterExitVehicle() {
        _uiState.update { s ->
            if (!s.onFootMode) {
                val fx = sin(physicsState.yawRad)
                val fz = cos(physicsState.yawRad)
                s.copy(
                    onFootMode = true,
                    footX = physicsState.x - cos(physicsState.yawRad) * 2.2f,
                    footZ = physicsState.z + sin(physicsState.yawRad) * 2.2f,
                    footYawRad = physicsState.yawRad,
                    toastBanner = "Exited vehicle on foot (press E near car to re-enter)"
                )
            } else {
                val dist = MathUtils.distXZ(s.footX, s.footZ, physicsState.x, physicsState.z)
                if (dist < 12f) {
                    s.copy(onFootMode = false, toastBanner = "Entered ${VehicleCatalog.byId(s.saveData.selectedVehicleId).name}")
                } else {
                    s.copy(toastBanner = "Walk closer to your vehicle to enter!")
                }
            }
        }
    }

    fun resetVehicleToNearestRoad() {
        val seg = world.getRoadInfoAt(physicsState.x, physicsState.z) ?: world.segments.firstOrNull()
        if (seg != null) {
            val a = world.nodes[seg.fromId]
            val b = world.nodes[seg.toId]
            if (a != null && b != null) {
                val dx = b.x - a.x
                val dz = b.z - a.z
                val len = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
                val nx = dx / len
                val nz = dz / len
                val headingRad = kotlin.math.atan2(nx, nz)
                val midX = (a.x + b.x) * 0.5f
                val midZ = (a.z + b.z) * 0.5f

                crashCooldownSec = 0f
                physicsState = physicsState.copy(
                    x = midX + nz * 1.8f,
                    y = world.getTerrainHeight(midX, midZ) + 0.35f,
                    z = midZ - nx * 1.8f,
                    yawRad = headingRad,
                    vx = 0f,
                    vy = 0f,
                    vz = 0f,
                    speedMs = 0f,
                    speedKmh = 0f,
                    currentGear = 1,
                    crashed = false
                )
                lastSafeRoadX = physicsState.x
                lastSafeRoadZ = physicsState.z
                lastSafeRoadYawRad = headingRad
                _uiState.update {
                    it.copy(
                        physics = physicsState,
                        isCrashed = false,
                        crashTimerSec = 0f,
                        toastBanner = "Vehicle spawned on road center & aligned"
                    )
                }
                return
            }
        }
        val node = world.nearestNode(physicsState.x, physicsState.z)
        crashCooldownSec = 0f
        physicsState = physicsState.copy(
            x = node.x,
            y = world.getTerrainHeight(node.x, node.z) + 0.35f,
            z = node.z,
            yawRad = 0f,
            vx = 0f,
            vy = 0f,
            vz = 0f,
            speedMs = 0f,
            speedKmh = 0f,
            currentGear = 1,
            crashed = false
        )
        lastSafeRoadX = physicsState.x
        lastSafeRoadZ = physicsState.z
        lastSafeRoadYawRad = 0f
        _uiState.update {
            it.copy(
                physics = physicsState,
                isCrashed = false,
                crashTimerSec = 0f,
                toastBanner = "Vehicle recovered to road center"
            )
        }
    }

    fun cycleDrivingMode() {
        val modes = DrivingMode.entries
        updateSettings { it.copy(drivingMode = modes[(modes.indexOf(it.drivingMode) + 1) % modes.size]) }
    }

    fun toggleTransmissionMode() {
        updateSettings {
            it.copy(
                transmissionMode = if (it.transmissionMode == TransmissionMode.AUTOMATIC)
                    TransmissionMode.MANUAL else TransmissionMode.AUTOMATIC
            )
        }
    }

    fun shiftUp() {
        val maxGear = VehicleCatalog.byId(_uiState.value.saveData.selectedVehicleId).gearRatios.size
        if (physicsState.currentGear < maxGear) {
            physicsState = physicsState.copy(currentGear = physicsState.currentGear + 1)
            soundEngine.triggerGearShift()
        }
    }

    fun shiftDown() {
        if (physicsState.currentGear > -1) {
            physicsState = physicsState.copy(currentGear = physicsState.currentGear - 1)
            soundEngine.triggerGearShift()
        }
    }

    fun toggleAbs() = updateSettings { it.copy(absEnabled = !it.absEnabled) }
    fun toggleTcs() = updateSettings { it.copy(tcsEnabled = !it.tcsEnabled) }
    fun toggleEsc() = updateSettings { it.copy(escEnabled = !it.escEnabled) }

    fun setWeather(weather: WeatherType) {
        envState = envState.copy(
            weather = WeatherType.CLEAR,
            targetWeather = WeatherType.CLEAR,
            weatherTransition = 1f,
            autoWeather = false,
            roadWetness = 0f
        )
        _uiState.update { it.copy(environment = envState) }
    }

    fun setTimeOfDay(hours: Float) {
        envState = envState.copy(timeOfDayHours = hours.coerceIn(10.0f, 16.0f))
        _uiState.update { it.copy(environment = envState) }
    }

    fun toggleAutoWeather() {
        envState = envState.copy(autoWeather = false, weather = WeatherType.CLEAR, targetWeather = WeatherType.CLEAR)
        _uiState.update { it.copy(environment = envState) }
    }

    fun toggleAutoTime() {
        envState = envState.copy(autoTimeCycle = false, timeOfDayHours = envState.timeOfDayHours.coerceIn(10.0f, 16.0f))
        _uiState.update { it.copy(environment = envState) }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        userEditedSettingsBeforeLoad = true
        _uiState.update { state ->
            val updated = transform(state.saveData.settings)
            state.copy(saveData = state.saveData.copy(settings = updated))
        }
    }

    fun applyGraphicsPreset(preset: GraphicsPreset) {
        updateSettings {
            it.copy(
                graphicsPreset = preset,
                resolutionScale = preset.resolutionScale,
                shadowsEnabled = preset.enableShadows,
                reflectionsEnabled = preset.enableReflections,
                motionBlurEnabled = preset.enableMotionBlur,
                antiAliasingEnabled = preset.enableAntiAliasing
            )
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        updateSettings { it.copy(themeMode = mode) }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun setShowroomEnvironment(env: ShowroomEnvironment) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        updateSettings { it.copy(showroomEnvironment = env) }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun previewGarageVehicle(vehicleId: String) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update {
            it.copy(
                garagePreviewVehicleId = vehicleId,
                garageAssetError = null
            )
        }
    }

    fun stepGarageVehicle(delta: Int, filteredList: List<VehicleSpec>) {
        if (filteredList.isEmpty()) return
        val curId = _uiState.value.garagePreviewVehicleId
        val idx = filteredList.indexOfFirst { it.id == curId }.let { if (it < 0) 0 else it }
        val nextIdx = ((idx + delta) % filteredList.size + filteredList.size) % filteredList.size
        previewGarageVehicle(filteredList[nextIdx].id)
    }

    fun setGarageCategoryFilter(category: VehicleCategory?) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { state ->
            val filtered = VehicleCatalog.allVehicles.filter { category == null || it.category == category }
            val nextPreview = if (filtered.any { it.id == state.garagePreviewVehicleId }) {
                state.garagePreviewVehicleId
            } else {
                filtered.firstOrNull()?.id ?: state.garagePreviewVehicleId
            }
            state.copy(garageCategoryFilter = category, garagePreviewVehicleId = nextPreview)
        }
    }

    fun setGarageCameraPreset(preset: GarageCameraPreset) {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update {
            it.copy(
                garageCameraPreset = preset,
                garageOrbitYaw = preset.yawRad,
                garageOrbitPitch = preset.pitchRad,
                garageOrbitDist = preset.distMultiplier
            )
        }
    }

    fun toggleGarageTurntableSpin() {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { it.copy(garageTurntableSpinning = !it.garageTurntableSpinning) }
    }

    fun zoomGarageCamera(scaleDelta: Float) {
        _uiState.update {
            it.copy(garageOrbitDist = (it.garageOrbitDist + scaleDelta).coerceIn(0.42f, 1.75f))
        }
    }

    fun reportGarageAssetStatus(loading: Boolean, error: String?) {
        val prev = _uiState.value
        if (prev.garageAssetLoading != loading || prev.garageAssetError != error) {
            _uiState.update { it.copy(garageAssetLoading = loading, garageAssetError = error) }
        }
    }

    fun retryGarageAssetLoad() {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update {
            it.copy(garageAssetError = null, garageAssetLoading = true, garageRetryNonce = it.garageRetryNonce + 1)
        }
    }

    fun orbitGarageCamera(deltaYaw: Float, deltaPitch: Float, zoomDelta: Float = 0f) {
        _uiState.update {
            it.copy(
                garageOrbitYaw = it.garageOrbitYaw + deltaYaw,
                garageOrbitPitch = (it.garageOrbitPitch + deltaPitch).coerceIn(0.04f, 0.98f),
                garageOrbitDist = (it.garageOrbitDist + zoomDelta * 0.14f).coerceIn(0.42f, 1.75f)
            )
        }
    }

    // GPS Navigation & Fast Travel
    fun setGpsDestination(x: Float, z: Float, name: String) {
        val route = world.calculateRoute(physicsState.x, physicsState.z, x, z, name)
        _uiState.update { it.copy(activeRoute = route, toastBanner = "GPS Route set to $name") }
    }

    fun clearGpsRoute() = _uiState.update { it.copy(activeRoute = null) }

    fun fastTravelTo(landmark: WorldLandmark) {
        val unlocked = _uiState.value.saveData.playerLevel >= landmark.region.unlockLevel
        if (!unlocked) {
            showToast("Reach Level ${landmark.region.unlockLevel} to unlock ${landmark.region.displayName}.")
            return
        }
        crashCooldownSec = 0f
        physicsState = physicsState.copy(
            x = landmark.x,
            y = world.getTerrainHeight(landmark.x, landmark.z) + 0.35f,
            z = landmark.z,
            vx = 0f,
            vz = 0f,
            speedMs = 0f,
            speedKmh = 0f,
            crashed = false
        )
        lastSafeRoadX = landmark.x
        lastSafeRoadZ = landmark.z
        lastSafeRoadYawRad = physicsState.yawRad
        activeEventSession = null
        _uiState.update {
            it.copy(
                physics = physicsState,
                screen = AppScreen.DRIVING,
                activeEvent = null,
                isCrashed = false,
                crashTimerSec = 0f,
                currentRegion = landmark.region,
                toastBanner = "Fast-traveled to ${landmark.name}"
            )
        }
    }

    // Fuel & Service Station Actions
    fun openNearbyServiceStation() {
        val lm = _uiState.value.nearbyLandmark ?: return
        when (lm.type) {
            LandmarkType.GARAGE -> navigateTo(AppScreen.GARAGE)
            LandmarkType.FUEL_STATION, LandmarkType.REPAIR_SERVICE -> _uiState.update { it.copy(serviceModalOpen = true) }
            LandmarkType.RACE_HUB -> navigateTo(AppScreen.CAREER_EVENTS)
            else -> showToast("Discovered ${lm.name}!")
        }
    }

    fun closeServiceModal() = _uiState.update { it.copy(serviceModalOpen = false) }

    fun refuelFull() {
        val state = _uiState.value
        val spec = VehicleCatalog.byId(state.saveData.selectedVehicleId)
        val needed = (spec.fuelCapacityLiters - physicsState.fuelLiters).coerceAtLeast(0f)
        val cost = (needed * 18f).toInt().coerceAtLeast(50)
        if (needed < 0.5f) {
            showToast("Fuel tank is already full.")
            return
        }
        if (state.saveData.coins < cost) {
            showToast("Insufficient Drive Coins ($cost DC required).")
            return
        }
        physicsState = physicsState.copy(fuelLiters = spec.fuelCapacityLiters)
        deductCoins(cost, "Refuel (${spec.name})")
        showToast("Tank filled! -$cost DC")
    }

    fun repairVehicleFull() {
        val cost = physicsState.damage.repairCost().coerceAtLeast(150)
        if (physicsState.damage.overallCondition() >= 0.99f) {
            showToast("Vehicle is already in pristine condition.")
            return
        }
        if (_uiState.value.saveData.coins < cost) {
            showToast("Insufficient Drive Coins ($cost DC required).")
            return
        }
        physicsState = physicsState.copy(damage = VehicleDamageState())
        deductCoins(cost, "Full Body & Engine Repair")
        showToast("Vehicle repaired! -$cost DC")
    }

    fun replaceTires() {
        val cost = 650
        if (physicsState.tireWear >= 0.98f) {
            showToast("Tires are fresh.")
            return
        }
        if (_uiState.value.saveData.coins < cost) {
            showToast("Insufficient Drive Coins ($cost DC required).")
            return
        }
        physicsState = physicsState.copy(tireWear = 1.0f)
        deductCoins(cost, "Fresh Performance Tires")
        showToast("Tires replaced! -$cost DC")
    }

    // Garage, Dealership, Customization & Upgrades
    fun selectOwnedVehicle(vehicleId: String) {
        val record = _uiState.value.saveData.ownedVehicles.firstOrNull { it.vehicleId == vehicleId } ?: return
        physicsState = physicsState.copy(
            vx = 0f,
            vz = 0f,
            speedMs = 0f,
            speedKmh = 0f,
            fuelLiters = record.fuelLiters,
            tireWear = record.tireWear,
            damage = VehicleDamageState()
        )
        _uiState.update {
            it.copy(
                saveData = it.saveData.copy(selectedVehicleId = vehicleId),
                garagePreviewVehicleId = vehicleId,
                physics = physicsState,
                toastBanner = "Selected ${VehicleCatalog.byId(vehicleId).name}"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun buyVehicle(spec: VehicleSpec) {
        val save = _uiState.value.saveData
        if (save.ownedVehicles.any { it.vehicleId == spec.id }) {
            selectOwnedVehicle(spec.id)
            return
        }
        if (save.playerLevel < spec.unlockLevel) {
            showToast("Requires Level ${spec.unlockLevel} to unlock ${spec.name}.")
            return
        }
        if (save.coins < spec.price) {
            showToast("Insufficient Drive Coins (${spec.price} DC needed).")
            return
        }
        val newOwned = OwnedVehicleRecord(
            vehicleId = spec.id,
            customization = VehicleCustomization(paintColorHex = spec.defaultColorHex),
            fuelLiters = spec.fuelCapacityLiters
        )
        val tx = CoinTransaction("buy_${spec.id}", "Purchased ${spec.name}", -spec.price, save.coins - spec.price)
        val updatedSave = checkAndAwardAchievements(
            save.copy(
                coins = save.coins - spec.price,
                ownedVehicles = save.ownedVehicles + newOwned,
                selectedVehicleId = spec.id,
                transactions = (listOf(tx) + save.transactions).take(40)
            )
        )
        physicsState = physicsState.copy(fuelLiters = spec.fuelCapacityLiters, tireWear = 1f, damage = VehicleDamageState())
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        _uiState.update {
            it.copy(
                saveData = updatedSave,
                garagePreviewVehicleId = spec.id,
                physics = physicsState,
                toastBanner = "Purchased ${spec.name}!"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun sellVehicle(vehicleId: String) {
        val save = _uiState.value.saveData
        if (save.ownedVehicles.size <= 1) {
            showToast("Cannot sell your only vehicle!")
            return
        }
        val spec = VehicleCatalog.byId(vehicleId)
        val refund = (spec.price * 0.65f).toInt()
        val remaining = save.ownedVehicles.filterNot { it.vehicleId == vehicleId }
        val nextSelected = if (save.selectedVehicleId == vehicleId) remaining.first().vehicleId else save.selectedVehicleId
        val tx = CoinTransaction("sell_$vehicleId", "Sold ${spec.name}", refund, save.coins + refund)
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        _uiState.update {
            it.copy(
                saveData = save.copy(
                    coins = save.coins + refund,
                    ownedVehicles = remaining,
                    selectedVehicleId = nextSelected,
                    transactions = (listOf(tx) + save.transactions).take(40)
                ),
                toastBanner = "Sold ${spec.name} for +$refund DC"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun updateSelectedCustomization(transform: (VehicleCustomization) -> VehicleCustomization) {
        _uiState.update { state ->
            val save = state.saveData
            val updatedList = save.ownedVehicles.map { rec ->
                if (rec.vehicleId == save.selectedVehicleId) rec.copy(customization = transform(rec.customization)) else rec
            }
            state.copy(saveData = save.copy(ownedVehicles = updatedList))
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun purchaseCustomization(
        costCoins: Int,
        label: String,
        transform: (VehicleCustomization) -> VehicleCustomization
    ) {
        val save = _uiState.value.saveData
        if (costCoins > 0 && save.coins < costCoins) {
            showToast("Insufficient Drive Coins ($costCoins DC needed for $label).")
            return
        }
        val nextBalance = save.coins - costCoins
        val updatedList = save.ownedVehicles.map { rec ->
            if (rec.vehicleId == save.selectedVehicleId) rec.copy(customization = transform(rec.customization)) else rec
        }
        val nextTx = if (costCoins > 0) {
            (listOf(CoinTransaction("cust_${System.currentTimeMillis()}", "Custom: $label", -costCoins, nextBalance)) + save.transactions).take(40)
        } else save.transactions

        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        _uiState.update {
            it.copy(
                saveData = save.copy(
                    coins = nextBalance,
                    ownedVehicles = updatedList,
                    transactions = nextTx
                ),
                toastBanner = if (costCoins > 0) "Applied $label (-$costCoins DC)" else "Applied $label"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun purchaseUpgrade(slot: UpgradeSlot) {
        val save = _uiState.value.saveData
        val rec = save.ownedVehicles.firstOrNull { it.vehicleId == save.selectedVehicleId } ?: return
        val currentStage = rec.upgrades.stageOf(slot)
        if (currentStage >= 3) {
            showToast("${slot.displayName} is already maxed (Stage 3).")
            return
        }
        val cost = slot.costForNextStage(currentStage)
        if (save.coins < cost) {
            showToast("Need $cost DC to upgrade ${slot.displayName}.")
            return
        }
        val newUpgrades = rec.upgrades.withStage(slot, currentStage + 1)
        val entry = "${slot.displayName} Stage ${currentStage + 1}"
        val updatedList = save.ownedVehicles.map {
            if (it.vehicleId == rec.vehicleId) {
                it.copy(upgrades = newUpgrades, upgradeHistory = (listOf(entry) + it.upgradeHistory).take(25))
            } else it
        }
        val tx = CoinTransaction("upg_${slot.name}", "Upgrade: $entry", -cost, save.coins - cost)
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        _uiState.update {
            it.copy(
                saveData = save.copy(
                    coins = save.coins - cost,
                    ownedVehicles = updatedList,
                    transactions = (listOf(tx) + save.transactions).take(40)
                ),
                toastBanner = "Installed $entry!"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    // Racing & Career Events
    fun startEvent(event: RaceEventDef) {
        val save = _uiState.value.saveData
        if (save.playerLevel < event.requiredLevel) {
            showToast("Unlock at Level ${event.requiredLevel}.")
            return
        }
        if (event.entryFeeCoins > 0 && save.coins < event.entryFeeCoins) {
            showToast("Entry fee requires ${event.entryFeeCoins} DC.")
            return
        }
        if (event.entryFeeCoins > 0) {
            deductCoins(event.entryFeeCoins, "Entry Fee: ${event.title}")
        }
        val (session, startPos) = raceEngine.startSession(event)
        val nextCp = event.checkpoints.getOrNull(1) ?: startPos
        val yaw = MathUtils.headingFromVector(nextCp.first - startPos.first, nextCp.second - startPos.second)
        crashCooldownSec = 0f
        physicsState = physicsState.copy(
            x = startPos.first,
            y = world.getTerrainHeight(startPos.first, startPos.second) + 0.35f,
            z = startPos.second,
            yawRad = yaw,
            vx = 0f,
            vz = 0f,
            speedMs = 0f,
            speedKmh = 0f,
            currentGear = 1,
            crashed = false,
            damage = VehicleDamageState()
        )
        lastSafeRoadX = startPos.first
        lastSafeRoadZ = startPos.second
        lastSafeRoadYawRad = yaw
        activeEventSession = session
        _uiState.update {
            it.copy(
                screen = AppScreen.DRIVING,
                isPaused = false,
                onFootMode = false,
                isCrashed = false,
                crashTimerSec = 0f,
                physics = physicsState,
                activeEvent = session,
                activeRoute = null
            )
        }
    }

    fun restartActiveEvent() {
        val ev = activeEventSession?.event ?: return
        startEvent(ev)
    }

    fun exitActiveEvent() {
        activeEventSession = null
        _uiState.update { it.copy(activeEvent = null, isPaused = false) }
    }

    private fun currentLocalDateKey(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    fun startMission(missionId: String) {
        val current = _uiState.value.saveData
        val (updated, started) = MissionManager.startMission(current, missionId)
        if (!started) {
            showToast("Complete previous mission first to unlock this contract.")
            return
        }
        val mission = MissionCatalog.byId(missionId)
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        activeEventSession = null
        _uiState.update {
            it.copy(
                saveData = updated,
                screen = AppScreen.DRIVING,
                isPaused = false,
                onFootMode = false,
                activeEvent = null,
                missionCompleteBanner = null,
                toastBanner = "Mission Active: ${mission?.title.orEmpty()}"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun abandonActiveMission() {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update {
            it.copy(
                saveData = MissionManager.abandonActiveMission(it.saveData),
                toastBanner = "Active mission paused — resume anytime in Career."
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun claimMissionReward(missionId: String) {
        var claimedSummary: MissionRewardSummary? = null
        _uiState.update { state ->
            val (nextSave, summary, levelBanner) = MissionManager.claimReward(state.saveData, missionId)
            if (summary == null) {
                return@update state
            }
            claimedSummary = summary
            soundEngine.triggerUiSound(if (levelBanner != null) UiSfx.LEVEL_UP else UiSfx.CONFIRM)
            state.copy(
                saveData = nextSave,
                missionRewardModal = summary,
                levelUpBanner = levelBanner ?: state.levelUpBanner,
                missionCompleteBanner = null
            )
        }
        if (claimedSummary != null) {
            triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
        }
    }

    fun dismissMissionRewardModal() {
        soundEngine.triggerUiSound(UiSfx.CLICK)
        _uiState.update { it.copy(missionRewardModal = null) }
    }

    fun dismissMissionCompleteBanner() {
        _uiState.update { it.copy(missionCompleteBanner = null) }
    }

    fun claimDailyReward() {
        val today = System.currentTimeMillis() / 86_400_000L
        val todayDate = currentLocalDateKey()
        val save = _uiState.value.saveData
        val alreadyClaimedToday = save.lastDailyRewardDate == todayDate ||
            (save.lastDailyRewardDate.isEmpty() && save.lastDailyRewardEpochDay >= today)
        if (alreadyClaimedToday) {
            showToast("Daily bonus already claimed today.")
            return
        }
        val bonus = 2500
        val tx = CoinTransaction("daily_$todayDate", "Daily Driver Bonus", bonus, save.coins + bonus)
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        _uiState.update {
            it.copy(
                saveData = save.copy(
                    coins = save.coins + bonus,
                    lastDailyRewardEpochDay = today,
                    lastDailyRewardDate = todayDate,
                    stats = save.stats.copy(totalCoinsEarned = save.stats.totalCoinsEarned + bonus),
                    transactions = (listOf(tx) + save.transactions).take(40)
                ),
                toastBanner = "Claimed +$bonus Drive Coins!"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun claimDailyChallenge(challenge: DailyChallenge) {
        val save = _uiState.value.saveData
        if (save.claimedDailyChallengeIds.contains(challenge.id)) return
        val achieved = when (challenge.id) {
            "dc_speed" -> save.stats.highestSpeedKmh >= challenge.targetValue
            "dc_dist" -> save.stats.totalDistanceMeters >= challenge.targetValue
            "dc_drift" -> save.stats.bestDriftScore >= challenge.targetValue.toInt()
            else -> false
        }
        if (!achieved) {
            showToast("Challenge objective not met yet!")
            return
        }
        val tx = CoinTransaction("dc_${challenge.id}", "Challenge: ${challenge.title}", challenge.rewardCoins, save.coins + challenge.rewardCoins)
        val newXp = save.totalXp + challenge.rewardXp
        val (lvl, _) = ProgressionRules.calculateLevelFromTotalXp(newXp)
        soundEngine.triggerUiSound(UiSfx.CONFIRM)
        _uiState.update {
            it.copy(
                saveData = save.copy(
                    coins = save.coins + challenge.rewardCoins,
                    totalXp = newXp,
                    playerLevel = lvl,
                    claimedDailyChallengeIds = save.claimedDailyChallengeIds + challenge.id,
                    stats = save.stats.copy(totalCoinsEarned = save.stats.totalCoinsEarned + challenge.rewardCoins),
                    transactions = (listOf(tx) + save.transactions).take(40)
                ),
                toastBanner = "Completed ${challenge.title}! +${challenge.rewardCoins} DC"
            )
        }
        triggerSave(SaveRepository.SLOT_AUTOSAVE, silent = true)
    }

    fun triggerSave(slotId: String = SaveRepository.SLOT_MANUAL, silent: Boolean = false) {
        val current = _uiState.value
        val updatedVehicles = current.saveData.ownedVehicles.map { rec ->
            if (rec.vehicleId == current.saveData.selectedVehicleId) {
                rec.copy(
                    fuelLiters = physicsState.fuelLiters,
                    tireWear = physicsState.tireWear,
                    bodyCondition = physicsState.damage.overallCondition(),
                    engineCondition = physicsState.damage.engineHealth
                )
            } else rec
        }
        val payload = current.saveData.copy(
            ownedVehicles = updatedVehicles,
            playerX = physicsState.x,
            playerZ = physicsState.z,
            playerYawRad = physicsState.yawRad,
            timeOfDayHours = envState.timeOfDayHours
        )
        viewModelScope.launch {
            saveRepo.saveGame(payload, slotId)
            _uiState.update {
                it.copy(
                    hasSavedGame = true,
                    saveData = payload,
                    toastBanner = if (!silent) "Game saved!" else it.toastBanner
                )
            }
        }
    }

    fun dismissToast() = _uiState.update { it.copy(toastBanner = null) }
    fun dismissLevelUpBanner() = _uiState.update { it.copy(levelUpBanner = null) }
    fun dismissCorruptionAlert() = _uiState.update { it.copy(saveCorruptedMessage = null) }

    private fun deductCoins(amount: Int, reason: String) {
        _uiState.update { state ->
            val save = state.saveData
            val nextBal = (save.coins - amount).coerceAtLeast(0)
            val tx = CoinTransaction("tx_${System.currentTimeMillis()}", reason, -amount, nextBal)
            state.copy(saveData = save.copy(coins = nextBal, transactions = (listOf(tx) + save.transactions).take(40)))
        }
    }

    private fun showToast(msg: String) {
        if (msg.contains("Insufficient", ignoreCase = true) ||
            msg.contains("Cannot", ignoreCase = true) ||
            msg.contains("Need", ignoreCase = true) ||
            msg.contains("Requires", ignoreCase = true) ||
            msg.contains("not met", ignoreCase = true)
        ) {
            soundEngine.triggerUiSound(UiSfx.ERROR)
        }
        _uiState.update { it.copy(toastBanner = msg) }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.stop()
    }
}
