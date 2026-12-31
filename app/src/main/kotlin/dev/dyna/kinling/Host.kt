package dev.dyna.kinling

import android.os.Build

internal object Host {
    val waydroid by lazy {
        listOf(Build.BRAND, Build.PRODUCT, Build.MODEL, Build.DEVICE, Build.MANUFACTURER).any {
            it?.contains("waydroid", true) == true
        }
    }
    val x86 by lazy { Build.SUPPORTED_ABIS.firstOrNull()?.startsWith("x86") == true }

    fun wide(width: Float, height: Float) =
        width >= 760 || (width > height && width >= if (waydroid || x86) 500 else 560)
}
