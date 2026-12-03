package com.vahuna.ttsoffline.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.vahuna.ttsoffline.settings.AppSettings

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    val appSettings = AppSettings(application)

    fun updateModel(model: String) {
        appSettings.activeModel = model
    }

    fun updateLlmPath(path: String) {
        appSettings.customLlmPath = path
    }

    fun updatePitch(pitch: Float) {
        appSettings.ttsPitch = pitch
    }

    fun updateRate(rate: Float) {
        appSettings.ttsRate = rate
    }
}
