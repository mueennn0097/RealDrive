package com.example.save

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.security.MessageDigest

@Entity(tableName = "save_slots")
data class SaveSlotEntity(
    @PrimaryKey val slotId: String,
    val schemaVersion: Int,
    val payloadJson: String,
    val checksumSha256: String,
    val updatedAtMs: Long
)

@Dao
interface SaveSlotDao {
    @Query("SELECT * FROM save_slots WHERE slotId = :slotId LIMIT 1")
    suspend fun getSlot(slotId: String): SaveSlotEntity?

    @Query("SELECT * FROM save_slots ORDER BY updatedAtMs DESC")
    fun observeAllSlots(): Flow<List<SaveSlotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlot(slot: SaveSlotEntity)

    @Query("DELETE FROM save_slots WHERE slotId = :slotId")
    suspend fun deleteSlot(slotId: String)
}

@Database(entities = [SaveSlotEntity::class], version = 1, exportSchema = false)
abstract class RealDriveDatabase : RoomDatabase() {
    abstract fun saveSlotDao(): SaveSlotDao

    companion object {
        @Volatile
        private var INSTANCE: RealDriveDatabase? = null

        fun getInstance(context: Context): RealDriveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RealDriveDatabase::class.java,
                    "realdrive_save.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

sealed interface LoadSaveResult {
    data class Loaded(val payload: SaveGamePayload, val slotId: String) : LoadSaveResult
    data object Empty : LoadSaveResult
    data class CorruptedRecovered(val fallback: SaveGamePayload, val reason: String) : LoadSaveResult
}

class SaveRepository(private val dao: SaveSlotDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(SaveGamePayload::class.java)

    suspend fun saveGame(payload: SaveGamePayload, slotId: String = SLOT_AUTOSAVE) = withContext(Dispatchers.IO) {
        val stamped = payload.copy(
            schemaVersion = SaveGamePayload.CURRENT_SCHEMA_VERSION,
            savedAtEpochMs = System.currentTimeMillis()
        )
        val json = adapter.toJson(stamped)
        val checksum = sha256(json)
        dao.upsertSlot(
            SaveSlotEntity(
                slotId = slotId,
                schemaVersion = stamped.schemaVersion,
                payloadJson = json,
                checksumSha256 = checksum,
                updatedAtMs = stamped.savedAtEpochMs
            )
        )
    }

    suspend fun loadGame(slotId: String = SLOT_AUTOSAVE): LoadSaveResult = withContext(Dispatchers.IO) {
        val primary = dao.getSlot(slotId)
        val candidate = primary ?: if (slotId == SLOT_AUTOSAVE) dao.getSlot(SLOT_MANUAL) else null
        if (candidate == null) return@withContext LoadSaveResult.Empty

        val expectedHash = sha256(candidate.payloadJson)
        if (expectedHash != candidate.checksumSha256) {
            val backup = dao.getSlot(if (candidate.slotId == SLOT_AUTOSAVE) SLOT_MANUAL else SLOT_AUTOSAVE)
            if (backup != null && sha256(backup.payloadJson) == backup.checksumSha256) {
                val parsedBackup = runCatching { adapter.fromJson(backup.payloadJson) }.getOrNull()
                if (parsedBackup != null) {
                    return@withContext LoadSaveResult.CorruptedRecovered(
                        parsedBackup,
                        "Primary save checksum mismatch; restored from backup slot."
                    )
                }
            }
            return@withContext LoadSaveResult.CorruptedRecovered(
                SaveGamePayload(),
                "Save file failed integrity check; initialized safe profile."
            )
        }

        val parsed = runCatching { adapter.fromJson(candidate.payloadJson) }.getOrNull()
            ?: return@withContext LoadSaveResult.CorruptedRecovered(
                SaveGamePayload(),
                "Save JSON unreadable; initialized safe profile."
            )
        LoadSaveResult.Loaded(migrateIfNeeded(parsed), candidate.slotId)
    }

    suspend fun hasExistingSave(): Boolean = withContext(Dispatchers.IO) {
        dao.getSlot(SLOT_AUTOSAVE) != null || dao.getSlot(SLOT_MANUAL) != null
    }

    suspend fun resetAllSaves() = withContext(Dispatchers.IO) {
        dao.deleteSlot(SLOT_AUTOSAVE)
        dao.deleteSlot(SLOT_MANUAL)
    }

    private fun migrateIfNeeded(payload: SaveGamePayload): SaveGamePayload {
        // Ensures starter vehicle always exists if list somehow became empty
        if (payload.ownedVehicles.isEmpty()) {
            val fresh = SaveGamePayload()
            return payload.copy(
                ownedVehicles = fresh.ownedVehicles,
                selectedVehicleId = fresh.selectedVehicleId
            )
        }
        return payload.copy(schemaVersion = SaveGamePayload.CURRENT_SCHEMA_VERSION)
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val SLOT_AUTOSAVE = "autosave"
        const val SLOT_MANUAL = "manual_1"
    }
}
