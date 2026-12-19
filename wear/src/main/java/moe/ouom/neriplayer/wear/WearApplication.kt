package moe.ouom.neriplayer.wear

import android.app.Application
import moe.ouom.neriplayer.wear.wiring.WearContainer

class WearApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WearContainer.initialize(this)
    }
}
