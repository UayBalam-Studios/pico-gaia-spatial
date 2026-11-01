package com.uaybalam.gaia.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.uaybalam.gaia.log.GaiaLog

class GaiaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        GaiaLog.evt("app_started")
        container = AppContainer(this)
        container.debugHooks.install(container)
        container.start()
        launch(::mainApp)
    }
}
