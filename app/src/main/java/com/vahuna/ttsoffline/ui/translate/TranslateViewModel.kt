package com.vahuna.ttsoffline.ui.translate

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.vahuna.ttsoffline.ai.TranslationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TranslateViewModel(application: Application) : AndroidViewModel(application) {

    private val translationManager = TranslationManager(application)

    private val _translatedText = MutableLiveData<String>()
    val translatedText: LiveData<String> = _translatedText

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _statusMessage = MutableLiveData<String>()
    val statusMessage: LiveData<String> = _statusMessage

    fun translate(text: String, sourceLang: String, targetLang: String) {
        if (text.isBlank()) {
            _translatedText.value = ""
            return
        }
        _isLoading.value = true
        _statusMessage.value = "Checking offline models & translating..."
        viewModelScope.launch(Dispatchers.IO) {
            // Ensure models are downloaded
            translationManager.downloadModelIfNeeded(sourceLang)
            translationManager.downloadModelIfNeeded(targetLang)

            val result = translationManager.translate(text, sourceLang, targetLang)
            _translatedText.postValue(result)
            _isLoading.postValue(false)
            _statusMessage.postValue("Offline AI Translation Ready")
        }
    }

    override fun onCleared() {
        super.onCleared()
        translationManager.close()
    }
}
