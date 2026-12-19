package com.example.economy

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CoinTransaction(
    val id: String,
    val title: String,
    val amount: Int, // positive = earned, negative = spent
    val balanceAfter: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

data class DailyChallenge(
    val id: String,
    val title: String,
    val description: String,
    val targetValue: Float,
    val rewardCoins: Int,
    val rewardXp: Int
)

object ProgressionRules {
    fun xpRequiredForLevel(level: Int): Int {
        // Level 1 -> 2: 400 XP, scaling smoothly
        return 350 + (level - 1) * 280
    }

    fun calculateLevelFromTotalXp(totalXp: Int): Pair<Int, Int> {
        var lvl = 1
        var rem = totalXp.coerceAtLeast(0)
        while (rem >= xpRequiredForLevel(lvl)) {
            rem -= xpRequiredForLevel(lvl)
            lvl++
        }
        return lvl to rem
    }

    fun unlocksForLevel(level: Int): List<String> = when (level) {
        2 -> listOf("Motorsport District Unlocked", "Apex RS-9 & Kuro GT-R35 Unlocked")
        3 -> listOf("Mountain Region Unlocked", "Veloce 488 & Off-Road Bajas Unlocked")
        4 -> listOf("Redline Desert Unlocked", "Toro Hurakan & Britannia 720 Unlocked")
        5 -> listOf("RealDrive World Championship Unlocked", "Imperium Super-SUV Unlocked")
        6 -> listOf("Hyperion E-One Hybrid Hypercar Unlocked")
        7 -> listOf("Valkyrie Track-X V12 Hypercar Unlocked")
        8 -> listOf("VoltApex Zero 1220HP Hypercar Unlocked")
        else -> listOf("Reputation Bonus +5% Race Payout")
    }
}

enum class AchievementId(
    val title: String,
    val description: String,
    val rewardCoins: Int,
    val rewardXp: Int
) {
    FIRST_RACE("First Grid", "Complete your first racing event.", 1500, 150),
    FIRST_VICTORY("First Checkered Flag", "Win any racing event in Career or Free Events.", 3000, 300),
    SPEED_DEMON("Speed Demon", "Reach 260 km/h on the open road or track.", 4000, 400),
    PERFECT_DRIFT("Sideways Legend", "Score 3,000+ points in a Drift Competition.", 4500, 450),
    LONG_DISTANCE("Grand Tourer", "Drive a total of 25 kilometers across the world.", 3500, 350),
    EXPLORER("World Explorer", "Discover all 6 geographical regions.", 6000, 600),
    CHAMPIONSHIP_WINNER("World Champion", "Win the RealDrive World Championship.", 15000, 1500),
    VEHICLE_COLLECTOR("Apex Collector", "Own 4 or more vehicles in your garage.", 5000, 500)
}

@JsonClass(generateAdapter = true)
data class PlayerStatsRecord(
    val totalDistanceMeters: Float = 0f,
    val totalDrivingTimeSec: Float = 0f,
    val highestSpeedKmh: Float = 0f,
    val totalWins: Int = 0,
    val totalLosses: Int = 0,
    val totalCoinsEarned: Int = 18000,
    val bestDriftScore: Int = 0,
    val drivingSkillRating: Int = 100
)

data class LevelUpBanner(
    val previousLevel: Int,
    val newLevel: Int,
    val xpGained: Int,
    val rewardsUnlocked: List<String>
)
