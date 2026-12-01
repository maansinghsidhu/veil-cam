package io.appfactory.veilcam

import android.app.Application
import android.net.Uri
import io.appfactory.veilcam.data.backup.VaultBackupSerializer
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.ui.screens.studio.StudioViewModel
import io.appfactory.veilcam.ui.screens.vault.CreatePresetRequest
import io.appfactory.veilcam.ui.screens.vault.VaultViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudioAndVaultViewModelTest {
    private lateinit var app: Application
    private lateinit var container: AppContainer
    private var studioVm: StudioViewModel? = null
    private var vaultVm: VaultViewModel? = null

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        container = AppContainer(app)
        runBlocking {
            container.entitlementRepository.setPreviewTier(AppTier.FREE)
            container.repository.ensureSeeded()
        }
    }

    @After
    fun tearDown() {
        studioVm?.dispose()
        vaultVm?.dispose()
        container.close()
        runCatching {
            if (container.database.isOpen) {
                container.database.close()
            }
        }
    }

    @Test
    fun studioLoadSampleManualMasksUndoRedoAndProExportFlow() = runBlocking {
        val vm = createStudioViewModel()

        vm.loadSamplePhoto()
        waitUntilState {
            vm.uiState.value.originalBitmap != null && !vm.uiState.value.isScanning
        }
        assertNotNull(vm.uiState.value.diffReport)
        assertTrue(vm.uiState.value.diffReport!!.gpsRemoved)

        val initialCount = vm.uiState.value.masks.size
        vm.addManualRect(NormalizedRect(0.15f, 0.15f, 0.38f, 0.35f))
        ShadowLooper.idleMainLooper()
        assertEquals(initialCount + 1, vm.uiState.value.masks.size)
        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)

        val addedMask = vm.uiState.value.masks.last()
        vm.toggleMask(addedMask.id)
        ShadowLooper.idleMainLooper()
        assertFalse(vm.uiState.value.masks.first { it.id == addedMask.id }.isEnabled)

        vm.undo()
        ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.masks.first { it.id == addedMask.id }.isEnabled)
        assertTrue(vm.uiState.value.canRedo)

        vm.redo()
        ShadowLooper.idleMainLooper()
        assertFalse(vm.uiState.value.masks.first { it.id == addedMask.id }.isEnabled)
        assertFalse(vm.uiState.value.canRedo)

        assertEquals(AppTier.FREE, vm.tier.value)
        vm.scanCategory(detectPlates = true)
        ShadowLooper.idleMainLooper()
        assertNotNull(vm.uiState.value.proPromptFeature)

        vm.enableProPreview()
        waitUntilState {
            vm.tier.value == AppTier.PRO && vm.uiState.value.proPromptFeature == null
        }
        assertEquals(AppTier.PRO, vm.tier.value)

        vm.exportPhoto(saveToGallery = false, openShareSheet = true)
        waitUntilState {
            vm.uiState.value.lastExportResult != null && !vm.uiState.value.isExporting
        }
        assertNotNull(vm.uiState.value.lastExportResult)
        assertNotNull(vm.uiState.value.pendingShareUri)
        assertNull(vm.uiState.value.proPromptFeature)
        assertTrue(vm.uiState.value.lastExportResult!!.cachedFile.exists())
    }

    @Test
    fun vaultCreateDeletePresetAndInvalidBackupImportHandleCleanly() = runBlocking {
        val vm = createVaultViewModel()
        waitUntilState { vm.uiState.value.presets.size >= 3 }

        vm.createPreset(
            CreatePresetRequest(
                name = "Court Evidence",
                style = RedactionStyle.SOLID_BLACK,
                intensity = 95,
                stripGps = true,
                stripCameraModel = true,
                detectFaces = true,
                detectPlates = true,
                detectText = true,
            ),
        )
        waitUntilState { vm.uiState.value.presets.any { it.name == "Court Evidence" } }
        val created = vm.uiState.value.presets.first { it.name == "Court Evidence" }
        assertTrue(container.repository.presets.first().any { it.presetId == created.presetId })

        vm.deletePreset(created.presetId)
        waitUntilState { vm.uiState.value.presets.none { it.presetId == created.presetId } }
        assertTrue(container.repository.presets.first().none { it.presetId == created.presetId })

        val badBackupFile = File(app.cacheDir, "invalid_backup.json").apply {
            writeText("{invalid-backup-json")
        }
        vm.importBackupUri(Uri.fromFile(badBackupFile))
        waitUntilState { !vm.uiState.value.statusMessage.isNullOrBlank() }
        assertTrue(vm.uiState.value.statusMessage!!.isNotBlank())
    }

    @Test
    fun importBackupJsonResetsHistoryIdsToAvoidOverwritingLocalRows() = runBlocking {
        container.repository.recordScrub(
            ScrubAuditRecord(
                sourceName = "local_existing.jpg",
                mediaType = "PHOTO",
                exifTagsStripped = 4,
                gpsLeakBlocked = true,
                facesMasked = 1,
                platesMasked = 0,
                piiMasked = 0,
                qrMasked = 0,
                manualMasks = 0,
                presetUsed = "Full Wipe",
                timestampMs = 1_700_000_001_000L,
            ),
        )
        val localRecord = container.repository.history.first().single()

        val backupJson =
            VaultBackupSerializer().encode(
                presets = emptyList(),
                history =
                listOf(
                    ScrubAuditRecord(
                        id = localRecord.id,
                        sourceName = "imported_remote.jpg",
                        mediaType = "PHOTO",
                        exifTagsStripped = 7,
                        gpsLeakBlocked = false,
                        facesMasked = 0,
                        platesMasked = 1,
                        piiMasked = 0,
                        qrMasked = 0,
                        manualMasks = 1,
                        presetUsed = "Marketplace Safe",
                        timestampMs = 1_700_000_002_000L,
                    ),
                ),
                telemetry = PrivacyTelemetry(),
            )

        val importedCount = container.repository.importBackupJson(backupJson).getOrThrow()
        assertEquals(1, importedCount)

        val allHistory = container.repository.history.first()
        assertEquals(2, allHistory.size)
        val localPreserved = allHistory.first { it.sourceName == "local_existing.jpg" }
        val importedAdded = allHistory.first { it.sourceName == "imported_remote.jpg" }
        assertEquals(localRecord.id, localPreserved.id)
        assertNotEquals(localRecord.id, importedAdded.id)
    }

    private fun createStudioViewModel(): StudioViewModel = StudioViewModel(
        context = app,
        repository = container.repository,
        bitmapEngine = container.bitmapEngine,
        visionAnalyzer = container.visionAnalyzer,
        entitlementRepository = container.entitlementRepository,
    ).also { studioVm = it }

    private fun createVaultViewModel(): VaultViewModel = VaultViewModel(
        context = app,
        repository = container.repository,
        preferencesRepository = container.preferencesRepository,
    ).also { vaultVm = it }

    private suspend fun waitUntilState(timeoutMs: Long = 10_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            delay(25L)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("Timed out waiting for expected ViewModel state", condition())
    }
}
