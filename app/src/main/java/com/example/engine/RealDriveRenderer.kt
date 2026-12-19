package com.example.engine

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.physics.VehiclePhysicsState
import com.example.racing.AiRacerState
import com.example.save.GameSettings
import com.example.save.GarageCameraPreset
import com.example.save.ShowroomEnvironment
import com.example.traffic.TrafficAgent
import com.example.traffic.TrafficVehicleKind
import com.example.vehicles.PaintFinish
import com.example.vehicles.VehicleCatalog
import com.example.vehicles.VehicleCategory
import com.example.vehicles.VehicleCustomization
import com.example.vehicles.VehicleSpec
import com.example.vehicles.WheelStyle
import com.example.weather.EnvironmentState
import com.example.world.OpenWorldData
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CameraMode(val displayName: String) {
    CHASE("Chase"),
    CLOSE_CHASE("Close Chase"),
    COCKPIT("Cockpit"),
    HOOD("Hood"),
    BUMPER("Bumper"),
    CINEMATIC("Cinematic"),
    GARAGE_ORBIT("Garage Orbit")
}

data class RenderSceneSnapshot(
    val player: VehiclePhysicsState = VehiclePhysicsState(),
    val spec: VehicleSpec = VehicleCatalog.allVehicles.first(),
    val customization: VehicleCustomization = VehicleCustomization(),
    val cameraMode: CameraMode = CameraMode.CHASE,
    val headlightsOn: Boolean = false,
    val highBeamsOn: Boolean = false,
    val leftIndicatorOn: Boolean = false,
    val rightIndicatorOn: Boolean = false,
    val onFootMode: Boolean = false,
    val footX: Float = 0f,
    val footZ: Float = 0f,
    val footYawRad: Float = 0f,
    val environment: EnvironmentState = EnvironmentState(),
    val settings: GameSettings = GameSettings(),
    val traffic: List<TrafficAgent> = emptyList(),
    val aiRacers: List<AiRacerState> = emptyList(),
    val nextCheckpoint: Pair<Float, Float>? = null,
    val garageOrbitYaw: Float = GarageCameraPreset.THREE_QUARTER.yawRad,
    val garageOrbitPitch: Float = GarageCameraPreset.THREE_QUARTER.pitchRad,
    val garageOrbitDist: Float = 1.0f,
    val garageCameraPreset: GarageCameraPreset = GarageCameraPreset.THREE_QUARTER,
    val garageTurntableSpinning: Boolean = true,
    val garageCustomizeCloseUp: Boolean = false,
    val garageRetryNonce: Int = 0,
    val isInGarageShowroom: Boolean = false,
    val isInMainMenuBackdrop: Boolean = false,
    val renderViewportVisible: Boolean = true,
    val isCrashed: Boolean = false,
    val crashTimerSec: Float = 0f
)

class RealDriveRenderer(
    private val context: Context,
    private val world: OpenWorldData,
    private val onFrameTick: (dtSec: Float) -> RenderSceneSnapshot,
    private val onAssetStatus: (loading: Boolean, error: String?) -> Unit = { _, _ -> }
) : GLSurfaceView.Renderer {

    private lateinit var worldShader: ShaderProgram
    private lateinit var skyShader: ShaderProgram
    private var worldMeshes: WorldRenderMeshes? = null

    @Volatile
    private var cachedRawWorldMeshes: RawWorldMeshes? = null
    @Volatile
    private var worldPrepStarted: Boolean = false

    private var uploadTerrainMesh: GlMesh? = null
    private var uploadRoadMesh: GlMesh? = null
    private var uploadOceanMesh: GlMesh? = null
    private var uploadBuildingsMesh: GlMesh? = null
    private var uploadPropsMesh: GlMesh? = null
    private var uploadLampPostMesh: GlMesh? = null
    private var uploadLampBulbMesh: GlMesh? = null
    private var uploadCheckpointMesh: GlMesh? = null

    private fun startWorldPrepIfNeeded() {
        if (cachedRawWorldMeshes != null || worldPrepStarted) return
        worldPrepStarted = true
        Thread({
            try {
                cachedRawWorldMeshes = WorldMeshFactory.buildRawWorldMeshes(world)
            } catch (_: Throwable) {
                worldPrepStarted = false
            }
        }, "RealDrive-WorldPrep").apply {
            isDaemon = true
            start()
        }
    }

    private fun progressWorldMeshUpload() {
        if (worldMeshes != null) return
        val raw = cachedRawWorldMeshes ?: return
        var budget = 2
        if (uploadTerrainMesh == null && budget > 0) {
            uploadTerrainMesh = WorldMeshFactory.uploadMesh(raw.terrainMesh); budget--
        }
        if (uploadRoadMesh == null && budget > 0) {
            uploadRoadMesh = WorldMeshFactory.uploadMesh(raw.roadMesh); budget--
        }
        if (uploadOceanMesh == null && budget > 0) {
            uploadOceanMesh = WorldMeshFactory.uploadMesh(raw.oceanMesh); budget--
        }
        if (uploadBuildingsMesh == null && budget > 0) {
            uploadBuildingsMesh = WorldMeshFactory.uploadMesh(raw.buildingsStaticMesh); budget--
        }
        if (uploadPropsMesh == null && budget > 0) {
            uploadPropsMesh = WorldMeshFactory.uploadMesh(raw.propsStaticMesh); budget--
        }
        if (uploadLampPostMesh == null && budget > 0) {
            uploadLampPostMesh = WorldMeshFactory.uploadMesh(raw.streetLampPostMesh); budget--
        }
        if (uploadLampBulbMesh == null && budget > 0) {
            uploadLampBulbMesh = WorldMeshFactory.uploadMesh(raw.streetLampBulbMesh); budget--
        }
        if (uploadCheckpointMesh == null && budget > 0) {
            uploadCheckpointMesh = WorldMeshFactory.uploadMesh(raw.checkpointRingMesh); budget--
        }
        val t = uploadTerrainMesh ?: return
        val r = uploadRoadMesh ?: return
        val o = uploadOceanMesh ?: return
        val b = uploadBuildingsMesh ?: return
        val p = uploadPropsMesh ?: return
        val lp = uploadLampPostMesh ?: return
        val lb = uploadLampBulbMesh ?: return
        val cp = uploadCheckpointMesh ?: return
        worldMeshes = WorldRenderMeshes(t, r, o, b, p, lp, lb, cp)
    }

    private lateinit var vehicleCache: GlbVehicleCache
    private lateinit var skyCubeMesh: GlMesh
    private lateinit var shadowDiscMesh: GlMesh
    private lateinit var showroomFloorMeshes: Map<ShowroomEnvironment, GlMesh>
    private lateinit var showroomTurntableMesh: GlMesh
    private lateinit var pedestrianMesh: GlMesh
    private lateinit var rainDropMesh: GlMesh
    private lateinit var wiperMesh: GlMesh

    private var playerAddons: VehicleAddonMeshes? = null
    private var currentAddonKey: String = ""
    private var activePlayerAsset: GpuVehicleAsset? = null
    private var lastRetryNonce: Int = 0
    private var wasInGarage: Boolean = false

    private var trafficSedanAsset: GpuVehicleAsset? = null
    private var trafficTaxiAsset: GpuVehicleAsset? = null
    private var trafficVanAsset: GpuVehicleAsset? = null
    private var aiRacerAsset: GpuVehicleAsset? = null

    private fun tryGetTrafficSedanAsset(allowLoad: Boolean): GpuVehicleAsset? {
        trafficSedanAsset?.let { return it }
        val path = "vehicles/traffic_sedan.glb"
        vehicleCache.getCached(path)?.let { trafficSedanAsset = it; return it }
        if (!allowLoad) return null
        return vehicleCache.getVehicleSafe(path).getOrNull()?.also { trafficSedanAsset = it }
    }

    private fun tryGetTrafficTaxiAsset(allowLoad: Boolean): GpuVehicleAsset? {
        trafficTaxiAsset?.let { return it }
        val path = "vehicles/traffic_taxi.glb"
        vehicleCache.getCached(path)?.let { trafficTaxiAsset = it; return it }
        if (!allowLoad) return null
        return vehicleCache.getVehicleSafe(path).getOrNull()?.also { trafficTaxiAsset = it }
    }

    private fun tryGetTrafficVanAsset(allowLoad: Boolean): GpuVehicleAsset? {
        trafficVanAsset?.let { return it }
        val path = "vehicles/traffic_van.glb"
        vehicleCache.getCached(path)?.let { trafficVanAsset = it; return it }
        if (!allowLoad) return null
        return vehicleCache.getVehicleSafe(path).getOrNull()?.also { trafficVanAsset = it }
    }

    private fun tryGetAiRacerAsset(allowLoad: Boolean): GpuVehicleAsset? {
        aiRacerAsset?.let { return it }
        val path = "vehicles/ai_racer_gt.glb"
        vehicleCache.getCached(path)?.let { aiRacerAsset = it; return it }
        if (!allowLoad) return null
        return vehicleCache.getVehicleSafe(path).getOrNull()?.also { aiRacerAsset = it }
    }

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val viewProjNoTrans = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var lastTimeNs = System.nanoTime()
    private var camPos = Vec3(0f, 3f, -8f)
    private var camLook = Vec3(0f, 1f, 0f)
    private var cinematicAngle = 0f
    private var menuOrbitAngle = 0.7f
    private var turntableAngleDeg = 0f
    private var blinkClock = 0f
    private var warmupSyncFrames = 2

    private data class ImpactParticle(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var z: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var vz: Float = 0f,
        var life: Float = 0f,
        var maxLife: Float = 0.6f,
        var isSpark: Boolean = true
    )

    private val impactParticles = Array(28) { ImpactParticle() }
    private var particleCursor = 0
    private var wasCrashedFrame = false
    private lateinit var sparkParticleMesh: GlMesh
    private lateinit var smokeParticleMesh: GlMesh

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        worldMeshes = null
        uploadTerrainMesh = null
        uploadRoadMesh = null
        uploadOceanMesh = null
        uploadBuildingsMesh = null
        uploadPropsMesh = null
        uploadLampPostMesh = null
        uploadLampBulbMesh = null
        uploadCheckpointMesh = null
        trafficSedanAsset = null
        trafficTaxiAsset = null
        trafficVanAsset = null
        aiRacerAsset = null
        activePlayerAsset = null
        playerAddons = null
        currentAddonKey = ""
        warmupSyncFrames = 2

        worldShader = ShaderProgram(ShaderProgram.WORLD_VERTEX_SHADER, ShaderProgram.WORLD_FRAGMENT_SHADER)
        skyShader = ShaderProgram(ShaderProgram.SKY_VERTEX_SHADER, ShaderProgram.SKY_FRAGMENT_SHADER)
        vehicleCache = GlbVehicleCache(context)

        skyCubeMesh = buildSkyCube()
        shadowDiscMesh = buildShadowDisc()
        showroomFloorMeshes = ShowroomEnvironment.entries.associateWith { buildShowroomFloor(it) }
        showroomTurntableMesh = buildShowroomTurntable()
        pedestrianMesh = buildPedestrianMesh()
        rainDropMesh = buildRainMesh()
        wiperMesh = buildWiperMesh()
        sparkParticleMesh = buildSparkParticleMesh()
        smokeParticleMesh = buildSmokeParticleMesh()
        lastTimeNs = System.nanoTime()
        startWorldPrepIfNeeded()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        warmupSyncFrames = maxOf(warmupSyncFrames, 2)
    }

    private data class ShowroomLightingProfile(
        val skyZenith: Vec3,
        val skyHorizon: Vec3,
        val sunDir: Vec3,
        val sunColor: Vec3,
        val groundColor: Vec3,
        val studioFill: Float
    )

    private fun lightingForShowroom(env: ShowroomEnvironment): ShowroomLightingProfile = when (env) {
        ShowroomEnvironment.LUXURY_INDOOR -> ShowroomLightingProfile(
            skyZenith = Vec3(0.36f, 0.41f, 0.52f),
            skyHorizon = Vec3(0.68f, 0.72f, 0.80f),
            sunDir = Vec3(0.40f, 0.86f, 0.35f),
            sunColor = Vec3(1.18f, 1.15f, 1.10f),
            groundColor = Vec3(0.38f, 0.41f, 0.46f),
            studioFill = 0.82f
        )
        ShowroomEnvironment.GLASS_PAVILION -> ShowroomLightingProfile(
            skyZenith = Vec3(0.42f, 0.68f, 0.94f),
            skyHorizon = Vec3(0.80f, 0.89f, 0.97f),
            sunDir = Vec3(0.45f, 0.84f, 0.32f),
            sunColor = Vec3(1.22f, 1.20f, 1.16f),
            groundColor = Vec3(0.46f, 0.50f, 0.55f),
            studioFill = 0.88f
        )
        ShowroomEnvironment.MOTORSPORT_WORKSHOP -> ShowroomLightingProfile(
            skyZenith = Vec3(0.28f, 0.34f, 0.44f),
            skyHorizon = Vec3(0.56f, 0.62f, 0.71f),
            sunDir = Vec3(0.30f, 0.90f, 0.32f),
            sunColor = Vec3(1.15f, 1.16f, 1.18f),
            groundColor = Vec3(0.34f, 0.38f, 0.44f),
            studioFill = 0.80f
        )
        ShowroomEnvironment.UNDERGROUND_GARAGE -> ShowroomLightingProfile(
            skyZenith = Vec3(0.20f, 0.25f, 0.35f),
            skyHorizon = Vec3(0.40f, 0.47f, 0.58f),
            sunDir = Vec3(0.36f, 0.88f, 0.30f),
            sunColor = Vec3(1.18f, 1.16f, 1.14f),
            groundColor = Vec3(0.30f, 0.35f, 0.42f),
            studioFill = 0.78f
        )
        ShowroomEnvironment.OUTDOOR_DISPLAY -> ShowroomLightingProfile(
            skyZenith = Vec3(0.24f, 0.54f, 0.92f),
            skyHorizon = Vec3(0.72f, 0.84f, 0.96f),
            sunDir = Vec3(0.52f, 0.78f, 0.36f),
            sunColor = Vec3(1.20f, 1.16f, 1.10f),
            groundColor = Vec3(0.42f, 0.45f, 0.46f),
            studioFill = 0.65f
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = ((now - lastTimeNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastTimeNs = now
        blinkClock += rawDt

        val scene = onFrameTick(rawDt)
        if (!scene.renderViewportVisible) {
            wasInGarage = false
            GLES30.glClearColor(0.08f, 0.10f, 0.14f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }

        val isWarmupFrame = warmupSyncFrames > 0
        if (isWarmupFrame) {
            warmupSyncFrames--
        }

        if (scene.isInGarageShowroom && !wasInGarage) {
            turntableAngleDeg = 0f
        }
        wasInGarage = scene.isInGarageShowroom

        if (scene.isInGarageShowroom && scene.garageTurntableSpinning) {
            turntableAngleDeg = (turntableAngleDeg + rawDt * 14f) % 360f
        }

        if (scene.garageRetryNonce != lastRetryNonce) {
            lastRetryNonce = scene.garageRetryNonce
            vehicleCache.clearFailure(scene.spec.assetPath)
        }

        var loadedGlbThisFrame = false
        val playerAsset: GpuVehicleAsset? = run {
            val cached = vehicleCache.getCached(scene.spec.assetPath)
            if (cached != null) {
                ensurePlayerVehicleAssetsSafe(scene.spec, scene.customization).getOrNull()
            } else if (!isWarmupFrame) {
                loadedGlbThisFrame = true
                ensurePlayerVehicleAssetsSafe(scene.spec, scene.customization).getOrNull()
            } else {
                activePlayerAsset
            }
        }

        val env = scene.environment
        val studio = lightingForShowroom(scene.settings.showroomEnvironment)
        val skyZenith = if (scene.isInGarageShowroom) studio.skyZenith else env.skyZenithColor()
        val skyHorizon = if (scene.isInGarageShowroom) studio.skyHorizon else env.skyHorizonColor()
        val sunDir = if (scene.isInGarageShowroom) studio.sunDir else env.sunDirection()
        val sunColor = if (scene.isInGarageShowroom) studio.sunColor else env.sunColor()
        val night = 0.0f

        GLES30.glClearColor(skyHorizon.x, skyHorizon.y, skyHorizon.z, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        updateCamera(scene, playerAsset, rawDt)

        val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        val baseFov = when {
            scene.cameraMode == CameraMode.COCKPIT -> 68f
            scene.isInGarageShowroom && scene.garageCameraPreset == GarageCameraPreset.INTERIOR -> 64f
            scene.isInGarageShowroom -> 46f
            else -> 56f + (scene.player.speedKmh / 350f) * 10f
        }
        val fov = (baseFov + scene.settings.cameraFovOffset).coerceIn(45f, 88f)
        val farPlane = if (scene.isInGarageShowroom) 140f else scene.settings.graphicsPreset.drawDistance.coerceIn(320f, 1300f)
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.18f, farPlane)
        Matrix.setLookAtM(
            viewMatrix, 0,
            camPos.x, camPos.y, camPos.z,
            camLook.x, camLook.y, camLook.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Draw Sky Dome / Studio Environment Backdrop
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        val viewNoTrans = viewMatrix.copyOf()
        viewNoTrans[12] = 0f; viewNoTrans[13] = 0f; viewNoTrans[14] = 0f
        Matrix.multiplyMM(viewProjNoTrans, 0, projMatrix, 0, viewNoTrans, 0)
        skyShader.use()
        GLES30.glUniformMatrix4fv(skyShader.uniformLocation("uViewProjNoTrans"), 1, false, viewProjNoTrans, 0)
        GLES30.glUniform3f(skyShader.uniformLocation("uSkyZenith"), skyZenith.x, skyZenith.y, skyZenith.z)
        GLES30.glUniform3f(skyShader.uniformLocation("uSkyHorizon"), skyHorizon.x, skyHorizon.y, skyHorizon.z)
        GLES30.glUniform3f(skyShader.uniformLocation("uSunDir"), sunDir.x, sunDir.y, sunDir.z)
        GLES30.glUniform3f(skyShader.uniformLocation("uSunColor"), sunColor.x, sunColor.y, sunColor.z)
        GLES30.glUniform1f(skyShader.uniformLocation("uNightFactor"), night)
        GLES30.glUniform1f(skyShader.uniformLocation("uCloudFactor"), if (scene.isInGarageShowroom) 0f else 0.05f)
        skyCubeMesh.draw()
        GLES30.glDepthFunc(GLES30.GL_LESS)

        // 2. Draw World or Dedicated Luxury Showroom
        worldShader.use()
        GLES30.glUniformMatrix4fv(worldShader.uniformLocation("uViewProj"), 1, false, viewProjMatrix, 0)
        GLES30.glUniform3f(worldShader.uniformLocation("uCameraPos"), camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(worldShader.uniformLocation("uSunDir"), sunDir.x, sunDir.y, sunDir.z)
        GLES30.glUniform3f(worldShader.uniformLocation("uSunColor"), sunColor.x, sunColor.y, sunColor.z)
        GLES30.glUniform3f(worldShader.uniformLocation("uSkyColor"), skyHorizon.x, skyHorizon.y, skyHorizon.z)
        val gCol = if (scene.isInGarageShowroom) studio.groundColor else Vec3(0.25f, 0.28f, 0.31f)
        GLES30.glUniform3f(worldShader.uniformLocation("uGroundColor"), gCol.x, gCol.y, gCol.z)
        GLES30.glUniform3f(worldShader.uniformLocation("uFogColor"), skyHorizon.x, skyHorizon.y, skyHorizon.z)
        GLES30.glUniform1f(worldShader.uniformLocation("uFogDensity"), if (scene.isInGarageShowroom) 0.0045f else 0.00038f)
        GLES30.glUniform1f(
            worldShader.uniformLocation("uWetness"),
            if (scene.isInGarageShowroom && scene.settings.reflectionsEnabled) 0.78f else 0f
        )
        GLES30.glUniform1f(worldShader.uniformLocation("uNightFactor"), 0f)
        GLES30.glUniform1f(worldShader.uniformLocation("uStudioFill"), if (scene.isInGarageShowroom) studio.studioFill else 0f)

        // Bind sampler texture slots once
        GLES30.glUniform1i(worldShader.uniformLocation("uBaseTex"), 0)
        GLES30.glUniform1i(worldShader.uniformLocation("uOrmTex"), 1)
        GLES30.glUniform1i(worldShader.uniformLocation("uNormalTex"), 2)

        val p = scene.player
        val effectiveYawRad = if (scene.isInGarageShowroom) turntableAngleDeg * MathUtils.DEG_TO_RAD else p.yawRad
        val pFx = sin(effectiveYawRad); val pFz = cos(effectiveYawRad)
        val hlActive = (scene.headlightsOn || night > 0.45f || scene.isInGarageShowroom) && !p.damage.headlightBroken
        val hlStrength = when {
            !hlActive -> 0f
            scene.highBeamsOn -> 1.85f
            scene.isInGarageShowroom -> 0.55f
            else -> 1.25f
        }
        val hlColor = scene.customization.headlightStyle
        GLES30.glUniform3f(worldShader.uniformLocation("uHeadlightPos"), p.x + pFx * 2.1f, p.y + 0.7f, p.z + pFz * 2.1f)
        GLES30.glUniform3f(worldShader.uniformLocation("uHeadlightDir"), pFx, -0.09f, pFz)
        GLES30.glUniform3f(worldShader.uniformLocation("uHeadlightColor"), hlColor.r, hlColor.g, hlColor.b)
        GLES30.glUniform1f(worldShader.uniformLocation("uHeadlightStrength"), hlStrength)

        clearOverrides()
        clearPbrTextures()
        GLES30.glUniform1f(worldShader.uniformLocation("uDamageFactor"), 0f)
        GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), 0f)

        if (scene.isInGarageShowroom) {
            MathUtils.setTransform(modelMatrix, p.x, p.y - 0.105f, p.z)
            uploadModelMatrix()
            (showroomFloorMeshes[scene.settings.showroomEnvironment] ?: showroomFloorMeshes.values.first()).draw()

            MathUtils.setTransform(modelMatrix, p.x, p.y - 0.045f, p.z, yawDeg = turntableAngleDeg)
            uploadModelMatrix()
            showroomTurntableMesh.draw()

            if (playerAsset != null) {
                drawPlayerVehicle(scene, playerAsset)
            }
            return
        }

        // During SurfaceSyncGroup warmup frames, return immediately after drawing the sky dome
        // so the SurfaceView transaction completes in < 5ms.
        if (isWarmupFrame) {
            return
        }

        // Progressive world upload (2 pre-packed buffers per frame, ~1-2ms/frame)
        progressWorldMeshUpload()

        MathUtils.setTransform(modelMatrix, 0f, 0f, 0f)
        uploadModelMatrix()
        uploadTerrainMesh?.draw()
        uploadRoadMesh?.draw()
        uploadOceanMesh?.draw()
        uploadBuildingsMesh?.draw()
        uploadPropsMesh?.draw()

        // Streetlamps near camera (daytime only: posts visible, bulbs unlit)
        drawNearbyStreetlamps(lightsActive = false, farPlane)

        // Next Race / Mission Checkpoint
        val cpMesh = uploadCheckpointMesh
        if (cpMesh != null) {
            scene.nextCheckpoint?.let { (cx, cz) ->
                val cy = world.getTerrainHeight(cx, cz)
                MathUtils.setTransform(modelMatrix, cx, cy, cz, yawDeg = (blinkClock * 35f) % 360f)
                uploadModelMatrix()
                cpMesh.draw()
            }
        }

        // Player Vehicle (Real GLB)
        if (playerAsset != null) {
            drawPlayerVehicle(scene, playerAsset)
        }

        // AI Racers (Real GLB, staggered 1 uncached GLB load per frame)
        for (ai in scene.aiRacers) {
            if (MathUtils.distXZ(ai.x, ai.z, camPos.x, camPos.z) > farPlane) continue
            val didLoad = drawAiCar(ai, scene.settings.shadowsEnabled, allowLoad = !loadedGlbThisFrame)
            if (didLoad) loadedGlbThisFrame = true
        }

        // Traffic Vehicles (Real GLBs, staggered 1 uncached GLB load per frame)
        for (tv in scene.traffic) {
            if (MathUtils.distXZ(tv.x, tv.z, camPos.x, camPos.z) > farPlane * 0.75f) continue
            val didLoad = drawTrafficCar(tv, scene.settings.shadowsEnabled, allowLoad = !loadedGlbThisFrame)
            if (didLoad) loadedGlbThisFrame = true
        }

        // On-foot player character if exited vehicle
        if (scene.onFootMode) {
            clearPbrTextures()
            clearOverrides()
            val fy = world.getTerrainHeight(scene.footX, scene.footZ)
            MathUtils.setTransform(modelMatrix, scene.footX, fy, scene.footZ, yawDeg = scene.footYawRad * MathUtils.RAD_TO_DEG)
            uploadModelMatrix()
            pedestrianMesh.draw()
        }

        // Crash / scrape spark & smoke particle effects
        updateAndDrawImpactParticles(scene, rawDt)
    }

    private fun drawPlayerVehicle(scene: RenderSceneSnapshot, asset: GpuVehicleAsset) {
        val p = scene.player
        val custom = scene.customization
        val spec = scene.spec
        val isShowroom = scene.isInGarageShowroom
        val yawDeg = if (isShowroom) turntableAngleDeg else p.yawRad * MathUtils.RAD_TO_DEG
        val baseY = if (isShowroom) p.y - asset.minBounds.y.coerceIn(-0.4f, 0.25f) else p.y
        val pitchDeg = if (isShowroom) 0f else p.pitchDeg
        val rollDeg = if (isShowroom) 0f else p.rollDeg

        if (scene.settings.shadowsEnabled || isShowroom) {
            clearPbrTextures()
            clearOverrides()
            MathUtils.setTransform(
                modelMatrix,
                p.x, p.y + 0.015f, p.z,
                yawDeg = yawDeg,
                sx = asset.boundWidth * 0.58f, sy = 1f, sz = asset.boundLength * 0.54f
            )
            uploadModelMatrix()
            shadowDiscMesh.draw()
        }

        val avgSus = if (isShowroom) 0.05f else (p.suspensionCompressFL + p.suspensionCompressFR + p.suspensionCompressRL + p.suspensionCompressRR) * 0.25f
        val bodyDropY = -(avgSus - 0.05f)
        MathUtils.setTransform(
            modelMatrix,
            p.x, baseY + bodyDropY, p.z,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            rollDeg = rollDeg
        )
        uploadModelMatrix()

        val c = custom.paintColorHex
        val pr = ((c shr 16) and 0xFF) / 255f
        val pg = ((c shr 8) and 0xFF) / 255f
        val pb = (c and 0xFF) / 255f
        val isStockFactoryPaint = custom.paintColorHex == spec.defaultColorHex && custom.paintFinish == PaintFinish.METALLIC
        val damageFactor = if (isShowroom) 0f else (1f - p.damage.overallCondition()).coerceIn(0f, 1f)

        GLES30.glUniform1f(worldShader.uniformLocation("uDamageFactor"), damageFactor)

        // 1. Body Paint
        for (prim in asset.bodyPaint) {
            bindPrimitiveTextures(prim)
            if (!isStockFactoryPaint) {
                val mode = if (prim.baseTexGlId > 0) 2f else 1f
                setColorOverride(pr, pg, pb, 1f, custom.paintFinish.metallic, custom.paintFinish.roughness, mode)
            } else {
                clearOverrides()
            }
            prim.mesh.draw()
        }
        clearOverrides()

        // 2. Body Trim & Interior
        for (prim in asset.bodyTrim) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }
        GLES30.glUniform1f(worldShader.uniformLocation("uDamageFactor"), 0f)

        // Optional aftermarket spoiler
        playerAddons?.spoiler?.let { spoilerMesh ->
            clearPbrTextures()
            spoilerMesh.draw()
        }

        // 3. Headlights & Taillights
        val lightsOn = scene.headlightsOn
        val hlEmissive = if (lightsOn && !p.damage.headlightBroken) 1.15f else 0f
        if (asset.headlights.isNotEmpty()) {
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), hlEmissive)
            for (prim in asset.headlights) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), 0f)
        } else if (hlEmissive > 0f) {
            clearPbrTextures()
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), hlEmissive)
            playerAddons?.headlightGlow?.draw()
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), 0f)
        }

        val tlEmissive = when {
            p.isBraking -> 1.40f
            lightsOn -> 0.55f
            else -> 0f
        }
        if (asset.taillights.isNotEmpty()) {
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), tlEmissive)
            if (tlEmissive > 0f) {
                setColorOverride(1f, 0.08f, 0.06f, 1f, 0.1f, 0.15f, mode = 2f)
            } else if (custom.smokedTaillights) {
                setColorOverride(0.18f, 0.05f, 0.05f, 1f, 0.15f, 0.25f, mode = 2f)
            }
            for (prim in asset.taillights) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
            clearOverrides()
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), 0f)
        } else if (tlEmissive > 0f) {
            clearPbrTextures()
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), tlEmissive)
            playerAddons?.taillightGlow?.draw()
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), 0f)
        }

        // 4. Cockpit Dashboard & Animated Steering Wheel
        val inCockpitView = scene.cameraMode == CameraMode.COCKPIT ||
            (isShowroom && scene.garageCameraPreset == GarageCameraPreset.INTERIOR)
        val swSteerDeg = p.steerAngleRad * MathUtils.RAD_TO_DEG * 3.2f
        if (inCockpitView && asset.dashboardAnchor != null) {
            val dashAsset = vehicleCache.getSharedDashboard()
            val da = asset.dashboardAnchor
            val ds = asset.dashboardScale
            MathUtils.setTransform(
                modelMatrix,
                p.x, baseY + bodyDropY, p.z,
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                rollDeg = rollDeg
            )
            Matrix.translateM(modelMatrix, 0, da.x, da.y, da.z)
            Matrix.scaleM(modelMatrix, 0, ds.x, ds.y, ds.z)
            uploadModelMatrix()
            for (prim in dashAsset.bodyTrim) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
        }

        if (inCockpitView || asset.steeringWheel.isNotEmpty()) {
            val pivot = asset.steeringPivot
            MathUtils.setTransform(
                modelMatrix,
                p.x, baseY + bodyDropY, p.z,
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                rollDeg = rollDeg
            )
            Matrix.translateM(modelMatrix, 0, pivot.x, pivot.y, pivot.z)
            if (asset.steeringWheel.isEmpty()) {
                Matrix.rotateM(modelMatrix, 0, -22f, 1f, 0f, 0f)
            }
            Matrix.rotateM(modelMatrix, 0, swSteerDeg, 0f, 0f, 1f)
            uploadModelMatrix()

            val swPrims = if (asset.steeringWheel.isNotEmpty()) {
                asset.steeringWheel
            } else {
                val racing = spec.category == VehicleCategory.HYPERCAR ||
                    spec.category == VehicleCategory.SPORTS ||
                    spec.id == "apex_rally_sti" ||
                    spec.id == "dune_striker_buggy"
                vehicleCache.getSharedSteeringWheel(racing).bodyTrim
            }
            for (prim in swPrims) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
        }

        // 5. Glass (skip opaque greenhouse glass inside COCKPIT/INTERIOR so dashboard stays unobstructed)
        val hasTransparentGlass = asset.glass.any { it.material.isBlendAlpha }
        if (!inCockpitView) {
            if (hasTransparentGlass) {
                GLES30.glDepthMask(false)
                val tintAlpha = (0.36f + custom.windowTint * 0.48f).coerceIn(0.32f, 0.88f)
                setColorOverride(0.05f, 0.08f, 0.12f, tintAlpha, 0.85f, 0.06f, mode = 1f)
            } else if (custom.windowTint > 0.65f) {
                setColorOverride(0.08f, 0.10f, 0.14f, 1f, 0.75f, 0.08f, mode = 2f)
            }
            MathUtils.setTransform(
                modelMatrix,
                p.x, baseY + bodyDropY, p.z,
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                rollDeg = rollDeg
            )
            uploadModelMatrix()
            for (prim in asset.glass) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
            if (hasTransparentGlass) {
                GLES30.glDepthMask(true)
            }
            clearOverrides()
        }

        // 6. 4 Individual Articulated Wheels (using exact GLB anchor coordinates + spoke orientation)
        val wheelSpinDeg = p.wheelRotationRad * MathUtils.RAD_TO_DEG
        val frontSteerDeg = p.steerAngleRad * MathUtils.RAD_TO_DEG
        val useOffroadWheels = spec.isOffroadTires || custom.wheelStyle == WheelStyle.RALLY_BEADLOCK
        val wc = custom.wheelColorHex
        val customRim = wc != 0xFFD0D7E2L
        val wr = ((wc shr 16) and 0xFF) / 255f
        val wg = ((wc shr 8) and 0xFF) / 255f
        val wb = (wc and 0xFF) / 255f

        for (w in asset.wheels) {
            val isFront = w.name == "WheelFL" || w.name == "WheelFR"
            val wComp = when (w.name) {
                "WheelFL" -> p.suspensionCompressFL
                "WheelFR" -> p.suspensionCompressFR
                "WheelRL" -> p.suspensionCompressRL
                else -> p.suspensionCompressRR
            }
            val steerDeg = if (isFront && !isShowroom) frontSteerDeg else 0f
            val wheelDeltaY = if (isShowroom) 0f else -(wComp - 0.05f) * 0.25f

            // 1. Stationary brake assembly (disc & caliper) mounted on suspension upright (steers but does not spin with wheel)
            MathUtils.setTransform(modelMatrix, p.x, baseY + wheelDeltaY, p.z, yawDeg = yawDeg)
            Matrix.translateM(modelMatrix, 0, w.x, w.y, w.z)
            if (steerDeg != 0f) Matrix.rotateM(modelMatrix, 0, steerDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, w.scaleX * 0.72f, w.scaleY * 0.72f, w.scaleZ * 0.72f)
            uploadModelMatrix()
            setColorOverride(0.42f, 0.45f, 0.50f, 1f, 0.85f, 0.32f, mode = 1f)
            shadowDiscMesh.draw()
            clearOverrides()

            // 2. Rotating wheel assembly (tyre + rim)
            MathUtils.setTransform(modelMatrix, p.x, baseY + wheelDeltaY, p.z, yawDeg = yawDeg)
            Matrix.translateM(modelMatrix, 0, w.x, w.y, w.z)
            if (steerDeg != 0f) Matrix.rotateM(modelMatrix, 0, steerDeg, 0f, 1f, 0f)

            if (w.embeddedPrimitives.isNotEmpty()) {
                Matrix.rotateM(modelMatrix, 0, wheelSpinDeg, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, w.scaleX, w.scaleY, w.scaleZ)
                uploadModelMatrix()
                for (prim in w.embeddedPrimitives) {
                    bindPrimitiveTextures(prim)
                    if (customRim && prim.material.name == "mat_rim") {
                        setColorOverride(wr, wg, wb, 1f, 0.90f, 0.18f, mode = 1f)
                    } else if (prim.material.name.contains("tire") || prim.material.name.contains("rubber")) {
                        setColorOverride(0.09f, 0.10f, 0.11f, 1f, 0.0f, 0.88f, mode = 1f)
                    } else {
                        clearOverrides()
                    }
                    prim.mesh.draw()
                }
                clearOverrides()
            } else {
                // wheel_street spokes face +X (flip right side x<0); wheel_offroad spokes face -X (flip left side x>0)
                val flip180 = if (useOffroadWheels) w.x > 0f else w.x < 0f
                if (flip180) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
                val spinSign = if (flip180) -1f else 1f
                Matrix.rotateM(modelMatrix, 0, wheelSpinDeg * spinSign, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, w.scaleX, w.scaleY, w.scaleZ)
                uploadModelMatrix()

                val sharedWheel = vehicleCache.getSharedWheel(useOffroadWheels)
                // Professional matte rubber tyre (bodyTrim)
                setColorOverride(0.09f, 0.10f, 0.11f, 1f, 0.0f, 0.88f, mode = 1f)
                for (prim in sharedWheel.bodyTrim) {
                    bindPrimitiveTextures(prim)
                    prim.mesh.draw()
                }
                clearOverrides()

                // Professional polished alloy rim & spokes (bodyPaint)
                for (prim in sharedWheel.bodyPaint) {
                    bindPrimitiveTextures(prim)
                    if (customRim) {
                        val mode = if (prim.baseTexGlId > 0) 2f else 1f
                        setColorOverride(wr, wg, wb, 1f, 0.90f, 0.18f, mode)
                    } else {
                        setColorOverride(0.85f, 0.88f, 0.92f, 1f, 0.92f, 0.16f, mode = 1f)
                    }
                    prim.mesh.draw()
                }
                clearOverrides()
            }
        }
        clearPbrTextures()
        clearOverrides()
    }

    private fun drawTrafficCar(tv: TrafficAgent, drawShadow: Boolean, allowLoad: Boolean): Boolean {
        val isTaxi = tv.kind == TrafficVehicleKind.SEDAN && (tv.id % 4 == 0)
        val wasCached = when {
            tv.kind.isTruck -> trafficVanAsset != null
            isTaxi -> trafficTaxiAsset != null
            else -> trafficSedanAsset != null
        }
        val asset = when {
            tv.kind.isTruck -> tryGetTrafficVanAsset(allowLoad)
            isTaxi -> tryGetTrafficTaxiAsset(allowLoad)
            else -> tryGetTrafficSedanAsset(allowLoad)
        } ?: return false
        val didLoadNew = !wasCached
        val yawDeg = tv.yawRad * MathUtils.RAD_TO_DEG
        val scale = if (tv.kind == TrafficVehicleKind.BUS) 1.16f else 1.0f

        if (drawShadow) {
            clearPbrTextures()
            clearOverrides()
            MathUtils.setTransform(
                modelMatrix, tv.x, tv.y + 0.04f, tv.z,
                yawDeg = yawDeg,
                sx = if (tv.kind.isTruck) 1.25f else 1.02f,
                sy = 1f,
                sz = if (tv.kind.isTruck) 2.75f else 2.20f
            )
            uploadModelMatrix()
            shadowDiscMesh.draw()
        }

        MathUtils.setTransform(modelMatrix, tv.x, tv.y, tv.z, yawDeg = yawDeg, sx = scale, sy = scale, sz = scale)
        uploadModelMatrix()

        // Tinted paint for sedans/vans, authentic yellow taxi livery when isTaxi
        for (prim in asset.bodyPaint) {
            bindPrimitiveTextures(prim)
            if (!isTaxi) {
                setColorOverride(tv.colorR, tv.colorG, tv.colorB, 1f, 0.55f, 0.25f, mode = 2f)
            } else {
                clearOverrides()
            }
            prim.mesh.draw()
        }
        clearOverrides()

        for (prim in asset.bodyTrim) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }
        for (prim in asset.glass) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }
        if (tv.braking) {
            GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), 1.2f)
            setColorOverride(1f, 0.08f, 0.06f, 1f, 0.1f, 0.15f, mode = 2f)
        }
        for (prim in asset.taillights) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }
        clearOverrides()
        GLES30.glUniform1f(worldShader.uniformLocation("uEmissiveBoost"), 0f)

        val sharedWheel = vehicleCache.getSharedWheel(false)
        val spinDeg = (blinkClock * tv.speedMs / 0.34f) * MathUtils.RAD_TO_DEG
        for (w in asset.wheels) {
            val flip180 = w.x < 0f
            MathUtils.setTransform(modelMatrix, tv.x, tv.y, tv.z, yawDeg = yawDeg, sx = scale, sy = scale, sz = scale)
            Matrix.translateM(modelMatrix, 0, w.x, w.y, w.z)
            if (flip180) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, spinDeg * (if (flip180) -1f else 1f), 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, w.scaleX, w.scaleY, w.scaleZ)
            uploadModelMatrix()
            for (prim in sharedWheel.bodyTrim) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
            for (prim in sharedWheel.bodyPaint) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
        }
        clearPbrTextures()
        clearOverrides()
        return didLoadNew
    }

    private fun drawAiCar(ai: AiRacerState, drawShadow: Boolean, allowLoad: Boolean): Boolean {
        val wasCached = aiRacerAsset != null
        val racerAsset = tryGetAiRacerAsset(allowLoad) ?: return false
        val didLoadNew = !wasCached

        val yawDeg = ai.yawRad * MathUtils.RAD_TO_DEG
        if (drawShadow) {
            clearPbrTextures()
            clearOverrides()
            MathUtils.setTransform(modelMatrix, ai.x, ai.y + 0.04f, ai.z, yawDeg = yawDeg, sx = 1.15f, sy = 1f, sz = 2.3f)
            uploadModelMatrix()
            shadowDiscMesh.draw()
        }

        val c = ai.colorHex
        val r = ((c shr 16) and 0xFF) / 255f
        val g = ((c shr 8) and 0xFF) / 255f
        val b = (c and 0xFF) / 255f
        MathUtils.setTransform(modelMatrix, ai.x, ai.y, ai.z, yawDeg = yawDeg)
        uploadModelMatrix()

        for (prim in racerAsset.bodyPaint) {
            bindPrimitiveTextures(prim)
            setColorOverride(r, g, b, 1f, 0.80f, 0.16f, mode = 2f)
            prim.mesh.draw()
        }
        clearOverrides()
        for (prim in racerAsset.bodyTrim) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }
        for (prim in racerAsset.glass) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }
        for (prim in racerAsset.headlights) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }
        for (prim in racerAsset.taillights) {
            bindPrimitiveTextures(prim)
            prim.mesh.draw()
        }

        val sharedWheel = vehicleCache.getSharedWheel(false)
        val spinDeg = (blinkClock * ai.speedMs / 0.35f) * MathUtils.RAD_TO_DEG
        for (w in racerAsset.wheels) {
            val flip180 = w.x < 0f
            MathUtils.setTransform(modelMatrix, ai.x, ai.y, ai.z, yawDeg = yawDeg)
            Matrix.translateM(modelMatrix, 0, w.x, w.y, w.z)
            if (flip180) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, spinDeg * (if (flip180) -1f else 1f), 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, w.scaleX, w.scaleY, w.scaleZ)
            uploadModelMatrix()
            for (prim in sharedWheel.bodyTrim) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
            for (prim in sharedWheel.bodyPaint) {
                bindPrimitiveTextures(prim)
                prim.mesh.draw()
            }
        }
        clearPbrTextures()
        clearOverrides()
        return didLoadNew
    }

    private fun drawNearbyStreetlamps(lightsActive: Boolean, farPlane: Float) {
        val postMesh = uploadLampPostMesh ?: return
        val bulbMesh = uploadLampBulbMesh ?: return
        val cullDist = minOf(farPlane * 0.55f, 340f)
        for (seg in world.segments) {
            if (!seg.hasStreetlights) continue
            val a = world.nodes[seg.fromId] ?: continue
            val b = world.nodes[seg.toId] ?: continue
            val midX = (a.x + b.x) * 0.5f
            val midZ = (a.z + b.z) * 0.5f
            if (MathUtils.distXZ(midX, midZ, camPos.x, camPos.z) > cullDist) continue

            val lx = a.x + (b.x - a.x) * 0.35f + 10f
            val lz = a.z + (b.z - a.z) * 0.35f
            val ly = world.getTerrainHeight(lx, lz)
            MathUtils.setTransform(modelMatrix, lx, ly, lz)
            uploadModelMatrix()
            postMesh.draw()
            if (lightsActive) {
                bulbMesh.draw()
            }
        }
    }

    private fun drawRainParticles(intensity: Float) {
        val count = (intensity * 32).toInt().coerceIn(4, 32)
        for (i in 0 until count) {
            val rx = camPos.x + sin(i * 19.3f + blinkClock * 0.7f) * 18f
            val rz = camPos.z + cos(i * 27.1f + blinkClock * 0.5f) * 18f
            val ry = camPos.y + 4f - ((blinkClock * 22f + i * 1.3f) % 10f)
            MathUtils.setTransform(modelMatrix, rx, ry, rz)
            uploadModelMatrix()
            rainDropMesh.draw()
        }
    }

    private fun drawCockpitWiper(scene: RenderSceneSnapshot) {
        val p = scene.player
        val wipeDeg = sin(scene.environment.wiperPhase) * 38f
        MathUtils.setTransform(
            modelMatrix,
            p.x, p.y + scene.spec.bodyHeight * 0.58f, p.z,
            yawDeg = p.yawRad * MathUtils.RAD_TO_DEG
        )
        Matrix.translateM(modelMatrix, 0, 0f, 0f, scene.spec.bodyLength * 0.22f)
        Matrix.rotateM(modelMatrix, 0, wipeDeg, 0f, 0f, 1f)
        uploadModelMatrix()
        wiperMesh.draw()
    }

    private fun updateCamera(scene: RenderSceneSnapshot, asset: GpuVehicleAsset?, dt: Float) {
        val p = scene.player
        val targetX = if (scene.onFootMode) scene.footX else p.x
        val targetY = if (scene.onFootMode) world.getTerrainHeight(scene.footX, scene.footZ) else p.y
        val targetZ = if (scene.onFootMode) scene.footZ else p.z
        val yaw = if (scene.onFootMode) scene.footYawRad else p.yawRad
        val fx = sin(yaw); val fz = cos(yaw)

        val boundW = asset?.boundWidth ?: scene.spec.bodyWidth
        val boundH = asset?.boundHeight ?: scene.spec.bodyHeight
        val boundL = asset?.boundLength ?: scene.spec.bodyLength

        if (scene.isInMainMenuBackdrop) {
            menuOrbitAngle = (menuOrbitAngle + dt * 0.16f) % (2f * PI.toFloat())
            val oy = menuOrbitAngle + scene.garageOrbitYaw * 0.45f
            val op = 0.18f
            val dist = (maxOf(boundL, boundW * 1.4f) * 1.25f).coerceIn(5.0f, 8.2f)
            val rx = cos(oy); val rz = -sin(oy)
            camPos = Vec3(
                p.x + sin(oy) * cos(op) * dist,
                p.y + 0.72f + sin(op) * dist,
                p.z + cos(oy) * cos(op) * dist
            )
            camLook = Vec3(p.x - rx * 0.65f, p.y + boundH * 0.42f, p.z - rz * 0.65f)
            return
        }

        if (scene.isInGarageShowroom || scene.cameraMode == CameraMode.GARAGE_ORBIT) {
            val turntableRad = turntableAngleDeg * MathUtils.DEG_TO_RAD
            if (scene.garageCameraPreset == GarageCameraPreset.INTERIOR) {
                val pivot = asset?.steeringPivot ?: GlbVec3(-0.34f, 0.78f, 0.42f)
                val baseY = p.y - (asset?.minBounds?.y?.coerceIn(-0.4f, 0.25f) ?: 0f)
                // Passenger-side cockpit vantage looking toward steering wheel & instrument cluster
                val localCamX = 0.36f
                val localCamY = (pivot.y + 0.20f).coerceIn(boundH * 0.56f, boundH * 0.85f)
                val localCamZ = pivot.z - 0.62f
                val localLookX = pivot.x * 0.45f
                val localLookY = pivot.y - 0.06f
                val localLookZ = pivot.z + 0.58f

                val s = sin(turntableRad); val c = cos(turntableRad)
                camPos = Vec3(
                    p.x + localCamX * c + localCamZ * s,
                    baseY + localCamY,
                    p.z - localCamX * s + localCamZ * c
                )
                camLook = Vec3(
                    p.x + localLookX * c + localLookZ * s,
                    baseY + localLookY,
                    p.z - localLookX * s + localLookZ * c
                )
                return
            }

            // Lock Front/Rear/Side/3-4 relative to vehicle's turntable rotation and scale by vehicle bounds
            val oy = turntableRad + scene.garageOrbitYaw
            val op = scene.garageOrbitPitch.coerceIn(0.04f, 0.98f)
            val extent = maxOf(boundL, boundW * 1.40f, boundH * 1.95f)
            val autoBaseDist = (extent * 1.24f).coerceIn(4.4f, 7.6f)
            val customizeFactor = if (scene.garageCustomizeCloseUp) 0.82f else 1.0f
            val dist = (autoBaseDist * scene.garageOrbitDist * customizeFactor).coerceIn(2.6f, 11.5f)
            val baseY = p.y - (asset?.minBounds?.y?.coerceIn(-0.4f, 0.25f) ?: 0f)
            camPos = Vec3(
                p.x + sin(oy) * cos(op) * dist,
                baseY + boundH * 0.46f + sin(op) * dist,
                p.z + cos(oy) * cos(op) * dist
            )
            // Center vehicle squarely in the unobstructed center showroom viewport
            camLook = Vec3(p.x, baseY + boundH * 0.42f, p.z)
            return
        }

        if (scene.onFootMode) {
            val desired = Vec3(targetX - fx * 4.5f, targetY + 2.2f, targetZ - fz * 4.5f)
            camPos = Vec3.lerp(camPos, desired, (8f * dt).coerceIn(0f, 1f))
            camLook = Vec3(targetX + fx * 6f, targetY + 1.4f, targetZ + fz * 6f)
            return
        }

        val camDistMult = scene.settings.cameraDistance.coerceIn(0.75f, 1.45f)
        val speedShake = if (scene.settings.cameraShakeEnabled && p.speedKmh > 90f) {
            ((p.speedKmh - 90f) / 240f).coerceAtMost(0.055f)
        } else 0f
        val crashShake = if (scene.settings.cameraShakeEnabled && scene.isCrashed && scene.crashTimerSec > 1.15f) {
            ((scene.crashTimerSec - 1.15f) / 0.75f).coerceIn(0f, 1f) * 0.28f
        } else if (scene.settings.cameraShakeEnabled && p.lastImpactIntensity > 0.1f) {
            p.lastImpactIntensity * 0.16f
        } else 0f
        val shakeMag = speedShake + crashShake
        val shakeY = if (shakeMag > 0f) sin(blinkClock * 42f) * shakeMag else 0f
        val shakeX = if (shakeMag > 0f) cos(blinkClock * 33f) * shakeMag * 0.75f else 0f

        when (scene.cameraMode) {
            CameraMode.CHASE -> {
                val speedPull = (p.speedKmh / 240f) * 2.2f
                val d = (6.8f + speedPull) * camDistMult
                val desired = Vec3(p.x - fx * d + shakeX, p.y + 2.45f * camDistMult + shakeY, p.z - fz * d)
                val minTerrainY = world.getTerrainHeight(desired.x, desired.z) + 1.2f
                val clamped = desired.copy(y = maxOf(desired.y, minTerrainY))
                camPos = Vec3.lerp(camPos, clamped, (8.5f * dt).coerceIn(0f, 1f))
                camLook = Vec3(p.x + fx * 8f, p.y + 0.95f, p.z + fz * 8f)
            }
            CameraMode.CLOSE_CHASE -> {
                val d = 4.8f * camDistMult
                val desired = Vec3(p.x - fx * d + shakeX, p.y + 1.80f * camDistMult + shakeY, p.z - fz * d)
                val minTerrainY = world.getTerrainHeight(desired.x, desired.z) + 1.0f
                camPos = Vec3.lerp(camPos, desired.copy(y = maxOf(desired.y, minTerrainY)), (11f * dt).coerceIn(0f, 1f))
                camLook = Vec3(p.x + fx * 10f, p.y + 0.85f, p.z + fz * 10f)
            }
            CameraMode.COCKPIT -> {
                val lx = cos(yaw); val lz = -sin(yaw)
                val pivot = asset?.steeringPivot ?: GlbVec3(-0.34f, 0.78f, 0.42f)
                val eyeX = pivot.x
                val eyeY = (pivot.y + 0.18f).coerceIn(scene.spec.bodyHeight * 0.62f, scene.spec.bodyHeight * 0.84f)
                val eyeZ = pivot.z - 0.36f
                camPos = Vec3(p.x + lx * eyeX + fx * eyeZ, p.y + eyeY + shakeY * 0.4f, p.z + lz * eyeX + fz * eyeZ)
                camLook = Vec3(camPos.x + fx * 22f, camPos.y - 0.85f, camPos.z + fz * 22f)
            }
            CameraMode.HOOD -> {
                val hoodY = (scene.spec.bodyHeight * 0.72f).coerceIn(0.86f, 1.75f)
                camPos = Vec3(p.x + fx * (scene.spec.bodyLength * 0.12f), p.y + hoodY + shakeY * 0.5f, p.z + fz * (scene.spec.bodyLength * 0.12f))
                camLook = Vec3(camPos.x + fx * 20f, camPos.y - 0.55f, camPos.z + fz * 20f)
            }
            CameraMode.BUMPER -> {
                camPos = Vec3(p.x + fx * (scene.spec.bodyLength * 0.49f), p.y + 0.48f + shakeY * 0.5f, p.z + fz * (scene.spec.bodyLength * 0.49f))
                camLook = Vec3(camPos.x + fx * 24f, camPos.y + 0.05f, camPos.z + fz * 24f)
            }
            CameraMode.CINEMATIC -> {
                cinematicAngle = (cinematicAngle + dt * 0.45f) % (2f * PI.toFloat())
                val d = 11f * camDistMult
                val desired = Vec3(p.x + sin(cinematicAngle) * d, p.y + 4.4f, p.z + cos(cinematicAngle) * d)
                camPos = Vec3.lerp(camPos, desired, (5f * dt).coerceIn(0f, 1f))
                camLook = Vec3(p.x, p.y + 0.9f, p.z)
            }
            CameraMode.GARAGE_ORBIT -> {}
        }
    }

    private fun ensurePlayerVehicleAssetsSafe(spec: VehicleSpec, custom: VehicleCustomization): Result<GpuVehicleAsset> {
        val result = vehicleCache.getVehicleSafe(spec.assetPath, spec.isOffroadTires)
        result.onSuccess { asset ->
            activePlayerAsset = asset
            onAssetStatus(false, null)
            val addonKey = "${spec.id}_${custom.spoiler}_${custom.headlightStyle}_${custom.smokedTaillights}"
            if (addonKey != currentAddonKey || playerAddons == null) {
                playerAddons?.dispose()
                playerAddons = VehicleMeshFactory.buildAddonMeshes(spec, custom)
                currentAddonKey = addonKey
            }
        }.onFailure { err ->
            onAssetStatus(false, err.message ?: "Unable to load 3D model for ${spec.name}")
        }
        return result
    }

    private fun bindPrimitiveTextures(prim: GpuPrimitive) {
        val hasBase = prim.baseTexGlId > 0
        GLES30.glUniform1f(worldShader.uniformLocation("uHasBaseTex"), if (hasBase) 1f else 0f)
        if (hasBase) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, prim.baseTexGlId)
        }

        val hasOrm = prim.ormTexGlId > 0
        GLES30.glUniform1f(worldShader.uniformLocation("uHasOrmTex"), if (hasOrm) 1f else 0f)
        if (hasOrm) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, prim.ormTexGlId)
        }

        val hasNorm = prim.normalTexGlId > 0
        GLES30.glUniform1f(worldShader.uniformLocation("uHasNormalTex"), if (hasNorm) 1f else 0f)
        if (hasNorm) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, prim.normalTexGlId)
        }
    }

    private fun clearPbrTextures() {
        GLES30.glUniform1f(worldShader.uniformLocation("uHasBaseTex"), 0f)
        GLES30.glUniform1f(worldShader.uniformLocation("uHasOrmTex"), 0f)
        GLES30.glUniform1f(worldShader.uniformLocation("uHasNormalTex"), 0f)
    }

    private fun uploadModelMatrix() {
        GLES30.glUniformMatrix4fv(worldShader.uniformLocation("uModel"), 1, false, modelMatrix, 0)
        normalMatrix[0] = modelMatrix[0]; normalMatrix[1] = modelMatrix[1]; normalMatrix[2] = modelMatrix[2]
        normalMatrix[3] = modelMatrix[4]; normalMatrix[4] = modelMatrix[5]; normalMatrix[5] = modelMatrix[6]
        normalMatrix[6] = modelMatrix[8]; normalMatrix[7] = modelMatrix[9]; normalMatrix[8] = modelMatrix[10]
        GLES30.glUniformMatrix3fv(worldShader.uniformLocation("uNormalMatrix"), 1, false, normalMatrix, 0)
    }

    private fun setColorOverride(
        r: Float,
        g: Float,
        b: Float,
        a: Float,
        metallic: Float,
        roughness: Float,
        mode: Float = 1f
    ) {
        GLES30.glUniform4f(worldShader.uniformLocation("uColorOverride"), r, g, b, a)
        GLES30.glUniform2f(worldShader.uniformLocation("uMatOverride"), mode, metallic)
        GLES30.glUniform1f(worldShader.uniformLocation("uRoughnessOverride"), roughness)
    }

    private fun clearOverrides() {
        GLES30.glUniform2f(worldShader.uniformLocation("uMatOverride"), 0f, 0f)
    }

    private fun buildSkyCube(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 2f, 2f, 2f, 1f, 1f, 1f)
        return mb.buildGlMesh()
    }

    private fun buildShadowDisc(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 1.8f, 0.02f, 1.8f, 0.02f, 0.02f, 0.03f, a = 0.52f, roughness = 1f)
        return mb.buildGlMesh()
    }

    private fun buildShowroomFloor(env: ShowroomEnvironment): GlMesh {
        val mb = MeshBuilder()
        when (env) {
            ShowroomEnvironment.LUXURY_INDOOR -> {
                // Bright polished pearl-slate marble studio floor + softbox light panels
                mb.addBox(0f, -0.05f, 0f, 48f, 0.1f, 48f, 0.24f, 0.27f, 0.33f, metallic = 0.60f, roughness = 0.14f)
                for (i in -3..3) {
                    val z = i * 4.4f
                    mb.addBox(-10f, 4.4f, z, 0.22f, 0.16f, 3.0f, 0.96f, 0.98f, 1.0f, emissive = 1.25f)
                    mb.addBox(10f, 4.4f, z, 0.22f, 0.16f, 3.0f, 1.0f, 0.92f, 0.76f, emissive = 1.15f)
                    mb.addBox(0f, 5.4f, z, 5.5f, 0.10f, 2.2f, 0.98f, 0.98f, 1.0f, emissive = 1.10f)
                }
            }
            ShowroomEnvironment.GLASS_PAVILION -> {
                // Bright sunlit limestone-terrazzo pavilion floor + brushed steel glass framing columns
                mb.addBox(0f, -0.05f, 0f, 52f, 0.1f, 52f, 0.42f, 0.46f, 0.50f, metallic = 0.40f, roughness = 0.16f)
                for (i in -2..2) {
                    val x = i * 7.5f
                    mb.addBox(x, 3.5f, -13f, 0.35f, 7.0f, 0.35f, 0.74f, 0.80f, 0.86f, metallic = 0.85f, roughness = 0.20f)
                    mb.addBox(x, 3.5f, 13f, 0.35f, 7.0f, 0.35f, 0.74f, 0.80f, 0.86f, metallic = 0.85f, roughness = 0.20f)
                }
                mb.addBox(0f, 6.8f, -13f, 32f, 0.25f, 0.4f, 0.82f, 0.88f, 0.94f, metallic = 0.8f, roughness = 0.22f)
            }
            ShowroomEnvironment.MOTORSPORT_WORKSHOP -> {
                // Crisp titanium garage bay floor with red/cyan pit lane guide stripes & diagnostic gantry
                mb.addBox(0f, -0.05f, 0f, 48f, 0.1f, 48f, 0.22f, 0.25f, 0.30f, metallic = 0.50f, roughness = 0.26f)
                mb.addBox(-4.6f, 0.01f, 0f, 0.22f, 0.02f, 18f, 0.92f, 0.22f, 0.25f, emissive = 0.75f)
                mb.addBox(4.6f, 0.01f, 0f, 0.22f, 0.02f, 18f, 0.05f, 0.86f, 0.96f, emissive = 0.75f)
                mb.addBox(-7.5f, 2.8f, -6f, 0.4f, 5.6f, 0.4f, 0.55f, 0.60f, 0.68f, metallic = 0.75f, roughness = 0.3f)
                mb.addBox(7.5f, 2.8f, -6f, 0.4f, 5.6f, 0.4f, 0.55f, 0.60f, 0.68f, metallic = 0.75f, roughness = 0.3f)
                mb.addBox(0f, 5.4f, -6f, 15.4f, 0.35f, 0.45f, 0.92f, 0.96f, 1.0f, emissive = 1.05f)
            }
            ShowroomEnvironment.UNDERGROUND_GARAGE -> {
                // Polished architectural concrete floor + cyan & amber linear LED ceiling strips
                mb.addBox(0f, -0.05f, 0f, 48f, 0.1f, 48f, 0.18f, 0.21f, 0.26f, metallic = 0.55f, roughness = 0.18f)
                for (i in -2..2) {
                    val z = i * 5.2f
                    mb.addBox(0f, 4.6f, z, 9.5f, 0.14f, 0.32f, 0.25f, 0.90f, 1.0f, emissive = 1.3f)
                    mb.addBox(-8.5f, 2.2f, z, 0.55f, 4.4f, 0.55f, 0.28f, 0.32f, 0.38f, metallic = 0.3f, roughness = 0.55f)
                    mb.addBox(8.5f, 2.2f, z, 0.55f, 4.4f, 0.55f, 0.28f, 0.32f, 0.38f, metallic = 0.3f, roughness = 0.55f)
                }
            }
            ShowroomEnvironment.OUTDOOR_DISPLAY -> {
                // Sunlit travertine concourse plaza with architectural low stone borders
                mb.addBox(0f, -0.05f, 0f, 68f, 0.1f, 68f, 0.46f, 0.45f, 0.42f, metallic = 0.12f, roughness = 0.42f)
                mb.addBox(0f, 0.01f, -9.5f, 18f, 0.22f, 0.5f, 0.72f, 0.70f, 0.66f, metallic = 0.15f, roughness = 0.45f)
                mb.addBox(0f, 0.01f, 9.5f, 18f, 0.22f, 0.5f, 0.72f, 0.70f, 0.66f, metallic = 0.15f, roughness = 0.45f)
            }
        }
        return mb.buildGlMesh()
    }

    private fun buildShowroomTurntable(): GlMesh {
        val mb = MeshBuilder()
        // Brushed titanium podium with crisp luminous cyan & gold perimeter trim
        mb.addBox(0f, 0f, 0f, 6.4f, 0.08f, 6.4f, 0.30f, 0.35f, 0.44f, metallic = 0.85f, roughness = 0.18f)
        mb.addBox(0f, 0.042f, 0f, 6.0f, 0.015f, 6.0f, 0.22f, 0.26f, 0.33f, metallic = 0.65f, roughness = 0.24f)
        mb.addBox(0f, 0.02f, 3.22f, 6.44f, 0.03f, 0.045f, 0.0f, 0.90f, 1.0f, emissive = 1.05f)
        mb.addBox(0f, 0.02f, -3.22f, 6.44f, 0.03f, 0.045f, 0.0f, 0.90f, 1.0f, emissive = 1.05f)
        mb.addBox(3.22f, 0.02f, 0f, 0.045f, 0.03f, 6.44f, 0.95f, 0.76f, 0.30f, emissive = 0.95f)
        mb.addBox(-3.22f, 0.02f, 0f, 0.045f, 0.03f, 6.44f, 0.95f, 0.76f, 0.30f, emissive = 0.95f)
        return mb.buildGlMesh()
    }

    private fun buildPedestrianMesh(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.85f, 0f, 0.45f, 0.9f, 0.28f, 0.18f, 0.45f, 0.78f)
        mb.addBox(0f, 1.52f, 0f, 0.28f, 0.28f, 0.28f, 0.85f, 0.70f, 0.58f)
        mb.addBox(0f, 0.25f, 0f, 0.36f, 0.5f, 0.24f, 0.14f, 0.16f, 0.22f)
        return mb.buildGlMesh()
    }

    private fun buildRainMesh(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 0.025f, 0.95f, 0.025f, 0.75f, 0.85f, 0.96f, a = 0.45f, emissive = 0.25f)
        return mb.buildGlMesh()
    }

    private fun buildWiperMesh(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.24f, 0f, 0.03f, 0.48f, 0.02f, 0.05f, 0.05f, 0.06f)
        return mb.buildGlMesh()
    }

    private fun buildSparkParticleMesh(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 0.11f, 0.11f, 0.18f, 1.0f, 0.68f, 0.14f, emissive = 1.6f)
        return mb.buildGlMesh()
    }

    private fun buildSmokeParticleMesh(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 0.42f, 0.36f, 0.42f, 0.78f, 0.80f, 0.84f, a = 0.68f, roughness = 0.95f)
        return mb.buildGlMesh()
    }

    private fun spawnImpactBurst(x: Float, y: Float, z: Float, yawRad: Float, isCrash: Boolean) {
        val fx = sin(yawRad)
        val fz = cos(yawRad)
        val count = if (isCrash) 22 else 6
        for (i in 0 until count) {
            val pt = impactParticles[particleCursor % impactParticles.size]
            particleCursor++
            val angle = blinkClock * 7.3f + i * 1.17f
            val isSpark = if (isCrash) (i % 3 != 0) else true
            val speed = if (isSpark) (5.5f + (i % 5) * 2.2f) else (1.8f + (i % 3) * 0.9f)
            pt.active = true
            pt.isSpark = isSpark
            pt.x = x + fx * 1.2f + cos(angle) * 0.45f
            pt.y = y + (if (isSpark) 0.55f else 0.75f)
            pt.z = z + fz * 1.2f + sin(angle) * 0.45f
            pt.vx = cos(angle) * speed
            pt.vy = if (isSpark) (3.2f + (i % 4) * 1.4f) else (1.6f + (i % 3) * 0.7f)
            pt.vz = sin(angle) * speed
            pt.life = 0f
            pt.maxLife = if (isSpark) 0.55f else 1.25f
        }
    }

    private fun updateAndDrawImpactParticles(scene: RenderSceneSnapshot, dt: Float) {
        val p = scene.player
        val newlyCrashed = scene.isCrashed && !wasCrashedFrame
        wasCrashedFrame = scene.isCrashed
        if (newlyCrashed) {
            spawnImpactBurst(p.x, p.y, p.z, p.yawRad, isCrash = true)
        } else if (p.lastImpactIntensity > 0.14f) {
            spawnImpactBurst(p.x, p.y, p.z, p.yawRad, isCrash = false)
        }

        clearPbrTextures()
        clearOverrides()
        for (pt in impactParticles) {
            if (!pt.active) continue
            pt.life += dt
            if (pt.life >= pt.maxLife) {
                pt.active = false
                continue
            }
            if (pt.isSpark) {
                pt.vy -= 14.5f * dt
            } else {
                pt.vx *= (1f - 1.2f * dt).coerceAtLeast(0.5f)
                pt.vz *= (1f - 1.2f * dt).coerceAtLeast(0.5f)
                pt.vy += 0.8f * dt
            }
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.z += pt.vz * dt

            val t = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val scale = if (pt.isSpark) (1.1f - t * 0.7f) else (0.7f + t * 1.9f)
            MathUtils.setTransform(
                modelMatrix,
                pt.x, pt.y, pt.z,
                yawDeg = (blinkClock * 180f + pt.x * 25f) % 360f,
                sx = scale, sy = scale, sz = scale
            )
            uploadModelMatrix()
            if (pt.isSpark) sparkParticleMesh.draw() else smokeParticleMesh.draw()
        }
    }
}
