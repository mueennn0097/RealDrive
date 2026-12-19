package com.example

import com.example.economy.ProgressionRules
import com.example.physics.DrivingMode
import com.example.physics.TransmissionMode
import com.example.physics.VehicleControlInput
import com.example.physics.VehiclePhysicsEngine
import com.example.physics.VehiclePhysicsState
import com.example.racing.EventCatalog
import com.example.racing.RaceEngine
import com.example.save.LoadSaveResult
import com.example.save.SaveGamePayload
import com.example.save.SaveRepository
import com.example.save.SaveSlotDao
import com.example.save.SaveSlotEntity
import com.example.traffic.TrafficSystem
import com.example.vehicles.UpgradeSlot
import com.example.vehicles.VehicleCatalog
import com.example.vehicles.VehicleCustomization
import com.example.vehicles.VehicleUpgrades
import com.example.weather.EnvironmentController
import com.example.weather.EnvironmentState
import com.example.weather.WeatherType
import com.example.world.OpenWorldData
import com.example.world.RegionId
import com.example.world.SurfaceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemorySaveSlotDao : SaveSlotDao {
    private val map = linkedMapOf<String, SaveSlotEntity>()
    private val flow = MutableStateFlow<List<SaveSlotEntity>>(emptyList())

    override suspend fun getSlot(slotId: String): SaveSlotEntity? = map[slotId]

    override fun observeAllSlots(): Flow<List<SaveSlotEntity>> = flow.map { it.toList() }

    override suspend fun upsertSlot(slot: SaveSlotEntity) {
        map[slot.slotId] = slot
        flow.value = map.values.sortedByDescending { it.updatedAtMs }
    }

    override suspend fun deleteSlot(slotId: String) {
        map.remove(slotId)
        flow.value = map.values.sortedByDescending { it.updatedAtMs }
    }
}

class RealDriveSystemsTest {

    @Test
    fun `world routing calculates valid multi-node road path across regions`() {
        val world = OpenWorldData()
        val route = world.calculateRoute(0f, 0f, -760f, 0f, "Coastal Town")
        assertTrue(route.waypoints.size >= 3)
        assertTrue(route.totalDistanceMeters > 600f)
        assertEquals(RegionId.DESERT, world.regionAt(860f, -840f))
        assertEquals(SurfaceType.SAND, world.getSurfaceAt(900f, -900f, isRaining = false))
        assertEquals(SurfaceType.WET_ASPHALT, world.getSurfaceAt(0f, 0f, isRaining = true))
    }

    @Test
    fun `vehicle physics accelerates brakes steers and burns fuel`() {
        val world = OpenWorldData()
        val engine = VehiclePhysicsEngine(world)
        val spec = VehicleCatalog.byId("apex_rs9")
        val stats = VehicleCatalog.computeEffectiveStats(spec, VehicleUpgrades(), VehicleCustomization())

        var state = VehiclePhysicsState(x = 0f, z = 0f, fuelLiters = spec.fuelCapacityLiters)
        val startFuel = state.fuelLiters
        repeat(120) {
            state = engine.step(
                state, spec, stats,
                VehicleControlInput(throttle = 1f, steer = 0.2f),
                DrivingMode.SIMULATION, TransmissionMode.AUTOMATIC,
                absEnabled = true, tcsEnabled = true, escEnabled = true,
                weatherGripMult = 1.0f, roadWetness = 0f,
                opponentBoxes = emptyList(), dt = 0.016f
            )
        }
        assertTrue("Expected forward speed > 40 km/h, got ${state.speedKmh}", state.speedKmh > 40f)
        assertTrue("Expected fuel consumption", state.fuelLiters < startFuel)

        val preBrakeSpeed = state.speedKmh
        repeat(60) {
            state = engine.step(
                state, spec, stats,
                VehicleControlInput(brake = 1f),
                DrivingMode.SIMULATION, TransmissionMode.AUTOMATIC,
                absEnabled = true, tcsEnabled = true, escEnabled = true,
                weatherGripMult = 1.0f, roadWetness = 0f,
                opponentBoxes = emptyList(), dt = 0.016f
            )
        }
        assertTrue("Expected speed drop after braking", state.speedKmh < preBrakeSpeed)
    }

    @Test
    fun `performance upgrades increase horsepower and top speed`() {
        val spec = VehicleCatalog.byId("urban_pulse_hatch")
        val custom = VehicleCustomization()
        val stock = VehicleCatalog.computeEffectiveStats(spec, VehicleUpgrades(), custom)
        val tuned = VehicleCatalog.computeEffectiveStats(
            spec,
            VehicleUpgrades().withStage(UpgradeSlot.ENGINE, 3).withStage(UpgradeSlot.TURBO, 3),
            custom
        )
        assertTrue(tuned.horsepower > stock.horsepower)
        assertTrue(tuned.topSpeedKmh > stock.topSpeedKmh)
    }

    @Test
    fun `traffic system updates agents and signal cycles`() {
        val world = OpenWorldData()
        val traffic = TrafficSystem(world)
        val firstStart = traffic.vehicles.first().let { it.x to it.z }
        repeat(80) {
            traffic.update(0.05f, 0f, 0f, 14f, trafficEnabled = true)
        }
        val firstEnd = traffic.vehicles.first().let { it.x to it.z }
        assertTrue(firstStart != firstEnd)
    }

    @Test
    fun `environment controller enforces bright clear daytime with zero wetness`() {
        val controller = EnvironmentController()
        var env = EnvironmentState(
            timeOfDayHours = 0.0f,
            weather = WeatherType.RAIN,
            targetWeather = WeatherType.THUNDERSTORM,
            roadWetness = 0.8f
        )
        repeat(10) {
            env = controller.update(env, 0.25f)
        }
        assertEquals(WeatherType.CLEAR, env.weather)
        assertEquals(0f, env.roadWetness, 0.001f)
        assertEquals(0f, env.effectiveRainIntensity(), 0.001f)
        assertEquals(0f, env.nightFactor(), 0.001f)
        assertTrue(env.timeOfDayHours in 10.0f..16.0f)
    }

    @Test
    fun `race engine and progression calculate checkpoints and level ups`() {
        val world = OpenWorldData()
        val raceEngine = RaceEngine(world)
        val event = EventCatalog.byId("ev_pro_gp")!!
        val (session, _) = raceEngine.startSession(event)
        assertEquals(event.opponentCount, session.aiRacers.size)

        val (lvl, _) = ProgressionRules.calculateLevelFromTotalXp(1200)
        assertTrue(lvl >= 2)
    }

    @Test
    fun `save repository persists and detects corrupted checksums`() = runTest {
        val dao = InMemorySaveSlotDao()
        val repo = SaveRepository(dao)

        val customSettings = com.example.save.GameSettings(
            speedUnit = com.example.save.SpeedUnit.MPH,
            hudLayoutMode = com.example.save.HudLayoutMode.PRO,
            hudScale = 1.12f,
            steeringAssistance = 0.4f
        )
        val payload = SaveGamePayload(coins = 42500, playerLevel = 4, totalXp = 1600, settings = customSettings)
        repo.saveGame(payload, SaveRepository.SLOT_AUTOSAVE)

        val loaded = repo.loadGame(SaveRepository.SLOT_AUTOSAVE)
        assertTrue(loaded is LoadSaveResult.Loaded)
        val loadedPayload = (loaded as LoadSaveResult.Loaded).payload
        assertEquals(42500, loadedPayload.coins)
        assertEquals(com.example.save.SpeedUnit.MPH, loadedPayload.settings.speedUnit)
        assertEquals(com.example.save.HudLayoutMode.PRO, loadedPayload.settings.hudLayoutMode)

        // Verify TireCompound, ExhaustStyle & 5 PaintFinish values
        assertEquals(5, com.example.vehicles.PaintFinish.entries.size)
        val spec = VehicleCatalog.byId("apex_rs9")
        val stockStats = VehicleCatalog.computeEffectiveStats(spec, VehicleUpgrades(), VehicleCustomization())
        val trackStats = VehicleCatalog.computeEffectiveStats(
            spec,
            VehicleUpgrades(),
            VehicleCustomization(
                tireCompound = com.example.vehicles.TireCompound.TRACK_SLICK,
                exhaustStyle = com.example.vehicles.ExhaustStyle.QUAD_CARBON
            )
        )
        assertTrue(trackStats.tireGrip > stockStats.tireGrip)
        assertTrue(trackStats.horsepower > stockStats.horsepower)

        // Inject corrupted JSON hash to verify recovery
        dao.upsertSlot(
            SaveSlotEntity(SaveRepository.SLOT_AUTOSAVE, 1, "{bad_json", "bad_hash", 999L)
        )
        val recovered = repo.loadGame(SaveRepository.SLOT_AUTOSAVE)
        assertTrue(recovered is LoadSaveResult.CorruptedRecovered)
    }

    @Test
    fun `all 30 vehicle and component GLBs parse cleanly with distinct paths and wheel anchors`() {
        val assetsRoot = listOf(
            java.io.File("src/main/assets"),
            java.io.File("app/src/main/assets")
        ).firstOrNull { it.exists() }
            ?: error("Could not locate src/main/assets from ${java.io.File(".").absolutePath}")

        val playerSpecs = VehicleCatalog.allVehicles
        assertEquals(21, playerSpecs.size)
        assertEquals("Every vehicle must use a distinct GLB asset", playerSpecs.size, playerSpecs.map { it.assetPath }.distinct().size)

        val expectedWheelNodes = setOf("WheelFL", "WheelFR", "WheelRL", "WheelRR")
        for (spec in playerSpecs) {
            val file = java.io.File(assetsRoot, spec.assetPath)
            assertTrue("Missing GLB for ${spec.id}: ${file.path}", file.exists())
            val parsed = file.inputStream().use { com.example.engine.GlbParser.parse(it) }
            assertTrue("${spec.id} must have > 500 triangles", parsed.totalTriangleCount() > 500)
            assertTrue("${spec.id} must have embedded textures or materials", parsed.materials.isNotEmpty())
            val wheelNames = parsed.nodes.map { it.name }.toSet()
            assertTrue("${spec.id} missing wheel anchors: $wheelNames", wheelNames.containsAll(expectedWheelNodes))
            assertTrue("${spec.id} missing SteeringWheel anchor", "SteeringWheel" in wheelNames)
            val width = parsed.maxBounds.x - parsed.minBounds.x
            val length = parsed.maxBounds.z - parsed.minBounds.z
            assertTrue("${spec.id} invalid bounds width=$width length=$length", width > 1.4f && length > 3.5f)
        }

        val trafficAndAi = listOf(
            "vehicles/traffic_sedan.glb",
            "vehicles/traffic_taxi.glb",
            "vehicles/traffic_van.glb",
            "vehicles/ai_racer_gt.glb"
        )
        for (rel in trafficAndAi) {
            val file = java.io.File(assetsRoot, rel)
            assertTrue("Missing traffic/AI GLB: ${file.path}", file.exists())
            val parsed = file.inputStream().use { com.example.engine.GlbParser.parse(it) }
            assertTrue("$rel must have > 500 triangles", parsed.totalTriangleCount() > 500)
            assertTrue("$rel missing wheel anchors", parsed.nodes.map { it.name }.toSet().containsAll(expectedWheelNodes))
        }

        val sharedParts = listOf(
            "vehicles/parts/wheel_street.glb",
            "vehicles/parts/wheel_offroad.glb",
            "vehicles/parts/steering_street.glb",
            "vehicles/parts/steering_racing.glb",
            "vehicles/parts/dashboard.glb"
        )
        for (rel in sharedParts) {
            val file = java.io.File(assetsRoot, rel)
            assertTrue("Missing part GLB: ${file.path}", file.exists())
            val parsed = file.inputStream().use { com.example.engine.GlbParser.parse(it) }
            assertTrue("$rel must have > 500 triangles", parsed.totalTriangleCount() > 500)
        }
    }

    @Test
    fun `dual theme mode high contrast and showroom environment persist via SaveRepository`() = runTest {
        val dao = InMemorySaveSlotDao()
        val repo = SaveRepository(dao)

        val settings = com.example.save.GameSettings(
            themeMode = com.example.save.AppThemeMode.PREMIUM_LIGHT,
            highContrastUi = true,
            showroomEnvironment = com.example.save.ShowroomEnvironment.GLASS_PAVILION
        )
        repo.saveGame(SaveGamePayload(settings = settings), SaveRepository.SLOT_AUTOSAVE)

        val loaded = repo.loadGame(SaveRepository.SLOT_AUTOSAVE) as LoadSaveResult.Loaded
        assertEquals(com.example.save.AppThemeMode.PREMIUM_LIGHT, loaded.payload.settings.themeMode)
        assertEquals(true, loaded.payload.settings.highContrastUi)
        assertEquals(com.example.save.ShowroomEnvironment.GLASS_PAVILION, loaded.payload.settings.showroomEnvironment)
    }

    @Test
    fun `garage camera presets and showroom environments cover all inspection angles`() {
        val presets = com.example.save.GarageCameraPreset.entries
        assertEquals(5, presets.size)
        assertTrue(com.example.save.GarageCameraPreset.INTERIOR.distMultiplier < 0.5f)
        assertEquals(5, com.example.save.ShowroomEnvironment.entries.size)
    }

    @Test
    fun `daytime environment maintains clear sunny sky and zero night factor regardless of hour input`() {
        val midnightInput = EnvironmentState(timeOfDayHours = 0.0f)
        assertEquals(0f, midnightInput.nightFactor(), 0.001f)
        assertEquals(false, midnightInput.isStreetlightsActive())
        val skyHorizon = midnightInput.skyHorizonColor()
        val sunColor = midnightInput.sunColor()
        assertTrue("Daytime sky horizon should be bright blue-white", skyHorizon.x > 0.5f && skyHorizon.z > 0.8f)
        assertTrue("Daytime sunlight should be bright warm white", sunColor.x > 0.9f && sunColor.y > 0.9f)
    }

    @Test
    fun `road surface detection accurately identifies lane shoulder and offroad surfaces`() {
        val world = OpenWorldData()
        // On Megacity road lane center
        val onRoad = world.getRoadContact(0f, 0f, isRaining = false)
        assertTrue(onRoad.isOnRoad)
        assertEquals(SurfaceType.ASPHALT, onRoad.surface)

        // Off-road in Megacity park/lawn
        val offRoadCity = world.getRoadContact(140f, 140f, isRaining = false)
        assertTrue(!offRoadCity.isOnRoad)
        assertEquals(SurfaceType.GRASS, offRoadCity.surface)

        // Off-road runoff in Motorsport District
        val runoffTrack = world.getRoadContact(120f, -920f, isRaining = false)
        assertTrue(!runoffTrack.isOnRoad)
        assertEquals(SurfaceType.GRAVEL, runoffTrack.surface)
    }

    @Test
    fun `off-road physics significantly degrades grip increases rolling drag and caps speed`() {
        val world = OpenWorldData()
        val engine = VehiclePhysicsEngine(world)
        val spec = VehicleCatalog.byId("apex_rs9") // Hypercar, non-offroad tires
        val stats = VehicleCatalog.computeEffectiveStats(spec, VehicleUpgrades(), VehicleCustomization())

        // Drive on road
        var onRoadState = VehiclePhysicsState(x = 0f, z = 0f, speedMs = 30f)
        repeat(30) {
            onRoadState = engine.step(
                onRoadState, spec, stats,
                VehicleControlInput(throttle = 1f),
                DrivingMode.SIMULATION, TransmissionMode.AUTOMATIC,
                absEnabled = true, tcsEnabled = true, escEnabled = true,
                weatherGripMult = 1.0f, roadWetness = 0f,
                opponentBoxes = emptyList(), dt = 0.016f
            )
        }

        // Drive off-road on grass
        var offRoadState = VehiclePhysicsState(x = 180f, z = 180f, speedMs = 30f)
        repeat(30) {
            offRoadState = engine.step(
                offRoadState, spec, stats,
                VehicleControlInput(throttle = 1f),
                DrivingMode.SIMULATION, TransmissionMode.AUTOMATIC,
                absEnabled = true, tcsEnabled = true, escEnabled = true,
                weatherGripMult = 1.0f, roadWetness = 0f,
                opponentBoxes = emptyList(), dt = 0.016f
            )
        }

        assertTrue("Offroad speed (${offRoadState.speedKmh} km/h) must be significantly lower than onroad speed (${onRoadState.speedKmh} km/h)",
            offRoadState.speedKmh < onRoadState.speedKmh)
        assertTrue(!offRoadState.isOnRoad)
    }

    @Test
    fun `mission manager migrates old saves tracks progress and claims prizes idempotently`() {
        val legacySave = SaveGamePayload(coins = 10_000, playerLevel = 1, totalXp = 0)
        val migrated = com.example.racing.MissionManager.normalize(legacySave)
        val items = com.example.racing.MissionManager.getMissionItems(migrated)
        assertEquals(12, items.size)
        assertEquals(com.example.racing.MissionStatus.AVAILABLE, items[0].status)
        assertEquals(com.example.racing.MissionStatus.LOCKED, items[1].status)

        // Start Mission 1 (First Ignition: 600m) and drive to completion
        val (startedSave, started) = com.example.racing.MissionManager.startMission(migrated, "m01_first_ignition")
        assertTrue(started)
        assertEquals("m01_first_ignition", startedSave.activeMissionId)

        var completedSave = startedSave
        var completedMission: com.example.racing.MissionDef? = null
        repeat(45) {
            val (nextSave, done) = com.example.racing.MissionManager.updateDriveProgress(
                rawSave = completedSave,
                speedMs = 60f,
                speedKmh = 216f,
                isDrifting = false,
                driftAngleDeg = 0f,
                currentRegion = RegionId.MEGACITY,
                dt = 0.25f
            )
            completedSave = nextSave
            if (done != null) completedMission = done
        }
        assertEquals("m01_first_ignition", completedMission?.id)
        assertEquals(null, completedSave.activeMissionId)
        assertEquals("COMPLETED", completedSave.missionStatuses["m01_first_ignition"])
        assertEquals("AVAILABLE", completedSave.missionStatuses["m02_highway_velocity"])

        // Atomic claim & strict idempotency check
        val (claimedSave, summary1, _) = com.example.racing.MissionManager.claimReward(completedSave, "m01_first_ignition")
        assertTrue(summary1 != null)
        assertEquals(10_000 + 2_500, claimedSave.coins)
        assertEquals(200, claimedSave.totalXp)
        assertTrue(claimedSave.claimedMissionIds.contains("m01_first_ignition"))

        val (secondClaimSave, summary2, _) = com.example.racing.MissionManager.claimReward(claimedSave, "m01_first_ignition")
        assertEquals(null, summary2)
        assertEquals(claimedSave.coins, secondClaimSave.coins)
        assertEquals(claimedSave.totalXp, secondClaimSave.totalXp)
    }

    @Test
    fun `mission crash resets clean driving mission progress and duplicate car pays bonus DC`() {
        var save = com.example.racing.MissionManager.normalize(
            SaveGamePayload(
                coins = 50_000,
                missionStatuses = mapOf(
                    "m01_first_ignition" to "CLAIMED",
                    "m02_highway_velocity" to "CLAIMED",
                    "m03_clean_precision" to "ACTIVE"
                ),
                missionProgress = mapOf("m03_clean_precision" to 850f),
                activeMissionId = "m03_clean_precision"
            )
        )
        val (afterCrash, wasImpacted) = com.example.racing.MissionManager.onVehicleCrash(save)
        assertTrue(wasImpacted)
        assertEquals(0f, afterCrash.missionProgress["m03_clean_precision"] ?: -1f, 0.001f)

        // Check Mission 5 duplicate car payout by explicitly owning its reward car (horizon_sedan)
        save = com.example.racing.MissionManager.normalize(
            SaveGamePayload(
                coins = 20_000,
                ownedVehicles = listOf(
                    com.example.vehicles.OwnedVehicleRecord(
                        vehicleId = "urban_pulse_hatch",
                        customization = VehicleCustomization(),
                        fuelLiters = 48f
                    ),
                    com.example.vehicles.OwnedVehicleRecord(
                        vehicleId = "horizon_sedan",
                        customization = VehicleCustomization(),
                        fuelLiters = 56f
                    )
                ),
                missionStatuses = mapOf(
                    "m01_first_ignition" to "CLAIMED",
                    "m02_highway_velocity" to "CLAIMED",
                    "m03_clean_precision" to "CLAIMED",
                    "m04_pacific_coast" to "CLAIMED",
                    "m05_drift_academy" to "COMPLETED"
                )
            )
        )
        val (afterM5, summaryM5, _) = com.example.racing.MissionManager.claimReward(save, "m05_drift_academy")
        assertTrue(summaryM5 != null)
        assertEquals(7000, summaryM5!!.baseCoinsAwarded)
        assertEquals(5000, summaryM5.bonusCarCoinsAwarded)
        assertEquals(20_000 + 7000 + 5000, afterM5.coins)
    }

    @Test
    fun `road barriers enclose road edges without blocking intersections`() {
        val world = OpenWorldData()
        assertTrue("Expected continuous road barriers", world.roadBarriers.size > 200)
        assertTrue("Expected dead-end barricade caps", world.roadBarriers.any { it.isDeadEndCap })

        // Verify all road nodes (especially 3-way/4-way junctions like mc_c at 0,0) remain unblocked
        for ((id, node) in world.nodes) {
            val degree = world.adjacency[id]?.size ?: 0
            if (degree >= 2) {
                val nearbyBarriers = world.collidersNear(node.x, node.z, 12f).filter { it.isBarrier }
                for (col in nearbyBarriers) {
                    val cosY = kotlin.math.cos(col.yawRad)
                    val sinY = kotlin.math.sin(col.yawRad)
                    val dx = node.x - col.x
                    val dz = node.z - col.z
                    val lx = kotlin.math.abs(dx * cosY - dz * sinY)
                    val lz = kotlin.math.abs(dx * sinY + dz * cosY)
                    assertTrue(
                        "Junction node $id obstructed by barrier ${col.id} (lx=$lx, lz=$lz)",
                        lx > col.halfWidth + 1.5f || lz > col.halfDepth + 1.5f
                    )
                }
            }
        }
    }

    @Test
    fun `rotated OBB barriers block tunneling and differentiate light scrapes from hard crashes`() {
        val world = OpenWorldData()
        val engine = VehiclePhysicsEngine(world)
        val spec = VehicleCatalog.byId("apex_rs9")
        val stats = VehicleCatalog.computeEffectiveStats(spec, VehicleUpgrades(), VehicleCustomization())

        // 1. High-speed perpendicular impact into barrier along r_mc_4 (x=0, z=80, barrier at x ~ +10.2)
        // Driving straight +X at 85 m/s (306 km/h) -> must crash and never tunnel past barrier
        var crashState = VehiclePhysicsState(
            x = 2f,
            z = 80f,
            yawRad = (Math.PI / 2.0).toFloat(),
            vx = 85f,
            vz = 0f,
            speedMs = 85f,
            speedKmh = 306f,
            fuelLiters = spec.fuelCapacityLiters
        )
        repeat(15) {
            crashState = engine.step(
                crashState, spec, stats,
                VehicleControlInput(throttle = 1f),
                DrivingMode.SIMULATION, TransmissionMode.AUTOMATIC,
                absEnabled = true, tcsEnabled = true, escEnabled = true,
                weatherGripMult = 1.0f, roadWetness = 0f,
                opponentBoxes = emptyList(), dt = 0.03f
            )
        }
        assertTrue("Expected high-speed perpendicular barrier hit to trigger crash", crashState.crashed)
        assertEquals(0f, crashState.speedKmh, 0.01f)
        assertTrue("Car must not tunnel past roadside barrier (x=${crashState.x})", crashState.x < 10.5f)

        // 2. Shallow-angle light scrape against the same barrier (moving +Z at 22 m/s, +X at 4 m/s -> 14.4 km/h normal)
        var scrapeState = VehiclePhysicsState(
            x = 8.0f,
            z = 80f,
            yawRad = 0.16f,
            vx = 4.0f,
            vz = 22.0f,
            speedMs = 22.36f,
            speedKmh = 80.5f,
            fuelLiters = spec.fuelCapacityLiters
        )
        repeat(8) {
            scrapeState = engine.step(
                scrapeState, spec, stats,
                VehicleControlInput(throttle = 0.6f),
                DrivingMode.SIMULATION, TransmissionMode.AUTOMATIC,
                absEnabled = true, tcsEnabled = true, escEnabled = true,
                weatherGripMult = 1.0f, roadWetness = 0f,
                opponentBoxes = emptyList(), dt = 0.02f
            )
        }
        assertTrue("Shallow-angle scrape must not trigger a hard crash", !scrapeState.crashed)
        assertTrue("Car should continue sliding along road after light scrape (speed=${scrapeState.speedKmh})", scrapeState.speedKmh > 30f)
        assertTrue("Car stays inside barrier corridor (x=${scrapeState.x})", scrapeState.x < 10.5f)
    }
}
