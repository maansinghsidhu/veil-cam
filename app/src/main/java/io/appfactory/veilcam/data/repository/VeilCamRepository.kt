package io.appfactory.veilcam.data.repository

import androidx.room.withTransaction
import io.appfactory.veilcam.data.backup.VaultBackupSerializer
import io.appfactory.veilcam.data.local.DefaultPresets
import io.appfactory.veilcam.data.local.VeilCamDatabase
import io.appfactory.veilcam.data.local.toEntity
import io.appfactory.veilcam.data.preferences.UserPreferencesRepository
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import io.appfactory.veilcam.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class VeilCamRepository(
    private val database: VeilCamDatabase,
    private val preferencesRepository: UserPreferencesRepository,
    private val backupSerializer: VaultBackupSerializer = VaultBackupSerializer(),
) {
    private val presetDao = database.presetDao()
    private val scrubHistoryDao = database.scrubHistoryDao()

    val presets: Flow<List<RedactionPreset>> =
        presetDao.observePresets().map { entities ->
            entities.map { it.toDomain() }
        }

    val history: Flow<List<ScrubAuditRecord>> =
        scrubHistoryDao.observeRecent().map { entities ->
            entities.map { it.toDomain() }
        }

    val telemetry: Flow<PrivacyTelemetry> = preferencesRepository.telemetry

    val preferences: Flow<UserPreferences> = preferencesRepository.preferences

    suspend fun ensureSeeded() {
        database.withTransaction {
            if (presetDao.count() == 0) {
                val nowMs = System.currentTimeMillis()
                presetDao.upsertAll(DefaultPresets.defaultList(nowMs).map { it.toEntity() })
            }
        }
    }

    suspend fun savePreset(preset: RedactionPreset) {
        presetDao.upsert(preset.toEntity())
    }

    suspend fun deletePreset(presetId: String) {
        presetDao.deleteById(presetId)
    }

    suspend fun recordScrub(record: ScrubAuditRecord) {
        database.withTransaction {
            scrubHistoryDao.insert(record.toEntity())
        }
        preferencesRepository.recordScrubTelemetry(
            tagsStripped = record.exifTagsStripped,
            regionsApplied = record.totalMasksApplied,
            gpsBlocked = record.gpsLeakBlocked,
            timestampMs = record.timestampMs,
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        scrubHistoryDao.deleteById(id)
    }

    suspend fun clearHistory() {
        scrubHistoryDao.clearAll()
    }

    suspend fun exportBackupJson(): String {
        val currentPresets = presetDao.getAllPresets().map { it.toDomain() }
        val currentHistory = scrubHistoryDao.getAll().map { it.toDomain() }
        val currentTelemetry = preferencesRepository.getCurrentTelemetry()
        return backupSerializer.encode(
            presets = currentPresets,
            history = currentHistory,
            telemetry = currentTelemetry,
        )
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = backupSerializer.decode(rawJson).map { decoded ->
        database.withTransaction {
            if (decoded.presets.isNotEmpty()) {
                presetDao.upsertAll(decoded.presets.map { it.toEntity() })
            }
            if (decoded.history.isNotEmpty()) {
                scrubHistoryDao.insertAll(decoded.history.map { it.copy(id = 0L).toEntity() })
            }
        }
        val existing = preferencesRepository.getCurrentTelemetry()
        val mergedTelemetry =
            PrivacyTelemetry(
                totalPhotosScrubbed = maxOf(existing.totalPhotosScrubbed, decoded.telemetry.totalPhotosScrubbed),
                totalExifTagsRemoved = maxOf(existing.totalExifTagsRemoved, decoded.telemetry.totalExifTagsRemoved),
                totalRedactionRegions = maxOf(existing.totalRedactionRegions, decoded.telemetry.totalRedactionRegions),
                totalGpsLeaksBlocked = maxOf(existing.totalGpsLeaksBlocked, decoded.telemetry.totalGpsLeaksBlocked),
                lastScrubAtMs = maxOf(existing.lastScrubAtMs, decoded.telemetry.lastScrubAtMs),
            )
        preferencesRepository.restoreTelemetry(mergedTelemetry)
        decoded.presets.size + decoded.history.size
    }
}
