package com.molanko.avatargenerator.online

import android.graphics.Bitmap
import android.app.Activity

/**
 * Offline flavor: no Mojang / network skin fetch UI.
 */
object OnlineSkinExtras {
    fun show(
        activity: Activity,
        enabled: Boolean = true,
        onSkinLoaded: (Bitmap) -> Unit
    ) {
        // No-op in offline APK
    }
}
