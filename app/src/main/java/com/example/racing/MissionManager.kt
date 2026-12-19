package com.example.racing

import com.example.economy.CoinTransaction
import com.example.economy.LevelUpBanner
import com.example.economy.ProgressionRules
import com.example.save.SaveGamePayload
import com.example.vehicles.OwnedVehicleRecord
import com.example.vehicles.VehicleCatalog
import com.example.vehicles.VehicleCustomization
import com.example.world.RegionId

object MissionManager {

    private fun parseStatus(raw: String?): MissionStatus? =
        raw?.let { runCatching { MissionStatus.valueOf(it) }.getOrNull() }

    /**
     * Migrates legacy saves with missing/empty mission fields and preserves forward-only invariants.
     */
    fun normalize(save: SaveGamePayload): SaveGamePayload {
        val rawStatuses = save.missionStatuses.toMutableMap()
        val rawProgress = save.missionProgress.toMutableMap()
        val claimed = save.claimedMissionIds.toMutableSet()
        var activeId = save.activeMissionId

        var prevDoneOrClaimed = true
        for (mission in MissionCatalog.allMissions) {
            val current = parseStatus(rawStatuses[mission.id])
            val resolved = when {
                claimed.contains(mission.id) || current == MissionStatus.CLAIMED -> {
                    claimed.add(mission.id)
                    MissionStatus.CLAIMED
                }
                current == MissionStatus.COMPLETED -> MissionStatus.COMPLETED
                current == MissionStatus.ACTIVE -> {
                    if (activeId == null || activeId == mission.id) {
                        activeId = mission.id
                        MissionStatus.ACTIVE
                    } else {
                        MissionStatus.AVAILABLE
                    }
                }
                current == MissionStatus.AVAILABLE -> MissionStatus.AVAILABLE
                prevDoneOrClaimed -> MissionStatus.AVAILABLE
                else -> MissionStatus.LOCKED
            }
            rawStatuses[mission.id] = resolved.name
            val clampedProg = (rawProgress[mission.id] ?: 0f).coerceIn(0f, mission.targetValue)
            if (resolved == MissionStatus.COMPLETED || resolved == MissionStatus.CLAIMED) {
                rawProgress[mission.id] = mission.targetValue
            } else {
                rawProgress[mission.id] = clampedProg
            }
            prevDoneOrClaimed = resolved == MissionStatus.COMPLETED || resolved == MissionStatus.CLAIMED
        }

        if (activeId != null && rawStatuses[activeId] != MissionStatus.ACTIVE.name) {
            activeId = null
        }

        return save.copy(
            missionStatuses = rawStatuses,
            missionProgress = rawProgress,
            claimedMissionIds = claimed,
            activeMissionId = activeId
        )
    }

    fun getMissionItems(rawSave: SaveGamePayload): List<MissionUiItem> {
        val save = normalize(rawSave)
        return MissionCatalog.allMissions.map { def ->
            val st = parseStatus(save.missionStatuses[def.id]) ?: MissionStatus.LOCKED
            val prog = save.missionProgress[def.id] ?: 0f
            MissionUiItem(def = def, status = st, progress = prog)
        }
    }

    fun getActiveMission(rawSave: SaveGamePayload): MissionUiItem? {
        val save = normalize(rawSave)
        val activeId = save.activeMissionId ?: return null
        val def = MissionCatalog.byId(activeId) ?: return null
        val st = parseStatus(save.missionStatuses[activeId]) ?: return null
        if (st != MissionStatus.ACTIVE) return null
        return MissionUiItem(def = def, status = st, progress = save.missionProgress[activeId] ?: 0f)
    }

    fun startMission(rawSave: SaveGamePayload, missionId: String): Pair<SaveGamePayload, Boolean> {
        val save = normalize(rawSave)
        val def = MissionCatalog.byId(missionId) ?: return save to false
        val status = parseStatus(save.missionStatuses[def.id]) ?: MissionStatus.LOCKED
        if (status != MissionStatus.AVAILABLE && status != MissionStatus.ACTIVE) {
            return save to false
        }
        val nextStatuses = save.missionStatuses.toMutableMap()
        val prevActiveId = save.activeMissionId
        if (prevActiveId != null && prevActiveId != missionId) {
            if (nextStatuses[prevActiveId] == MissionStatus.ACTIVE.name) {
                nextStatuses[prevActiveId] = MissionStatus.AVAILABLE.name
            }
        }
        nextStatuses[missionId] = MissionStatus.ACTIVE.name
        return normalize(
            save.copy(
                missionStatuses = nextStatuses,
                activeMissionId = missionId
            )
        ) to true
    }

    fun abandonActiveMission(rawSave: SaveGamePayload): SaveGamePayload {
        val save = normalize(rawSave)
        val activeId = save.activeMissionId ?: return save
        val nextStatuses = save.missionStatuses.toMutableMap()
        if (nextStatuses[activeId] == MissionStatus.ACTIVE.name) {
            nextStatuses[activeId] = MissionStatus.AVAILABLE.name
        }
        return normalize(save.copy(missionStatuses = nextStatuses, activeMissionId = null))
    }

    fun updateDriveProgress(
        rawSave: SaveGamePayload,
        speedMs: Float,
        speedKmh: Float,
        isDrifting: Boolean,
        driftAngleDeg: Float,
        currentRegion: RegionId,
        dt: Float
    ): Pair<SaveGamePayload, MissionDef?> {
        val save = normalize(rawSave)
        val activeId = save.activeMissionId ?: return save to null
        val mission = MissionCatalog.byId(activeId) ?: return save to null
        if (save.missionStatuses[activeId] != MissionStatus.ACTIVE.name) return save to null

        val prev = save.missionProgress[activeId] ?: 0f
        val deltaDist = speedMs.coerceAtLeast(0f) * dt.coerceIn(0f, 0.25f)
        val nextProg = when (mission.objectiveType) {
            MissionObjectiveType.DISTANCE_METERS,
            MissionObjectiveType.CLEAN_DISTANCE_METERS -> prev + deltaDist
            MissionObjectiveType.VISIT_REGION -> {
                if (currentRegion == mission.targetRegion) prev + deltaDist else prev
            }
            MissionObjectiveType.TOP_SPEED_KMH -> maxOf(prev, speedKmh)
            MissionObjectiveType.DRIFT_POINTS -> {
                if (isDrifting) {
                    prev + ((driftAngleDeg * 0.45f + speedKmh * 0.18f) * dt * 2.8f).coerceAtLeast(0f)
                } else prev
            }
            MissionObjectiveType.WIN_RACES -> prev
        }.coerceIn(0f, mission.targetValue)

        return applyProgressUpdate(save, mission, nextProg)
    }

    fun onRaceWon(rawSave: SaveGamePayload): Pair<SaveGamePayload, MissionDef?> {
        val save = normalize(rawSave)
        val activeId = save.activeMissionId ?: return save to null
        val mission = MissionCatalog.byId(activeId) ?: return save to null
        if (mission.objectiveType != MissionObjectiveType.WIN_RACES) return save to null
        if (save.missionStatuses[activeId] != MissionStatus.ACTIVE.name) return save to null

        val nextProg = ((save.missionProgress[activeId] ?: 0f) + 1f).coerceAtMost(mission.targetValue)
        return applyProgressUpdate(save, mission, nextProg)
    }

    fun onVehicleCrash(rawSave: SaveGamePayload): Pair<SaveGamePayload, Boolean> {
        val save = normalize(rawSave)
        val activeId = save.activeMissionId ?: return save to false
        val mission = MissionCatalog.byId(activeId) ?: return save to false
        if (mission.objectiveType != MissionObjectiveType.CLEAN_DISTANCE_METERS) return save to false
        if ((save.missionProgress[activeId] ?: 0f) <= 0.1f) return save to false

        val nextProgress = save.missionProgress.toMutableMap()
        nextProgress[activeId] = 0f
        return save.copy(missionProgress = nextProgress) to true
    }

    private fun applyProgressUpdate(
        save: SaveGamePayload,
        mission: MissionDef,
        nextProg: Float
    ): Pair<SaveGamePayload, MissionDef?> {
        val nextProgress = save.missionProgress.toMutableMap()
        nextProgress[mission.id] = nextProg
        if (nextProg >= mission.targetValue) {
            val nextStatuses = save.missionStatuses.toMutableMap()
            nextStatuses[mission.id] = MissionStatus.COMPLETED.name
            val nextMission = MissionCatalog.allMissions.firstOrNull { it.order == mission.order + 1 }
            if (nextMission != null && nextStatuses[nextMission.id] == MissionStatus.LOCKED.name) {
                nextStatuses[nextMission.id] = MissionStatus.AVAILABLE.name
            }
            return normalize(
                save.copy(
                    missionStatuses = nextStatuses,
                    missionProgress = nextProgress,
                    activeMissionId = null
                )
            ) to mission
        }
        return save.copy(missionProgress = nextProgress) to null
    }

    /**
     * Atomic and strictly idempotent mission reward claim.
     * Grants Drive Coins, XP (with level-up calculation), and bonus car or fixed duplicate-car DC payout.
     */
    fun claimReward(
        rawSave: SaveGamePayload,
        missionId: String
    ): Triple<SaveGamePayload, MissionRewardSummary?, LevelUpBanner?> {
        val save = normalize(rawSave)
        val mission = MissionCatalog.byId(missionId) ?: return Triple(save, null, null)
        val status = parseStatus(save.missionStatuses[missionId]) ?: MissionStatus.LOCKED
        if (status != MissionStatus.COMPLETED || save.claimedMissionIds.contains(missionId)) {
            return Triple(save, null, null)
        }

        val prevLevel = save.playerLevel
        val baseCoins = mission.rewardCoins
        var bonusCarCoins = 0
        var unlockedCarName: String? = null
        var updatedOwned = save.ownedVehicles

        mission.rewardCarId?.let { carId ->
            val alreadyOwned = save.ownedVehicles.any { it.vehicleId == carId }
            val spec = runCatching { VehicleCatalog.byId(carId) }.getOrNull()
            if (alreadyOwned || spec == null) {
                bonusCarCoins = mission.duplicateCarBonusCoins
            } else {
                updatedOwned = updatedOwned + OwnedVehicleRecord(
                    vehicleId = spec.id,
                    customization = VehicleCustomization(paintColorHex = spec.defaultColorHex),
                    fuelLiters = spec.fuelCapacityLiters
                )
                unlockedCarName = spec.name
            }
        }

        val totalCoinsGain = baseCoins + bonusCarCoins
        val nextCoins = save.coins + totalCoinsGain
        val nextXp = save.totalXp + mission.rewardXp
        val (computedLevel, _) = ProgressionRules.calculateLevelFromTotalXp(nextXp)
        val nextLevel = maxOf(prevLevel, computedLevel)

        val txTitle = if (bonusCarCoins > 0) {
            "Mission ${mission.order}: ${mission.title} (+Car Bonus)"
        } else {
            "Mission ${mission.order}: ${mission.title}"
        }
        val tx = CoinTransaction(
            id = "mission_${mission.id}",
            title = txTitle,
            amount = totalCoinsGain,
            balanceAfter = nextCoins
        )

        val nextStatuses = save.missionStatuses.toMutableMap()
        nextStatuses[missionId] = MissionStatus.CLAIMED.name
        val nextMission = MissionCatalog.allMissions.firstOrNull { it.order == mission.order + 1 }
        if (nextMission != null && nextStatuses[nextMission.id] == MissionStatus.LOCKED.name) {
            nextStatuses[nextMission.id] = MissionStatus.AVAILABLE.name
        }

        val updatedSave = normalize(
            save.copy(
                coins = nextCoins,
                totalXp = nextXp,
                playerLevel = nextLevel,
                ownedVehicles = updatedOwned,
                missionStatuses = nextStatuses,
                claimedMissionIds = save.claimedMissionIds + missionId,
                stats = save.stats.copy(
                    totalCoinsEarned = save.stats.totalCoinsEarned + totalCoinsGain
                ),
                transactions = (listOf(tx) + save.transactions).take(40)
            )
        )

        val summary = MissionRewardSummary(
            missionId = mission.id,
            missionTitle = mission.title,
            baseCoinsAwarded = baseCoins,
            bonusCarCoinsAwarded = bonusCarCoins,
            unlockedCarName = unlockedCarName,
            xpAwarded = mission.rewardXp,
            newTotalCoins = nextCoins,
            newLevel = nextLevel
        )

        val levelBanner = if (nextLevel > prevLevel) {
            LevelUpBanner(
                previousLevel = prevLevel,
                newLevel = nextLevel,
                xpGained = mission.rewardXp,
                rewardsUnlocked = ProgressionRules.unlocksForLevel(nextLevel)
            )
        } else null

        return Triple(updatedSave, summary, levelBanner)
    }
}
