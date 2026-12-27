package io.appfactory.veilcam

import android.content.Context
import io.appfactory.veilcam.data.local.VeilCamDatabase
import io.appfactory.veilcam.data.preferences.UserPreferencesRepository
import io.appfactory.veilcam.data.repository.VeilCamRepository
import io.appfactory.veilcam.domain.processing.BatchScrubPipeline
import io.appfactory.veilcam.domain.processing.RedactionBitmapEngine
import io.appfactory.veilcam.domain.video.VideoRedactionPipeline
import io.appfactory.veilcam.platform.AccountAuthRepository
import io.appfactory.veilcam.platform.CloudSyncRepository
import io.appfactory.veilcam.platform.EntitlementRepository
import io.appfactory.veilcam.platform.InAppReviewHelper
import io.appfactory.veilcam.platform.LocalPreviewEntitlementRepository
import io.appfactory.veilcam.platform.PlatformFactory
import io.appfactory.veilcam.platform.VisionAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight manual dependency container for VeilCam (zero annotation processor overhead).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: VeilCamDatabase by lazy { VeilCamDatabase.getInstance(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val repository: VeilCamRepository by lazy {
        VeilCamRepository(database = database, preferencesRepository = preferencesRepository)
    }

    val entitlementRepository: EntitlementRepository by lazy {
        PlatformFactory.createEntitlementRepository(appContext)
    }
    val accountAuthRepository: AccountAuthRepository by lazy {
        PlatformFactory.createAccountAuthRepository(appContext)
    }
    val cloudSyncRepository: CloudSyncRepository by lazy {
        PlatformFactory.createCloudSyncRepository(appContext)
    }
    val visionAnalyzer: VisionAnalyzer by lazy {
        PlatformFactory.createVisionAnalyzer(appContext)
    }
    val inAppReviewHelper: InAppReviewHelper by lazy {
        PlatformFactory.createInAppReviewHelper()
    }
    val bitmapEngine: RedactionBitmapEngine by lazy {
        RedactionBitmapEngine(appContext)
    }
    val batchScrubPipeline: BatchScrubPipeline by lazy {
        BatchScrubPipeline(bitmapEngine, visionAnalyzer)
    }
    val videoRedactionPipeline: VideoRedactionPipeline by lazy {
        VideoRedactionPipeline(appContext, visionAnalyzer)
    }

    init {
        appScope.launch {
            runCatching { repository.ensureSeeded() }
        }
    }

    fun close() {
        appScope.cancel()
        (entitlementRepository as? LocalPreviewEntitlementRepository)?.close()
        runCatching { visionAnalyzer.close() }
    }
}
