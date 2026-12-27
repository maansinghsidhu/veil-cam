package io.appfactory.veilcam

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.appfactory.veilcam.data.backup.VaultBackupSerializer
import io.appfactory.veilcam.data.local.VeilCamDatabase
import io.appfactory.veilcam.data.preferences.UserPreferencesRepository
import io.appfactory.veilcam.data.repository.VeilCamRepository
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import io.appfactory.veilcam.platform.AccountState
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.BillingPlanOption
import io.appfactory.veilcam.platform.EntitlementSource
import io.appfactory.veilcam.platform.LocalPreviewEntitlementRepository
import io.appfactory.veilcam.platform.PlatformFactory
import io.appfactory.veilcam.platform.TenantConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class VeilCamRepositoryAndTenantTest {
    private lateinit var context: Context
    private lateinit var database: VeilCamDatabase
    private lateinit var prefsRepository: UserPreferencesRepository
    private lateinit var repository: VeilCamRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database =
            Room
                .inMemoryDatabaseBuilder(context, VeilCamDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        prefsRepository = UserPreferencesRepository(context)
        repository = VeilCamRepository(database = database, preferencesRepository = prefsRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun ensureSeededSeedsThreePresetsIdempotently() = runBlocking {
        repository.ensureSeeded()
        repository.ensureSeeded()

        val presets = repository.presets.first()
        assertEquals(3, presets.size)
        val names = presets.map { it.name }.toSet()
        assertTrue("Social Share (Faces + GPS)" in names)
        assertTrue("Marketplace Safe" in names)
        assertTrue("Whistleblower Lockdown" in names)
    }

    @Test
    fun recordScrubUpdatesHistoryAndTelemetry() = runBlocking {
        val beforeTelemetry = repository.telemetry.first()
        val record =
            ScrubAuditRecord(
                sourceName = "street_receipt.jpg",
                mediaType = "PHOTO",
                exifTagsStripped = 9,
                gpsLeakBlocked = true,
                facesMasked = 2,
                platesMasked = 1,
                piiMasked = 1,
                qrMasked = 1,
                manualMasks = 0,
                presetUsed = "Full Wipe",
                timestampMs = 1_700_000_500_000L,
            )

        repository.recordScrub(record)

        val history = repository.history.first()
        assertEquals(1, history.size)
        assertEquals("street_receipt.jpg", history.first().sourceName)

        val afterTelemetry = repository.telemetry.first()
        assertEquals(beforeTelemetry.totalPhotosScrubbed + 1L, afterTelemetry.totalPhotosScrubbed)
        assertEquals(beforeTelemetry.totalExifTagsRemoved + 9L, afterTelemetry.totalExifTagsRemoved)
        assertEquals(beforeTelemetry.totalRedactionRegions + 5L, afterTelemetry.totalRedactionRegions)
        assertEquals(beforeTelemetry.totalGpsLeaksBlocked + 1L, afterTelemetry.totalGpsLeaksBlocked)
    }

    @Test
    fun exportAndImportBackupJsonRoundTripsCleanly() = runBlocking {
        repository.ensureSeeded()
        repository.recordScrub(
            ScrubAuditRecord(
                sourceName = "doc_scan.jpg",
                mediaType = "PHOTO",
                exifTagsStripped = 6,
                gpsLeakBlocked = true,
                facesMasked = 1,
                platesMasked = 0,
                piiMasked = 2,
                qrMasked = 1,
                manualMasks = 0,
                presetUsed = "Full Wipe",
                timestampMs = 1_700_000_600_000L,
            ),
        )

        val exportedJson = repository.exportBackupJson()
        val secondDb =
            Room
                .inMemoryDatabaseBuilder(context, VeilCamDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        try {
            val secondRepo = VeilCamRepository(database = secondDb, preferencesRepository = prefsRepository)
            val importedCount = secondRepo.importBackupJson(exportedJson).getOrThrow()

            assertEquals(4, importedCount)
            assertEquals(3, secondRepo.presets.first().size)
            assertEquals("doc_scan.jpg", secondRepo.history.first().first().sourceName)
        } finally {
            secondDb.close()
        }
    }

    @Test
    fun tenantConfigAndEntitlementPreviewToggleWorkAtRuntime() = runBlocking {
        assertEquals("veil-cam", TenantConfig.APP_TENANT_ID)

        val entitlementRepo = LocalPreviewEntitlementRepository(context)
        entitlementRepo.setPreviewTier(AppTier.FREE)

        entitlementRepo.tier.test {
            assertEquals(AppTier.FREE, awaitItem())
            entitlementRepo.setPreviewTier(AppTier.PRO)
            assertEquals(AppTier.PRO, awaitItem())
            assertEquals(EntitlementSource.LOCAL_PREVIEW_UNLOCK, entitlementRepo.source.value)

            entitlementRepo.setPreviewTier(AppTier.FREE)
            assertEquals(AppTier.FREE, awaitItem())
            assertEquals(EntitlementSource.DEFAULT_FREE, entitlementRepo.source.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun platformAuthAndCloudSyncWorkSafelyUnderRobolectric() = runBlocking {
        val authRepo = PlatformFactory.createAccountAuthRepository(context)
        val syncRepo = PlatformFactory.createCloudSyncRepository(context)

        assertEquals(AccountState.SignedOut, authRepo.accountState.value)
        val signedIn = authRepo.signIn(null).getOrThrow()
        assertEquals(signedIn, authRepo.accountState.value)

        val syncOutcome =
            syncRepo
                .syncTenantMetadata(
                    accountState = signedIn,
                    presets = emptyList(),
                    telemetry = PrivacyTelemetry(totalPhotosScrubbed = 2L),
                    appVersion = "1.0.0",
                ).getOrThrow()
        assertEquals(0, syncOutcome.presetsSynced)
        assertTrue(syncOutcome.summary.isNotBlank())

        authRepo.signOut()
        assertEquals(AccountState.SignedOut, authRepo.accountState.value)

        val reSigned = authRepo.signIn(null).getOrThrow()
        var deletedUid: String? = null
        authRepo.deleteAccount { uid ->
            deletedUid = uid
            syncRepo.deleteUserCloudData(uid)
        }.getOrThrow()
        assertEquals(reSigned.uid, deletedUid)
        assertEquals(AccountState.SignedOut, authRepo.accountState.value)
    }

    @Test
    fun getCurrentTelemetryHandlesCorruptedDataStoreSafely() = runBlocking {
        val corruptFile = File(context.cacheDir, "corrupt_prefs_${System.nanoTime()}.preferences_pb")
        corruptFile.writeBytes(byteArrayOf(0xFF.toByte(), 0x00, 0x12, 0x34, 0x56, 0x78))
        val isolatedRepo =
            UserPreferencesRepository(
                context = context,
                dataStore = UserPreferencesRepository.createIsolatedDataStore { corruptFile },
            )

        val telemetry = isolatedRepo.getCurrentTelemetry()
        assertEquals(0L, telemetry.totalPhotosScrubbed)
        assertEquals(0L, telemetry.totalExifTagsRemoved)

        val ioFailingDataStore =
            object : DataStore<Preferences> {
                override val data: Flow<Preferences> = flow { throw IOException("Disk read failure") }

                override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                    throw IOException("Disk write failure")
            }
        val ioFailingRepo = UserPreferencesRepository(context = context, dataStore = ioFailingDataStore)
        val fallbackTelemetry = ioFailingRepo.getCurrentTelemetry()
        assertEquals(0L, fallbackTelemetry.totalPhotosScrubbed)
        assertEquals(0L, fallbackTelemetry.totalExifTagsRemoved)
    }

    @Test
    fun presetsOnlyImportPreservesHigherExistingTelemetryCounters() = runBlocking {
        prefsRepository.recordScrubTelemetry(
            tagsStripped = 14,
            regionsApplied = 4,
            gpsBlocked = true,
            timestampMs = 1_700_000_999_000L,
        )
        val before = prefsRepository.getCurrentTelemetry()
        assertTrue(before.totalPhotosScrubbed >= 1L)
        assertTrue(before.totalExifTagsRemoved >= 14L)

        val presetsOnlyJson =
            VaultBackupSerializer().encode(
                presets =
                listOf(
                    RedactionPreset(
                        presetId = "preset_imported_only",
                        name = "Imported Only",
                        redactionStyle = RedactionStyle.PIXELATE,
                        blurRadius = 70,
                        stripExif = true,
                        stripGps = true,
                        stripCameraModel = true,
                        autoDetectFaces = true,
                        autoDetectText = false,
                        autoDetectPlates = false,
                        defaultExportFormat = ExportFormat.JPEG,
                        exportQuality = 92,
                        createdAtMs = 1_700_000_000_000L,
                        updatedAtMs = 1_700_000_000_000L,
                    ),
                ),
                history = emptyList(),
                telemetry = PrivacyTelemetry(),
            )
        repository.importBackupJson(presetsOnlyJson).getOrThrow()

        val after = prefsRepository.getCurrentTelemetry()
        assertEquals(before.totalPhotosScrubbed, after.totalPhotosScrubbed)
        assertEquals(before.totalExifTagsRemoved, after.totalExifTagsRemoved)
        assertEquals(before.totalRedactionRegions, after.totalRedactionRegions)
        assertEquals(before.totalGpsLeaksBlocked, after.totalGpsLeaksBlocked)
    }

    @Test
    fun billingPlansNormalizedRectAndOversizedBackupAreGuarded() = runBlocking {
        assertEquals(
            BillingPlanOption.MONTHLY,
            BillingPlanOption.fromProductId("veilcam_pro_monthly"),
        )
        assertEquals(
            BillingPlanOption.YEARLY,
            BillingPlanOption.fromProductId("veilcam_pro_yearly"),
        )
        assertEquals(
            BillingPlanOption.LIFETIME,
            BillingPlanOption.fromProductId("veilcam_pro_lifetime"),
        )

        val entRepo = LocalPreviewEntitlementRepository(context)
        try {
            assertFalse(entRepo.isBillingLive)
            assertEquals(
                AppTier.PRO,
                entRepo.purchaseOrPreviewUpgrade(BillingPlanOption.YEARLY, null).getOrNull(),
            )
            assertEquals(AppTier.PRO, entRepo.tier.value)
            assertEquals(AppTier.PRO, entRepo.restorePurchases().getOrNull())
        } finally {
            entRepo.setPreviewTier(AppTier.FREE)
            entRepo.close()
        }

        val sanitized = NormalizedRect(Float.NaN, Float.POSITIVE_INFINITY, -1f, Float.NaN).clamped()
        assertTrue(sanitized.left.isFinite() && sanitized.top.isFinite())
        assertTrue(sanitized.right.isFinite() && sanitized.bottom.isFinite())
        assertTrue(sanitized.left in 0f..1f && sanitized.right in 0f..1f)

        val oversized = "x".repeat(5 * 1024 * 1024 + 16)
        assertTrue(VaultBackupSerializer().decode(oversized).isFailure)
    }
}
