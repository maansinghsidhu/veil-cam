package io.appfactory.veilcam.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM redaction_presets ORDER BY createdAtMs ASC")
    fun observePresets(): Flow<List<RedactionPresetEntity>>

    @Query("SELECT * FROM redaction_presets ORDER BY createdAtMs ASC")
    suspend fun getAllPresets(): List<RedactionPresetEntity>

    @Query("SELECT * FROM redaction_presets WHERE presetId = :presetId LIMIT 1")
    suspend fun getPreset(presetId: String): RedactionPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RedactionPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<RedactionPresetEntity>)

    @Query("DELETE FROM redaction_presets WHERE presetId = :presetId")
    suspend fun deleteById(presetId: String)

    @Query("SELECT COUNT(*) FROM redaction_presets")
    suspend fun count(): Int
}

@Dao
interface ScrubHistoryDao {
    @Query("SELECT * FROM scrub_history ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<ScrubHistoryEntity>>

    @Query("SELECT * FROM scrub_history ORDER BY timestampMs DESC")
    suspend fun getAll(): List<ScrubHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ScrubHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ScrubHistoryEntity>)

    @Query("DELETE FROM scrub_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scrub_history")
    suspend fun clearAll()
}
