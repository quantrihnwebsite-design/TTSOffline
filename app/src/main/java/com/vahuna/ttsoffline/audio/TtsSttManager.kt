package com.vahuna.ttsoffline.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.widget.Toast
import com.vahuna.ttsoffline.settings.AppSettings
import java.util.Locale

class TtsSttManager(private val context: Context, private val onTtsInitialized: (() -> Unit)? = null) {

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var currentRecognitionListener: RecognitionListener? = null
    private var isTtsReady = false
    private var isCurrentlyListening = false
    private var pendingSpeakText: Triple<String, String, Float>? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val appSettings = AppSettings(context)
    private var onTtsCompletedListener: (() -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var watchdogRunnable: Runnable? = null

    init {
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                tts?.setAudioAttributes(audioAttributes)

                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        onTtsCompletedListener?.invoke()
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onTtsCompletedListener?.invoke()
                    }
                })

                onTtsInitialized?.invoke()
                pendingSpeakText?.let { (text, lang, pan) ->
                    speak(text, lang, pan)
                    pendingSpeakText = null
                }
            }
        }

        try {
            tts = TextToSpeech(context, listener, "com.google.android.tts")
        } catch (e: Exception) {
            tts = TextToSpeech(context, listener)
        }
    }

    fun setOnTtsCompletedListener(listener: (() -> Unit)?) {
        this.onTtsCompletedListener = listener
    }

    fun isListening(): Boolean = isCurrentlyListening

    private fun getLocale(langCode: String): Locale {
        return when {
            langCode.lowercase().contains("en") -> Locale.ENGLISH
            langCode.lowercase().contains("zh") -> Locale.CHINESE
            langCode.lowercase().contains("ja") -> Locale.JAPAN
            langCode.lowercase().contains("vi") -> Locale.Builder().setLanguage("vi").setRegion("VN").build()
            else -> Locale.ENGLISH
        }
    }

    fun getAvailableVoices(): List<Voice> {
        return try {
            tts?.voices?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getInstalledOfflineVoices(): List<Voice> {
        val allVoices = getAvailableVoices()
        val offlineOnly = allVoices.filter { voice ->
            !voice.isNetworkConnectionRequired && !voice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
        return if (offlineOnly.isNotEmpty()) offlineOnly else allVoices.filter { !it.isNetworkConnectionRequired }
    }

    fun getVoicesForLanguage(langCode: String): List<Voice> {
        val lower = langCode.lowercase()
        val allVoices = getInstalledOfflineVoices()
        return allVoices.filter { voice ->
            val vLang = voice.locale.language.lowercase()
            when {
                lower.contains("vi") || lower.contains("vietnamese") || lower.contains("việt") -> vLang == "vi"
                lower.contains("zh") || lower.contains("chinese") || lower.contains("trung") -> vLang == "zh"
                lower.contains("ja") || lower.contains("japanese") || lower.contains("nhật") -> vLang == "ja"
                lower.contains("en") || lower.contains("english") || lower.contains("anh") -> vLang == "en"
                else -> vLang == "en"
            }
        }
    }

    fun getOfflineVoicesForLanguage(langCode: String): List<Voice> {
        return getVoicesForLanguage(langCode)
    }

    fun getAvailableSttEngines(): List<String> {
        return try {
            val intent = Intent("android.speech.RecognitionService")
            val services = context.packageManager.queryIntentServices(intent, 0)
            services.map { resolveInfo ->
                val pkg = resolveInfo.serviceInfo.packageName
                val name = resolveInfo.serviceInfo.name
                "$pkg\n  ($name)"
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * @param pan -1.0f for Left Ear, 1.0f for Right Ear, 0.0f for Main Speaker (Both)
     */
    fun speak(text: String, langCode: String, pan: Float = 0.0f) {
        if (text.isBlank()) return
        if (!isTtsReady) {
            pendingSpeakText = Triple(text, langCode, pan)
            return
        }
        try {
            audioManager.mode = AudioManager.MODE_NORMAL
            audioManager.isSpeakerphoneOn = (pan == 0.0f)

            val lower = langCode.lowercase()
            var isSet = false

            if (lower.contains("zh") || lower.contains("chinese") || lower.contains("trung")) {
                val candidateLocales = listOf(
                    Locale.CHINA,
                    Locale.SIMPLIFIED_CHINESE,
                    Locale.CHINESE,
                    Locale.TAIWAN,
                    Locale.TRADITIONAL_CHINESE,
                    Locale.Builder().setLanguage("zh").setRegion("CN").build(),
                    Locale.Builder().setLanguage("zh").build()
                )
                for (loc in candidateLocales) {
                    val res = tts?.setLanguage(loc)
                    if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                        isSet = true
                        break
                    }
                }
            } else if (lower.contains("vi") || lower.contains("vietnamese") || lower.contains("việt")) {
                val candidateLocales = listOf(
                    Locale.Builder().setLanguage("vi").setRegion("VN").build(),
                    Locale.Builder().setLanguage("vi").build()
                )
                for (loc in candidateLocales) {
                    val res = tts?.setLanguage(loc)
                    if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                        isSet = true
                        break
                    }
                }
            } else if (lower.contains("ja") || lower.contains("japanese") || lower.contains("nhật")) {
                val candidateLocales = listOf(
                    Locale.JAPAN,
                    Locale.JAPANESE,
                    Locale.Builder().setLanguage("ja").setRegion("JP").build()
                )
                for (loc in candidateLocales) {
                    val res = tts?.setLanguage(loc)
                    if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                        isSet = true
                        break
                    }
                }
            } else {
                tts?.setLanguage(Locale.US)
                isSet = true
            }

            if (!isSet) {
                Toast.makeText(
                    context,
                    "Thiết bị chưa cài gói âm thanh $langCode. Vui lòng vào Cài đặt Android > Phát âm văn bản để chọn Google TTS.",
                    Toast.LENGTH_LONG
                ).show()
            }

            tts?.setPitch(appSettings.ttsPitch)
            tts?.setSpeechRate(appSettings.ttsRate)

            val customVoiceName = appSettings.ttsVoiceName
            if (customVoiceName.isNotBlank()) {
                val matchedVoice = tts?.voices?.find { it.name == customVoiceName }
                if (matchedVoice != null) {
                    tts?.voice = matchedVoice
                }
            } else {
                val langVoices = getOfflineVoicesForLanguage(langCode)
                if (langVoices.isNotEmpty()) {
                    val bestVoice = langVoices.maxByOrNull { v ->
                        var score = 0
                        if (v.name.lowercase().contains("network")) score += 20
                        if (v.name.lowercase().contains("neural") || v.name.lowercase().contains("wavenet")) score += 30
                        if (v.quality == Voice.QUALITY_VERY_HIGH) score += 15
                        if (v.quality == Voice.QUALITY_HIGH) score += 10
                        score
                    }
                    if (bestVoice != null) {
                        tts?.voice = bestVoice
                    }
                }
            }

            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_PAN, pan)
            }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "utterance_${System.currentTimeMillis()}")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun cancelWatchdog() {
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }

    private fun createFreshSpeechRecognizer(): SpeechRecognizer {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        return speechRecognizer!!
    }

    fun startListening(
        langCode: String,
        onResult: (String) -> Unit,
        onError: (Int) -> Unit
    ) {
        try {
            tts?.stop() // Stop active TTS speech immediately so audio track is free for recording
        } catch (e: Exception) {
            e.printStackTrace()
        }
        startListeningInternal(langCode, retryCount = 0, onResult = onResult, onError = onError)
    }

    private fun startListeningInternal(
        langCode: String,
        retryCount: Int,
        onResult: (String) -> Unit,
        onError: (Int) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError(-1)
            return
        }

        cancelWatchdog()

        try {
            isCurrentlyListening = true
            val recognizer = createFreshSpeechRecognizer()

            currentRecognitionListener = object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    cancelWatchdog()
                    isCurrentlyListening = false
                    audioManager.mode = AudioManager.MODE_NORMAL
                }
                override fun onError(error: Int) {
                    cancelWatchdog()
                    isCurrentlyListening = false
                    audioManager.mode = AudioManager.MODE_NORMAL
                    if ((error == 12 || error == 13 || error == 5 || error == 2) && retryCount < 3) {
                        mainHandler.post {
                            startListeningInternal(langCode, retryCount + 1, onResult, onError)
                        }
                        return
                    }
                    onError(error)
                }
                override fun onResults(results: Bundle?) {
                    cancelWatchdog()
                    isCurrentlyListening = false
                    audioManager.mode = AudioManager.MODE_NORMAL
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        onResult(matches[0])
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            }

            recognizer.setRecognitionListener(currentRecognitionListener)

            val lowerLang = langCode.lowercase()
            val isChinese = lowerLang.contains("zh") || lowerLang.contains("chinese") || lowerLang.contains("trung")
            val isVietnamese = lowerLang.contains("vi") || lowerLang.contains("vietnamese") || lowerLang.contains("việt")
            val isJapanese = lowerLang.contains("ja") || lowerLang.contains("japanese") || lowerLang.contains("nhật")

            val langTag = when (retryCount) {
                0 -> when {
                    isChinese -> "zh-CN"
                    isVietnamese -> "vi-VN"
                    isJapanese -> "ja-JP"
                    else -> "en-US"
                }
                1 -> when {
                    isChinese -> "zh_CN"
                    isVietnamese -> "vi_VN"
                    isJapanese -> "ja_JP"
                    else -> "en_US"
                }
                2 -> when {
                    isChinese -> "zh"
                    isVietnamese -> "vi"
                    isJapanese -> "ja"
                    else -> "en"
                }
                else -> Locale.getDefault().language
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
                if (isChinese) {
                    putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", arrayOf("zh-CN", "zh_CN", "zh", "cmn-Hans-CN"))
                }
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            watchdogRunnable = Runnable {
                if (isCurrentlyListening) {
                    stopListening()
                    onError(-3)
                }
            }
            mainHandler.postDelayed(watchdogRunnable!!, 7000L)

            recognizer.startListening(intent)
        } catch (e: Exception) {
            cancelWatchdog()
            isCurrentlyListening = false
            audioManager.mode = AudioManager.MODE_NORMAL
            e.printStackTrace()
            onError(-2)
        }
    }

    fun stopListening() {
        try {
            cancelWatchdog()
            isCurrentlyListening = false
            audioManager.mode = AudioManager.MODE_NORMAL
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun shutdown() {
        try {
            cancelWatchdog()
            isCurrentlyListening = false
            audioManager.mode = AudioManager.MODE_NORMAL
            tts?.stop()
            tts?.shutdown()
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
