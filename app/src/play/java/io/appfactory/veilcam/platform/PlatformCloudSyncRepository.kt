package io.appfactory.veilcam.platform

import android.content.Context
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import io.appfactory.veilcam.BuildConfig
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

/**
 * Play-flavor tenant-isolated Firestore sync strictly matching `firebase/wave-3/firestore.rules`.
 * All documents live exclusively under `/tenants/veil-cam/users/{uid}/...` with immutable
 * `tenantId = "veil-cam"` and `ownerUid = uid`, and zero PII or entitlement fields.
 */
class PlatformCloudSyncRepository(private val context: Context) : CloudSyncRepository {
    private val isRobolectric: Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    override val isCloudSyncSupported: Boolean = true

    private fun hasLiveFirebase(): Boolean = !isRobolectric &&
        runCatching {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)

    private fun tenantFirestore(): FirebaseFirestore {
        val dbId = BuildConfig.FIRESTORE_DATABASE_ID.trim()
        return if (dbId.isNotEmpty()) {
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        } else {
            FirebaseFirestore.getInstance()
        }
    }

    override suspend fun syncTenantMetadata(
        accountState: AccountState,
        presets: List<RedactionPreset>,
        telemetry: PrivacyTelemetry,
        appVersion: String,
    ): Result<CloudSyncOutcome> = withContext(Dispatchers.IO) {
        try {
            val signedIn = accountState as? AccountState.SignedIn
            val nowMs = System.currentTimeMillis()
            if (hasLiveFirebase() && signedIn != null && !signedIn.isPreviewSession) {
                val userRoot =
                    tenantFirestore()
                        .collection("tenants")
                        .document(TenantConfig.APP_TENANT_ID)
                        .collection("users")
                        .document(signedIn.uid)
                syncUserProfileDoc(userRoot, signedIn.uid, appVersion, nowMs)
                val syncedPresets = syncPresets(userRoot, signedIn.uid, presets, nowMs)
                syncStatsDoc(userRoot, signedIn.uid, telemetry, nowMs)
                val summaryText =
                    "Synced $syncedPresets preset(s) & telemetry to tenant '${TenantConfig.APP_TENANT_ID}'."
                Result.success(
                    CloudSyncOutcome(
                        syncedAtMs = nowMs,
                        destinationPath = "tenants/${TenantConfig.APP_TENANT_ID}/users/${signedIn.uid}",
                        presetsSynced = syncedPresets,
                        summary = summaryText,
                    ),
                )
            } else {
                writeLocalPreviewSnapshot(signedIn, presets, telemetry, nowMs)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun syncUserProfileDoc(userRoot: DocumentReference, uid: String, appVersion: String, nowMs: Long) {
        val existingCreatedAt =
            runCatching { userRoot.get().await().getTimestamp("createdAt") }.getOrNull()
        val nowTs = Timestamp(Date(nowMs))
        val safeVersion = appVersion.trim().ifEmpty { "1.0.0" }.take(32)
        val deviceLabel = Build.MODEL.orEmpty().trim().ifEmpty { "Android" }.take(64)
        val payload =
            mapOf(
                "tenantId" to TenantConfig.APP_TENANT_ID,
                "ownerUid" to uid,
                "schemaVersion" to TenantConfig.SCHEMA_VERSION,
                "syncEnabled" to true,
                "appVersion" to safeVersion,
                "lastDeviceLabel" to deviceLabel,
                "createdAt" to (existingCreatedAt ?: nowTs),
                "updatedAt" to nowTs,
            )
        userRoot.set(payload).await()
    }

    private suspend fun syncPresets(
        userRoot: DocumentReference,
        uid: String,
        presets: List<RedactionPreset>,
        nowMs: Long,
    ): Int {
        val presetsCol = userRoot.collection("presets")
        val nowTs = Timestamp(Date(nowMs))
        var count = 0
        for (preset in presets) {
            val docId = preset.presetId.take(128)
            if (docId.isBlank()) continue
            val docRef = presetsCol.document(docId)
            val existingCreatedAt =
                runCatching { docRef.get().await().getTimestamp("createdAt") }.getOrNull()
            val payload =
                mapOf(
                    "tenantId" to TenantConfig.APP_TENANT_ID,
                    "ownerUid" to uid,
                    "presetId" to docId,
                    "name" to preset.name.trim().ifEmpty { "Preset" }.take(80),
                    "redactionStyle" to preset.redactionStyle.firestoreValue,
                    "blurRadius" to preset.blurRadius.coerceIn(1, 100),
                    "stripExif" to preset.stripExif,
                    "stripGps" to preset.stripGps,
                    "stripCameraModel" to preset.stripCameraModel,
                    "autoDetectFaces" to preset.autoDetectFaces,
                    "autoDetectText" to preset.autoDetectText,
                    "autoDetectPlates" to preset.autoDetectPlates,
                    "defaultExportFormat" to preset.defaultExportFormat.firestoreValue,
                    "exportQuality" to preset.exportQuality.coerceIn(50, 100),
                    "createdAt" to (existingCreatedAt ?: Timestamp(Date(preset.createdAtMs.coerceAtLeast(1L)))),
                    "updatedAt" to nowTs,
                )
            docRef.set(payload).await()
            count++
        }
        return count
    }

    private suspend fun syncStatsDoc(
        userRoot: DocumentReference,
        uid: String,
        telemetry: PrivacyTelemetry,
        nowMs: Long,
    ) {
        val statsRef = userRoot.collection("stats").document("summary")
        val existingCreatedAt =
            runCatching { statsRef.get().await().getTimestamp("createdAt") }.getOrNull()
        val nowTs = Timestamp(Date(nowMs))
        val payload =
            mutableMapOf<String, Any>(
                "tenantId" to TenantConfig.APP_TENANT_ID,
                "ownerUid" to uid,
                "totalPhotosScrubbed" to telemetry.totalPhotosScrubbed.coerceIn(0L, 10_000_000L).toInt(),
                "totalExifTagsRemoved" to telemetry.totalExifTagsRemoved.coerceIn(0L, 100_000_000L).toInt(),
                "totalRedactionRegions" to telemetry.totalRedactionRegions.coerceIn(0L, 100_000_000L).toInt(),
                "createdAt" to (existingCreatedAt ?: nowTs),
                "updatedAt" to nowTs,
            )
        if (telemetry.lastScrubAtMs > 0L) {
            payload["lastScrubAt"] = Timestamp(Date(telemetry.lastScrubAtMs))
        }
        statsRef.set(payload).await()
    }

    private fun writeLocalPreviewSnapshot(
        signedIn: AccountState.SignedIn?,
        presets: List<RedactionPreset>,
        telemetry: PrivacyTelemetry,
        nowMs: Long,
    ): Result<CloudSyncOutcome> {
        val dir = File(context.filesDir, "tenant_preview").apply { mkdirs() }
        val file = File(dir, "${TenantConfig.APP_TENANT_ID}-sync-preview.txt")
        val uid = signedIn?.uid ?: "local-preview"
        file.writeText(
            "tenant=${TenantConfig.APP_TENANT_ID}\n" +
                "uid=$uid\n" +
                "presets=${presets.size}\n" +
                "scrubbed=${telemetry.totalPhotosScrubbed}\n" +
                "exifStripped=${telemetry.totalExifTagsRemoved}\n",
            Charsets.UTF_8,
        )
        val path = "tenants/${TenantConfig.APP_TENANT_ID}/users/$uid (Preview)"
        return Result.success(
            CloudSyncOutcome(
                syncedAtMs = nowMs,
                destinationPath = path,
                presetsSynced = presets.size,
                summary = "Local Preview synced ${presets.size} preset(s) for tenant '${TenantConfig.APP_TENANT_ID}'.",
            ),
        )
    }

    override suspend fun deleteUserCloudData(uid: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val previewFile = File(context.filesDir, "tenant_preview/${TenantConfig.APP_TENANT_ID}-sync-preview.txt")
            if (previewFile.exists()) previewFile.delete()
            if (hasLiveFirebase() && uid.isNotBlank() && !uid.startsWith("preview-")) {
                val userRoot =
                    tenantFirestore()
                        .collection("tenants")
                        .document(TenantConfig.APP_TENANT_ID)
                        .collection("users")
                        .document(uid)
                val presetsSnap = userRoot.collection("presets").get().await()
                for (doc in presetsSnap.documents) {
                    doc.reference.delete().await()
                }
                val statsSnap = userRoot.collection("stats").get().await()
                for (doc in statsSnap.documents) {
                    doc.reference.delete().await()
                }
                userRoot.delete().await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
