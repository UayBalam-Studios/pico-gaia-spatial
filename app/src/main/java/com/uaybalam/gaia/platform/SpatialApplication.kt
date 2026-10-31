package com.uaybalam.gaia.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        GaiaLog.evt("app_started")
        launch(::mainApp)
    }
}
