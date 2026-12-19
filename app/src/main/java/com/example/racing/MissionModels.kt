package com.example.racing

import com.example.world.RegionId

enum class MissionObjectiveType {
    DISTANCE_METERS,
    TOP_SPEED_KMH,
    DRIFT_POINTS,
    CLEAN_DISTANCE_METERS,
    VISIT_REGION,
    WIN_RACES
}

enum class MissionStatus(val label: String) {
    LOCKED("LOCKED"),
    AVAILABLE("AVAILABLE"),
    ACTIVE("ACTIVE"),
    COMPLETED("COMPLETED"),
    CLAIMED("CLAIMED")
}

data class MissionDef(
    val id: String,
    val order: Int,
    val title: String,
    val description: String,
    val objectiveType: MissionObjectiveType,
    val targetValue: Float,
    val unitLabel: String,
    val targetRegion: RegionId? = null,
    val rewardCoins: Int,
    val rewardXp: Int,
    val rewardCarId: String? = null,
    val duplicateCarBonusCoins: Int = 0
)

data class MissionUiItem(
    val def: MissionDef,
    val status: MissionStatus,
    val progress: Float
) {
    val progressFraction: Float
        get() = (progress / def.targetValue.coerceAtLeast(1f)).coerceIn(0f, 1f)

    fun formattedProgress(): String = when (def.objectiveType) {
        MissionObjectiveType.DISTANCE_METERS,
        MissionObjectiveType.CLEAN_DISTANCE_METERS,
        MissionObjectiveType.VISIT_REGION -> "${progress.toInt()} / ${def.targetValue.toInt()} ${def.unitLabel}"
        MissionObjectiveType.TOP_SPEED_KMH -> "${progress.toInt()} / ${def.targetValue.toInt()} ${def.unitLabel}"
        MissionObjectiveType.DRIFT_POINTS -> "${progress.toInt()} / ${def.targetValue.toInt()} ${def.unitLabel}"
        MissionObjectiveType.WIN_RACES -> "${progress.toInt()} / ${def.targetValue.toInt()} ${def.unitLabel}"
    }
}

data class MissionRewardSummary(
    val missionId: String,
    val missionTitle: String,
    val baseCoinsAwarded: Int,
    val bonusCarCoinsAwarded: Int,
    val unlockedCarName: String?,
    val xpAwarded: Int,
    val newTotalCoins: Int,
    val newLevel: Int
) {
    val totalCoinsAwarded: Int get() = baseCoinsAwarded + bonusCarCoinsAwarded
}
