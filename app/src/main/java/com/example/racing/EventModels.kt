package com.example.racing

import com.example.world.RegionId

enum class RaceMode(val displayName: String, val subtitle: String) {
    CIRCUIT("Circuit Race", "Multi-lap track battle with AI grid"),
    STREET("Street Race", "Point-to-point urban & highway sprint"),
    DRAG("Drag Race", "Quarter-mile launch & precision shifts"),
    DRIFT("Drift Competition", "Chain high-angle drifts & multipliers"),
    TIME_TRIAL("Time Trial", "Beat the target clock & set records"),
    OFF_ROAD("Off-Road Rally", "Rough gravel, mud & sand stages")
}

enum class MissionCategory(val displayName: String) {
    DRIVING_SCHOOL("Driving School"),
    STREET_RACING("Street Racing"),
    PRO_RACING("Professional Racing"),
    DRIFT_CHALLENGE("Drift Challenges"),
    DELIVERY("Delivery Missions"),
    TIME_CHALLENGE("Time-Based Challenges"),
    EXPLORATION("Exploration Missions"),
    OFF_ROAD_CHALLENGE("Off-Road Challenges"),
    HIGHWAY_SPEED("Highway Speed Challenges"),
    CHAMPIONSHIP("Special Championships")
}

enum class Difficulty(val label: String, val aiSpeedScale: Float) {
    ROOKIE("Rookie", 0.78f),
    PRO("Pro", 0.94f),
    APEX("Apex Master", 1.07f)
}

data class RaceEventDef(
    val id: String,
    val title: String,
    val description: String,
    val mode: RaceMode,
    val category: MissionCategory,
    val region: RegionId,
    val difficulty: Difficulty,
    val requiredLevel: Int,
    val entryFeeCoins: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val laps: Int = 1,
    val opponentCount: Int = 3,
    val targetTimeSec: Float = 90f,
    val targetDriftScore: Int = 0,
    val targetTopSpeedKmh: Float = 0f,
    val checkpoints: List<Pair<Float, Float>>
)

data class AiRacerState(
    val id: Int,
    val name: String,
    val vehicleId: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var yawRad: Float,
    var speedMs: Float,
    var currentWaypointIdx: Int,
    var lap: Int,
    var totalProgress: Float,
    val colorHex: Long,
    val skillFactor: Float
)

data class ActiveEventSession(
    val event: RaceEventDef,
    val countdownSec: Float = 3.2f,
    val elapsedSec: Float = 0f,
    val currentLap: Int = 1,
    val checkpointIndex: Int = 0,
    val playerPosition: Int = 1,
    val totalRacers: Int = 1,
    val driftScore: Int = 0,
    val currentDriftCombo: Float = 1.0f,
    val currentDriftStreak: Int = 0,
    val maxSpeedReachedKmh: Float = 0f,
    val reactionTimeSec: Float? = null,
    val finished: Boolean = false,
    val won: Boolean = false,
    val failedReason: String? = null,
    val personalBestBeat: Boolean = false,
    val aiRacers: List<AiRacerState> = emptyList()
)
