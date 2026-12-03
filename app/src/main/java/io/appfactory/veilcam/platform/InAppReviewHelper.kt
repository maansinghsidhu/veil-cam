package io.appfactory.veilcam.platform

import android.app.Activity

interface InAppReviewHelper {
    fun requestReviewIfEligible(activity: Activity)
}
