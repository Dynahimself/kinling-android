package dev.dyna.kinling

import android.app.Application
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.notify.CareNotifier

class KinlingApp : Application() {
    val store by lazy { KinlingStore(this) }

    override fun onCreate() {
        super.onCreate()
        CareNotifier.channels(this)
    }
}
