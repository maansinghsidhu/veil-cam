package io.appfactory.veilcam.platform

import android.content.Context

object PlatformFactory {
    fun createAccountAuthRepository(@Suppress("UNUSED_PARAMETER") context: Context): AccountAuthRepository =
        PlatformAccountAuthRepository()

    fun createCloudSyncRepository(@Suppress("UNUSED_PARAMETER") context: Context): CloudSyncRepository =
        PlatformCloudSyncRepository()

    fun createVisionAnalyzer(context: Context): VisionAnalyzer = PlatformVisionAnalyzer(context.applicationContext)

    fun createInAppReviewHelper(): InAppReviewHelper = PlatformInAppReviewHelper()
}
