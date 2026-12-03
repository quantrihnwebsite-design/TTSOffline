package com.vahuna.ttsoffline.ai

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.vahuna.ttsoffline.settings.AppSettings
import kotlinx.coroutines.tasks.await

class TranslationManager(private val context: Context) {

    private val appSettings = AppSettings(context)
    private val llmEngine = LlmTranslationEngine(context)

    companion object {
        const val LANG_ENGLISH = "en"
        const val LANG_CHINESE = "zh"
        const val LANG_VIETNAMESE = "vi"
        const val LANG_JAPANESE = "ja"

        fun getMlKitLanguageCode(code: String): String {
            val lower = code.lowercase()
            return when {
                lower.contains("vi") || lower.contains("vietnamese") || lower.contains("việt") -> TranslateLanguage.VIETNAMESE
                lower.contains("zh") || lower.contains("chinese") || lower.contains("trung") -> TranslateLanguage.CHINESE
                lower.contains("ja") || lower.contains("japanese") || lower.contains("nhật") -> TranslateLanguage.JAPANESE
                lower.contains("en") || lower.contains("english") || lower.contains("anh") -> TranslateLanguage.ENGLISH
                else -> TranslateLanguage.ENGLISH
            }
        }
    }

    private val activeTranslators = mutableMapOf<String, Translator>()

    suspend fun downloadModelIfNeeded(languageCode: String): Boolean {
        val mlKitLang = getMlKitLanguageCode(languageCode)
        val remoteModel = TranslateRemoteModel.Builder(mlKitLang).build()
        val conditions = DownloadConditions.Builder().build()
        
        try {
            RemoteModelManager.getInstance()
                .download(remoteModel, conditions)
                .await()
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    suspend fun isModelDownloaded(languageCode: String): Boolean {
        val mlKitLang = getMlKitLanguageCode(languageCode)
        try {
            val downloadedModels = RemoteModelManager.getInstance()
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .await()
            return downloadedModels.any { it.language == mlKitLang }
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    private suspend fun getTranslator(sourceLang: String, targetLang: String): Translator? {
        val src = getMlKitLanguageCode(sourceLang)
        val tgt = getMlKitLanguageCode(targetLang)
        val key = "$src->$tgt"

        activeTranslators[key]?.let { return it }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(src)
            .setTargetLanguage(tgt)
            .build()
        val translator = Translation.getClient(options)

        val srcDownloaded = isModelDownloaded(src)
        val tgtDownloaded = isModelDownloaded(tgt)

        if (!srcDownloaded || !tgtDownloaded) {
            try {
                val conditions = DownloadConditions.Builder().build()
                translator.downloadModelIfNeeded(conditions).await()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        activeTranslators[key] = translator
        return translator
    }

    suspend fun translate(text: String, sourceLang: String, targetLang: String): String {
        if (text.isBlank()) return ""
        val srcCode = getMlKitLanguageCode(sourceLang)
        val tgtCode = getMlKitLanguageCode(targetLang)
        if (srcCode == tgtCode) return text

        if (appSettings.activeModel != AppSettings.MODEL_ML_KIT) {
            val llmResult = llmEngine.translate(text, sourceLang, targetLang, appSettings.customLlmPath)
            if (!llmResult.startsWith("LLM Model file not found") && !llmResult.startsWith("LLM Translation Error")) {
                return llmResult
            }
            // Fallback to ML Kit if LLM file is missing or still downloading
            val fallbackTranslator = getTranslator(sourceLang, targetLang)
            if (fallbackTranslator != null) {
                try {
                    return fallbackTranslator.translate(text).await()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            return llmResult
        }

        val translator = getTranslator(sourceLang, targetLang) ?: return "Lỗi khởi tạo bộ dịch ML Kit"
        try {
            return translator.translate(text).await()
        } catch (e: Exception) {
            e.printStackTrace()
            return "Lỗi dịch thuật: Vui lòng vào màn hình 'AI Models' để kiểm tra tải gói ngôn ngữ."
        }
    }

    fun close() {
        for (translator in activeTranslators.values) {
            translator.close()
        }
        activeTranslators.clear()
        llmEngine.close()
    }
}
