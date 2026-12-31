package dev.dyna.kinling

import android.app.Application
import dev.dyna.kinling.data.KinlingStore

class KinlingApp : Application() {
    val store by lazy { KinlingStore(this) }
}
