package com.vahuna.ttsoffline.ui.common

import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.vahuna.ttsoffline.R

/**
 * Gives a mic button a visible "listening" state (red + optional label) and restores
 * its original look afterwards.
 *
 * @param listeningText label while listening; pass null for icon-only buttons.
 */
class MicIndicator(
    private val button: MaterialButton,
    private val listeningText: CharSequence? = null
) {
    private val idleTint: ColorStateList? = button.backgroundTintList
    private val idleText: CharSequence = button.text

    fun setListening(listening: Boolean) {
        if (listening) {
            button.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(button.context, R.color.mic_active))
            if (listeningText != null) button.text = listeningText
        } else {
            button.backgroundTintList = idleTint
            button.text = idleText
        }
    }
}
