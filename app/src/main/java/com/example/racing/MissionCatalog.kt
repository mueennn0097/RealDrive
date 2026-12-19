package com.example.racing

import com.example.world.RegionId

object MissionCatalog {
    /**
     * Single editable mission progression table (ascending difficulty, calibrated to VehicleCatalog prices & XP curve).
     */
    val allMissions: List<MissionDef> = listOf(
        MissionDef(
            id = "m01_first_ignition",
            order = 1,
            title = "First Ignition",
            description = "Get out onto the open Megacity tarmac and cover 600 meters.",
            objectiveType = MissionObjectiveType.DISTANCE_METERS,
            targetValue = 600f,
            unitLabel = "m",
            rewardCoins = 2500,
            rewardXp = 200
        ),
        MissionDef(
            id = "m02_highway_velocity",
            order = 2,
            title = "Highway Velocity",
            description = "Find a clean straightaway and push your speedometer to 150 km/h.",
            objectiveType = MissionObjectiveType.TOP_SPEED_KMH,
            targetValue = 150f,
            unitLabel = "km/h",
            rewardCoins = 3500,
            rewardXp = 280
        ),
        MissionDef(
            id = "m03_clean_precision",
            order = 3,
            title = "Clean Precision",
            description = "Drive 1,200 meters without suffering a heavy crash.",
            objectiveType = MissionObjectiveType.CLEAN_DISTANCE_METERS,
            targetValue = 1200f,
            unitLabel = "m",
            rewardCoins = 4500,
            rewardXp = 360
        ),
        MissionDef(
            id = "m04_pacific_coast",
            order = 4,
            title = "Pacific Coast Tour",
            description = "Drive out to Coastal Highway and log 800 meters along the oceanfront.",
            objectiveType = MissionObjectiveType.VISIT_REGION,
            targetValue = 800f,
            unitLabel = "m",
            targetRegion = RegionId.COASTAL_HIGHWAY,
            rewardCoins = 5500,
            rewardXp = 420
        ),
        MissionDef(
            id = "m05_drift_academy",
            order = 5,
            title = "Sideways Spark",
            description = "Kick the rear out through corners to rack up 800 drift points.",
            objectiveType = MissionObjectiveType.DRIFT_POINTS,
            targetValue = 800f,
            unitLabel = "pts",
            rewardCoins = 7000,
            rewardXp = 500,
            rewardCarId = "horizon_sedan",
            duplicateCarBonusCoins = 5000
        ),
        MissionDef(
            id = "m06_checkered_flag",
            order = 6,
            title = "Checkered Flag",
            description = "Enter any Racing Event and bring home 1st Place victory.",
            objectiveType = MissionObjectiveType.WIN_RACES,
            targetValue = 1f,
            unitLabel = "win",
            rewardCoins = 8500,
            rewardXp = 620
        ),
        MissionDef(
            id = "m07_double_ton",
            order = 7,
            title = "Double Ton Club",
            description = "Dial in your setup and reach 215 km/h on open asphalt.",
            objectiveType = MissionObjectiveType.TOP_SPEED_KMH,
            targetValue = 215f,
            unitLabel = "km/h",
            rewardCoins = 11000,
            rewardXp = 780
        ),
        MissionDef(
            id = "m08_touge_master",
            order = 8,
            title = "Drift Virtuoso",
            description = "Link sustained high-angle slides for 2,200 total drift points.",
            objectiveType = MissionObjectiveType.DRIFT_POINTS,
            targetValue = 2200f,
            unitLabel = "pts",
            rewardCoins = 14000,
            rewardXp = 950,
            rewardCarId = "apex_rally_sti",
            duplicateCarBonusCoins = 8000
        ),
        MissionDef(
            id = "m09_desert_crossing",
            order = 9,
            title = "Redline Expedition",
            description = "Travel to Redline Desert and drive 1,500 meters across desert highways.",
            objectiveType = MissionObjectiveType.VISIT_REGION,
            targetValue = 1500f,
            unitLabel = "m",
            targetRegion = RegionId.DESERT,
            rewardCoins = 18000,
            rewardXp = 1200
        ),
        MissionDef(
            id = "m10_flawless_endurance",
            order = 10,
            title = "Flawless Endurance",
            description = "Complete 3,000 meters of high-speed driving without crashing.",
            objectiveType = MissionObjectiveType.CLEAN_DISTANCE_METERS,
            targetValue = 3000f,
            unitLabel = "m",
            rewardCoins = 22000,
            rewardXp = 1450
        ),
        MissionDef(
            id = "m11_triple_crown",
            order = 11,
            title = "Triple Crown",
            description = "Claim 3 racing event victories across career competition.",
            objectiveType = MissionObjectiveType.WIN_RACES,
            targetValue = 3f,
            unitLabel = "wins",
            rewardCoins = 30000,
            rewardXp = 1900,
            rewardCarId = "apex_rs9",
            duplicateCarBonusCoins = 12000
        ),
        MissionDef(
            id = "m12_hyper_velocity",
            order = 12,
            title = "Apex Hyper Velocity",
            description = "Unleash full hypercar aero and hit 275 km/h on the open world.",
            objectiveType = MissionObjectiveType.TOP_SPEED_KMH,
            targetValue = 275f,
            unitLabel = "km/h",
            rewardCoins = 45000,
            rewardXp = 2500,
            rewardCarId = "valkyrie_track_x",
            duplicateCarBonusCoins = 18000
        )
    )

    fun byId(id: String): MissionDef? = allMissions.firstOrNull { it.id == id }
}
