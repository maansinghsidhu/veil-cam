package io.appfactory.veilcam.platform

import android.content.Context

object PlatformFactory {
    fun createEntitlementRepository(context: Context): EntitlementRepository =
        PlatformEntitlementRepository(context.applicationContext)

    fun createAccountAuthRepository(context: Context): AccountAuthRepository =
        PlatformAccountAuthRepository(context.applicationContext)

    fun createCloudSyncRepository(context: Context): CloudSyncRepository =
        PlatformCloudSyncRepository(context.applicationContext)

    fun createVisionAnalyzer(context: Context): VisionAnalyzer = PlatformVisionAnalyzer(context.applicationContext)

    fun createInAppReviewHelper(): InAppReviewHelper = PlatformInAppReviewHelper()
}
