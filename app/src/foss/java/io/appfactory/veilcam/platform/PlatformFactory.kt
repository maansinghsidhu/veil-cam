package io.appfactory.veilcam.platform

import android.content.Context

object PlatformFactory {
    fun createEntitlementRepository(context: Context): EntitlementRepository =
        LocalPreviewEntitlementRepository(context.applicationContext)

    fun createAccountAuthRepository(@Suppress("UNUSED_PARAMETER") context: Context): AccountAuthRepository =
        PlatformAccountAuthRepository()

    fun createCloudSyncRepository(@Suppress("UNUSED_PARAMETER") context: Context): CloudSyncRepository =
        PlatformCloudSyncRepository()

    fun createVisionAnalyzer(context: Context): VisionAnalyzer = PlatformVisionAnalyzer(context.applicationContext)

    fun createInAppReviewHelper(): InAppReviewHelper = PlatformInAppReviewHelper()
}
