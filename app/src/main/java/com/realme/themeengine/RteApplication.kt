package com.realme.themeengine

import android.app.Application
import com.realme.themeengine.bridge.DeviceProbe
import com.realme.themeengine.bridge.RustEngine

class RteApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching {
            RustEngine.init(filesDir.absolutePath)
            val probe = DeviceProbe.probe(this)
            RustEngine.updateDeviceInfo(probe)
        }
    }
}
