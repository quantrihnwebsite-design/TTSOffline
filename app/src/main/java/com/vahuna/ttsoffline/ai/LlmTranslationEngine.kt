package com.vahuna.ttsoffline.ai

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LlmTranslationEngine(private val context: Context) {

    private var llmInference: LlmInference? = null
    private var currentModelPath: String? = null

    suspend fun translate(text: String, sourceLang: String, targetLang: String, modelPath: String): String {
        if (text.isBlank()) return ""

        return withContext(Dispatchers.IO) {
            try {
                if (modelPath.isBlank() || !File(modelPath).exists()) {
                    return@withContext "LLM Model file not found at path: '$modelPath'. Please select a valid Gemma 2B / Qwen 2.5 / Llama 3.2 model file in Settings."
                }

                if (llmInference == null || currentModelPath != modelPath) {
                    val options = LlmInference.LlmInferenceOptions.builder()
                        .setModelPath(modelPath)
                        .build()
                    llmInference = LlmInference.createFromOptions(context, options)
                    currentModelPath = modelPath
                }

                val prompt = "Translate the following text accurately from $sourceLang to $targetLang:\n$text\nTranslation:"
                val response = llmInference?.generateResponse(prompt) ?: "LLM generation error"
                response.trim()
            } catch (e: Exception) {
                e.printStackTrace()
                "LLM Translation Error: ${e.localizedMessage}. Falling back to ML Kit NMT."
            }
        }
    }

    fun close() {
        try {
            llmInference = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
