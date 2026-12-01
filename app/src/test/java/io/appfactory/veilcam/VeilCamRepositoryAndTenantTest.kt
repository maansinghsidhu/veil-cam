package io.appfactory.veilcam

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.appfactory.veilcam.data.local.VeilCamDatabase
import io.appfactory.veilcam.data.preferences.UserPreferencesRepository
import io.appfactory.veilcam.data.repository.VeilCamRepository
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import io.appfactory.veilcam.platform.AccountState
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.EntitlementSource
import io.appfactory.veilcam.platform.LocalPreviewEntitlementRepository
import io.appfactory.veilcam.platform.PlatformFactory
import io.appfactory.veilcam.platform.TenantConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
    }
}
