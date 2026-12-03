package com.vahuna.ttsoffline.ui.models

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.vahuna.ttsoffline.ai.LlmModelDownloader
import com.vahuna.ttsoffline.ai.TranslationManager
import com.vahuna.ttsoffline.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ModelsViewModel(application: Application) : AndroidViewModel(application) {

    private val translationManager = TranslationManager(application)
    private val llmDownloader = LlmModelDownloader(application)
    private val appSettings = AppSettings(application)

    private val _modelStatus = MutableLiveData<String>()
    val modelStatus: LiveData<String> = _modelStatus

    private val _downloadedMap = MutableLiveData<Map<String, Boolean>>()
    val downloadedMap: LiveData<Map<String, Boolean>> = _downloadedMap

    fun checkDownloadedStates() {
        viewModelScope.launch(Dispatchers.IO) {
            val enDownloaded = translationManager.isModelDownloaded("en")
            val zhDownloaded = translationManager.isModelDownloaded("zh")
            val viDownloaded = translationManager.isModelDownloaded("vi")
            val jaDownloaded = translationManager.isModelDownloaded("ja")

            val qwenDownloaded = llmDownloader.isModelDownloaded(LlmModelDownloader.QWEN_FILE_NAME)
            val llamaDownloaded = llmDownloader.isModelDownloaded(LlmModelDownloader.LLAMA_FILE_NAME)

            _downloadedMap.postValue(mapOf(
                "en" to enDownloaded,
                "zh" to zhDownloaded,
                "vi" to viDownloaded,
                "ja" to jaDownloaded,
                "qwen" to qwenDownloaded,
                "llama" to llamaDownloaded
            ))
        }
    }

    fun checkAndDownloadModel(langCode: String) {
        _modelStatus.value = "Đang tải gói ngôn ngữ $langCode..."
        viewModelScope.launch(Dispatchers.IO) {
            val success = translationManager.downloadModelIfNeeded(langCode)
            if (success) {
                _modelStatus.postValue("Đã tải xong gói $langCode!")
            } else {
                _modelStatus.postValue("Hoàn tất cấu hình $langCode.")
            }
            checkDownloadedStates()
        }
    }

    fun downloadLlmModel(modelType: String) {
        val (url, fileName, title) = when (modelType) {
            "qwen" -> Triple(LlmModelDownloader.QWEN_2_5_URL, LlmModelDownloader.QWEN_FILE_NAME, "Qwen 2.5 1.5B LLM")
            "llama" -> Triple(LlmModelDownloader.LLAMA_3_2_URL, LlmModelDownloader.LLAMA_FILE_NAME, "Llama 3.2 1B LLM")
            else -> return
        }

        try {
            llmDownloader.startDownload(url, fileName, title)
            val targetFile = llmDownloader.getModelFile(fileName)
            appSettings.customLlmPath = targetFile.absolutePath
            _modelStatus.value = "Đã bắt đầu tải $title xuống thanh thông báo Android!"
        } catch (e: Exception) {
            e.printStackTrace()
            _modelStatus.value = "Lỗi khi tải $title: ${e.localizedMessage}"
        }
    }

    override fun onCleared() {
        super.onCleared()
        translationManager.close()
    }
}
