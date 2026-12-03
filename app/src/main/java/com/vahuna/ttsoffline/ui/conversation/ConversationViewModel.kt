package com.vahuna.ttsoffline.ui.conversation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.vahuna.ttsoffline.ai.TranslationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class TranslationEvent(
    val original: String,
    val translated: String,
    val speaker: String, // "A" or "B"
    val targetLang: String
)

class ConversationViewModel(application: Application) : AndroidViewModel(application) {

    private val translationManager = TranslationManager(application)

    private val _translationEvent = MutableLiveData<TranslationEvent>()
    val translationEvent: LiveData<TranslationEvent> = _translationEvent

    fun translateConversation(text: String, sourceLang: String, targetLang: String, speaker: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val translated = translationManager.translate(text, sourceLang, targetLang)
            _translationEvent.postValue(TranslationEvent(text, translated, speaker, targetLang))
        }
    }

    override fun onCleared() {
        super.onCleared()
        translationManager.close()
    }
}
