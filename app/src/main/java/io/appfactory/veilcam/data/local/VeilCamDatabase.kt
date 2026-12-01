package io.appfactory.veilcam.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle

@Database(
    entities = [RedactionPresetEntity::class, ScrubHistoryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class VeilCamDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao

    abstract fun scrubHistoryDao(): ScrubHistoryDao

    companion object {
        private const val DATABASE_NAME = "veilcam.db"

        @Volatile
        private var instance: VeilCamDatabase? = null

        @Volatile
        private var instanceContext: Context? = null

        fun getInstance(context: Context): VeilCamDatabase {
            val appCtx = context.applicationContext
            val existing = instance
            if (existing != null && instanceContext === appCtx && existing.isOpen) {
                return existing
            }
            return synchronized(this) {
                val doubleCheck = instance
                if (doubleCheck != null && instanceContext === appCtx && doubleCheck.isOpen) {
                    doubleCheck
                } else {
                    if (doubleCheck != null && doubleCheck.isOpen) {
                        runCatching { doubleCheck.close() }
                    }
                    Room
                        .databaseBuilder(
                            appCtx,
                            VeilCamDatabase::class.java,
                            DATABASE_NAME,
                        ).build()
                        .also {
                            instance = it
                            instanceContext = appCtx
                        }
                }
            }
        }
    }
}

object DefaultPresets {
    fun defaultList(nowMs: Long): List<RedactionPreset> = listOf(
        RedactionPreset(
            presetId = "preset_social",
            name = "Social Share (Faces + GPS)",
            redactionStyle = RedactionStyle.PIXELATE,
            blurRadius = 68,
            stripExif = true,
            stripGps = true,
            stripCameraModel = true,
            autoDetectFaces = true,
            autoDetectText = false,
            autoDetectPlates = false,
            defaultExportFormat = ExportFormat.JPEG,
            exportQuality = 92,
            createdAtMs = nowMs,
            updatedAtMs = nowMs,
        ),
        RedactionPreset(
            presetId = "preset_marketplace",
            name = "Marketplace Safe",
            redactionStyle = RedactionStyle.GAUSSIAN_BLUR,
            blurRadius = 74,
            stripExif = true,
            stripGps = true,
            stripCameraModel = false,
            autoDetectFaces = true,
            autoDetectText = true,
            autoDetectPlates = true,
            defaultExportFormat = ExportFormat.JPEG,
            exportQuality = 90,
            createdAtMs = nowMs + 1L,
            updatedAtMs = nowMs + 1L,
        ),
        RedactionPreset(
            presetId = "preset_lockdown",
            name = "Whistleblower Lockdown",
            redactionStyle = RedactionStyle.SOLID_BLACK,
            blurRadius = 100,
            stripExif = true,
            stripGps = true,
            stripCameraModel = true,
            autoDetectFaces = true,
            autoDetectText = true,
            autoDetectPlates = true,
            defaultExportFormat = ExportFormat.PNG,
            exportQuality = 100,
            createdAtMs = nowMs + 2L,
            updatedAtMs = nowMs + 2L,
        ),
    )
}
