package io.appfactory.veilcam

import android.app.Application

class VeilCamApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
