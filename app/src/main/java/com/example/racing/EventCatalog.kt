package com.example.racing

import com.example.world.RegionId

object EventCatalog {
    val allEvents: List<RaceEventDef> = listOf(
        // 1. Driving School
        RaceEventDef(
            id = "ev_school_1",
            title = "Apex Licensing: City Circuit",
            description = "Learn braking zones and clean apex lines through Downtown Megacity.",
            mode = RaceMode.TIME_TRIAL,
            category = MissionCategory.DRIVING_SCHOOL,
            region = RegionId.MEGACITY,
            difficulty = Difficulty.ROOKIE,
            requiredLevel = 1,
            entryFeeCoins = 0,
            rewardCoins = 4500,
            rewardXp = 280,
            laps = 1,
            opponentCount = 0,
            targetTimeSec = 68f,
            checkpoints = listOf(0f to 0f, 0f to 220f, 220f to 220f, 220f to 0f, 0f to 0f)
        ),
        // 2. Street Racing
        RaceEventDef(
            id = "ev_street_1",
            title = "Midnight Metro Sprint",
            description = "Point-to-point street sprint across downtown avenues and flyovers.",
            mode = RaceMode.STREET,
            category = MissionCategory.STREET_RACING,
            region = RegionId.MEGACITY,
            difficulty = Difficulty.ROOKIE,
            requiredLevel = 1,
            entryFeeCoins = 500,
            rewardCoins = 7500,
            rewardXp = 420,
            laps = 1,
            opponentCount = 3,
            targetTimeSec = 95f,
            checkpoints = listOf(0f to -200f, 0f to 0f, -220f to 0f, -220f to 220f, 0f to 220f, 220f to 220f)
        ),
        // 3. Delivery Mission
        RaceEventDef(
            id = "ev_delivery_1",
            title = "Express Coastal Courier",
            description = "Deliver prototype ECU hardware to Coastal Fuel Station before deadline. Avoid heavy crashes!",
            mode = RaceMode.TIME_TRIAL,
            category = MissionCategory.DELIVERY,
            region = RegionId.COASTAL_HIGHWAY,
            difficulty = Difficulty.ROOKIE,
            requiredLevel = 1,
            entryFeeCoins = 0,
            rewardCoins = 6200,
            rewardXp = 350,
            laps = 1,
            opponentCount = 0,
            targetTimeSec = 78f,
            checkpoints = listOf(-220f to 0f, -420f to 0f, -760f to 0f, -730f to -35f)
        ),
        // 4. Highway Speed Challenge
        RaceEventDef(
            id = "ev_highway_1",
            title = "Pacific Velocity Run",
            description = "Push past 210 km/h along the open Coastal Highway straights.",
            mode = RaceMode.STREET,
            category = MissionCategory.HIGHWAY_SPEED,
            region = RegionId.COASTAL_HIGHWAY,
            difficulty = Difficulty.PRO,
            requiredLevel = 1,
            entryFeeCoins = 800,
            rewardCoins = 9500,
            rewardXp = 520,
            laps = 1,
            opponentCount = 2,
            targetTimeSec = 82f,
            targetTopSpeedKmh = 205f,
            checkpoints = listOf(-760f to -400f, -760f to 0f, -780f to 520f)
        ),
        // 5. Professional Circuit Racing
        RaceEventDef(
            id = "ev_pro_gp",
            title = "RealDrive Grand Prix",
            description = "2-lap GT battle on the Motorsport District full circuit.",
            mode = RaceMode.CIRCUIT,
            category = MissionCategory.PRO_RACING,
            region = RegionId.MOTORSPORT_DISTRICT,
            difficulty = Difficulty.PRO,
            requiredLevel = 2,
            entryFeeCoins = 1500,
            rewardCoins = 16000,
            rewardXp = 850,
            laps = 2,
            opponentCount = 4,
            targetTimeSec = 145f,
            checkpoints = listOf(0f to -640f, -260f to -740f, -280f to -1120f, 260f to -1140f, 280f to -740f)
        ),
        // 6. Drag Strip
        RaceEventDef(
            id = "ev_drag_1",
            title = "Quarter-Mile Showdown",
            description = "Nail the reaction light and shift cleanly down the 400m Motorsport drag strip.",
            mode = RaceMode.DRAG,
            category = MissionCategory.PRO_RACING,
            region = RegionId.MOTORSPORT_DISTRICT,
            difficulty = Difficulty.PRO,
            requiredLevel = 2,
            entryFeeCoins = 1000,
            rewardCoins = 11500,
            rewardXp = 620,
            laps = 1,
            opponentCount = 1,
            targetTimeSec = 28f,
            checkpoints = listOf(0f to -660f, 0f to -1100f)
        ),
        // 7. Drift Challenge
        RaceEventDef(
            id = "ev_drift_1",
            title = "Touge Mountain Drift",
            description = "Hold high-angle slides down the Mountain switchbacks to score 3,500+ drift points.",
            mode = RaceMode.DRIFT,
            category = MissionCategory.DRIFT_CHALLENGE,
            region = RegionId.MOUNTAIN_REGION,
            difficulty = Difficulty.PRO,
            requiredLevel = 3,
            entryFeeCoins = 1000,
            rewardCoins = 14000,
            rewardXp = 740,
            laps = 1,
            opponentCount = 0,
            targetTimeSec = 95f,
            targetDriftScore = 3500,
            checkpoints = listOf(0f to 620f, -240f to 820f, -60f to 1240f)
        ),
        // 8. Off-Road Challenge
        RaceEventDef(
            id = "ev_offroad_1",
            title = "Countryside Rally Cross",
            description = "Carve across gravel farm roads and rolling dirt fields.",
            mode = RaceMode.OFF_ROAD,
            category = MissionCategory.OFF_ROAD_CHALLENGE,
            region = RegionId.COUNTRYSIDE,
            difficulty = Difficulty.PRO,
            requiredLevel = 1,
            entryFeeCoins = 600,
            rewardCoins = 9800,
            rewardXp = 540,
            laps = 1,
            opponentCount = 3,
            targetTimeSec = 88f,
            checkpoints = listOf(620f to 0f, 820f to 220f, 1120f to 40f, 820f to 580f)
        ),
        // 9. Exploration / Time-Based Challenge
        RaceEventDef(
            id = "ev_explore_1",
            title = "Desert Oasis Expedition",
            description = "Cross the Redline Desert dunes and reach the canyon refinery outpost on time.",
            mode = RaceMode.OFF_ROAD,
            category = MissionCategory.EXPLORATION,
            region = RegionId.DESERT,
            difficulty = Difficulty.PRO,
            requiredLevel = 4,
            entryFeeCoins = 1200,
            rewardCoins = 18500,
            rewardXp = 950,
            laps = 1,
            opponentCount = 2,
            targetTimeSec = 95f,
            checkpoints = listOf(620f to -640f, 860f to -840f, 1180f to -720f, 920f to -1240f)
        ),
        // 10. Special Championship Event
        RaceEventDef(
            id = "ev_champ_apex",
            title = "RealDrive World Championship",
            description = "Elite 3-lap Pro Hypercar showdown across the Motorsport District GP.",
            mode = RaceMode.CIRCUIT,
            category = MissionCategory.CHAMPIONSHIP,
            region = RegionId.MOTORSPORT_DISTRICT,
            difficulty = Difficulty.APEX,
            requiredLevel = 5,
            entryFeeCoins = 4000,
            rewardCoins = 45000,
            rewardXp = 2200,
            laps = 3,
            opponentCount = 5,
            targetTimeSec = 220f,
            checkpoints = listOf(0f to -640f, -260f to -740f, -280f to -1120f, 260f to -1140f, 280f to -740f)
        )
    )

    fun byId(id: String): RaceEventDef? = allEvents.firstOrNull { it.id == id }
}
