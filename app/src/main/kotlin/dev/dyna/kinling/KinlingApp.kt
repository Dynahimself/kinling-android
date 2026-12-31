package dev.dyna.kinling

import android.app.Application
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.notify.CareNotifier
import dev.dyna.nullblock.ArcadeHost

class KinlingApp : Application() {
    val store by lazy { KinlingStore(this) }
    val arcade by lazy { ArcadeHost(this) }

    override fun onCreate() {
        super.onCreate()
        CareNotifier.channels(this)
    }
}
