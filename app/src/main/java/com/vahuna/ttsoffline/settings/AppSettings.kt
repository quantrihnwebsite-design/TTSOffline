package com.vahuna.ttsoffline.settings

import android.content.Context
import android.content.SharedPreferences

class AppSettings(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    companion object {
        const val MODEL_ML_KIT = "ML_KIT"
        const val MODEL_QWEN_2_5 = "QWEN_2_5"
        const val MODEL_LLAMA_3_2 = "LLAMA_3_2"

        private const val KEY_ACTIVE_MODEL = "key_active_model"
        private const val KEY_CUSTOM_LLM_PATH = "key_custom_llm_path"
        private const val KEY_AUTO_SPEAK = "key_auto_speak"
        private const val KEY_TTS_PITCH = "key_tts_pitch"
        private const val KEY_TTS_RATE = "key_tts_rate"
        private const val KEY_TTS_VOICE_NAME = "key_tts_voice_name"
    }

    var activeModel: String
        get() = prefs.getString(KEY_ACTIVE_MODEL, MODEL_ML_KIT) ?: MODEL_ML_KIT
        set(value) = prefs.edit().putString(KEY_ACTIVE_MODEL, value).apply()

    var customLlmPath: String
        get() = prefs.getString(KEY_CUSTOM_LLM_PATH, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_LLM_PATH, value).apply()

    var autoSpeakEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SPEAK, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SPEAK, value).apply()

    var ttsPitch: Float
        get() = prefs.getFloat(KEY_TTS_PITCH, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_TTS_PITCH, value).apply()

    var ttsRate: Float
        get() = prefs.getFloat(KEY_TTS_RATE, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_TTS_RATE, value).apply()

    var ttsVoiceName: String
        get() = prefs.getString(KEY_TTS_VOICE_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TTS_VOICE_NAME, value).apply()
}
