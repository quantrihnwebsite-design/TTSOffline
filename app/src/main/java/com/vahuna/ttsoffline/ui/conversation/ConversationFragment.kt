package com.vahuna.ttsoffline.ui.conversation

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.Voice
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.vahuna.ttsoffline.audio.HeadsetAudioManager
import com.vahuna.ttsoffline.audio.TtsSttManager
import com.vahuna.ttsoffline.R
import com.vahuna.ttsoffline.databinding.FragmentConversationBinding
import com.vahuna.ttsoffline.ui.common.LanguageAdapter
import com.vahuna.ttsoffline.ui.common.MicIndicator
import com.vahuna.ttsoffline.settings.AppSettings

class ConversationFragment : Fragment() {

    private var _binding: FragmentConversationBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: ConversationViewModel
    private lateinit var ttsSttManager: TtsSttManager
    private lateinit var headsetAudioManager: HeadsetAudioManager
    private lateinit var appSettings: AppSettings

    private val languages = arrayOf("Tiếng Việt (VI)", "Tiếng Trung (ZH)", "Tiếng Anh (EN)", "Tiếng Nhật (JA)")
    private var availableVoicesForTarget = listOf<Voice>()

    private lateinit var micIndicatorA: MicIndicator
    private lateinit var micIndicatorB: MicIndicator

    private var activeHandsFreeSpeaker = "A"
    private var activeSpeechSpeaker = "A"
    private val mainHandler = Handler(Looper.getMainLooper())

    private val speechIntentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty() && _binding != null) {
                val spoken = matches[0]
                val langA = binding.spinnerPersonALang.selectedItem.toString()
                val langB = binding.spinnerPersonBLang.selectedItem.toString()

                if (activeSpeechSpeaker == "A") {
                    binding.tvPersonAText.text = spoken
                    viewModel.translateConversation(spoken, langA, langB, speaker = "A")
                } else {
                    binding.tvPersonBText.text = spoken
                    viewModel.translateConversation(spoken, langB, langA, speaker = "B")
                }
            }
        }
    }

    private fun launchSystemSpeechDialog(langCode: String, speaker: String) {
        activeSpeechSpeaker = speaker
        val lowerLang = langCode.lowercase()
        val langTag = when {
            lowerLang.contains("zh") || lowerLang.contains("chinese") || lowerLang.contains("trung") -> "zh-CN"
            lowerLang.contains("vi") || lowerLang.contains("vietnamese") || lowerLang.contains("việt") -> "vi-VN"
            lowerLang.contains("ja") || lowerLang.contains("japanese") || lowerLang.contains("nhật") -> "ja-JP"
            else -> "en-US"
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Đang nghe (${if (speaker == "A") "Người 1" else "Người 2"})...")
        }
        try {
            speechIntentLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Lỗi thu âm hệ thống: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        viewModel = ViewModelProvider(this)[ConversationViewModel::class.java]
        _binding = FragmentConversationBinding.inflate(inflater, container, false)
        ttsSttManager = TtsSttManager(requireContext()) {
            updateVoiceSpinnerForTarget()
        }
        appSettings = AppSettings(requireContext())

        headsetAudioManager = HeadsetAudioManager(requireContext()) { isConnected ->
            updateHeadsetStatus(isConnected)
        }

        updateHeadsetStatus(headsetAudioManager.isHeadsetConnected())
        setupSpinners()
        setupListeners()
        observeViewModel()

        ttsSttManager.setOnTtsCompletedListener {
            if (_binding != null && binding.switchHandsFree.isChecked) {
                mainHandler.postDelayed({
                    val nextSpeaker = if (activeHandsFreeSpeaker == "A") "B" else "A"
                    startHandsFreeTurn(nextSpeaker)
                }, 1200)
            }
        }

        return binding.root
    }

    private fun updateVoiceSpinnerForTarget() {
        if (_binding == null) return
        val targetLang = binding.spinnerPersonBLang.selectedItem?.toString() ?: "Chinese"
        availableVoicesForTarget = ttsSttManager.getOfflineVoicesForLanguage(targetLang)

        val voiceNames = mutableListOf("🤖 Giọng AI tự động (Tối ưu nhất)", "👨 Giọng Nam (Trầm)", "👩 Giọng Nữ (Cao)")
        voiceNames.addAll(availableVoicesForTarget.mapIndexed { idx, voice ->
            val isLocal = if (!voice.isNetworkConnectionRequired) " (Offline)" else ""
            "🔊 Giọng ${idx + 1}: ${voice.name.substringAfterLast("-").uppercase()}$isLocal"
        })

        val voiceAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, voiceNames)
        binding.spinnerQuickVoice.adapter = voiceAdapter

        val savedVoice = appSettings.ttsVoiceName
        val matchedIdx = availableVoicesForTarget.indexOfFirst { it.name == savedVoice }
        if (matchedIdx >= 0) {
            binding.spinnerQuickVoice.setSelection(matchedIdx + 3)
        } else {
            when (appSettings.ttsPitch) {
                0.8f -> binding.spinnerQuickVoice.setSelection(1)
                1.2f -> binding.spinnerQuickVoice.setSelection(2)
                else -> binding.spinnerQuickVoice.setSelection(0)
            }
        }

        binding.spinnerQuickVoice.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                when (position) {
                    0 -> {
                        appSettings.ttsPitch = 1.0f
                        appSettings.ttsVoiceName = ""
                    }
                    1 -> {
                        appSettings.ttsPitch = 0.8f // Male
                        appSettings.ttsVoiceName = ""
                    }
                    2 -> {
                        appSettings.ttsPitch = 1.2f // Female
                        appSettings.ttsVoiceName = ""
                    }
                    else -> {
                        val chosenIndex = position - 3
                        if (chosenIndex in availableVoicesForTarget.indices) {
                            val chosenVoice = availableVoicesForTarget[chosenIndex]
                            appSettings.ttsVoiceName = chosenVoice.name
                            appSettings.ttsPitch = 1.0f
                        }
                    }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupSpinners() {
        micIndicatorA = MicIndicator(binding.btnMicPersonA, getString(R.string.action_listening))
        micIndicatorB = MicIndicator(binding.btnMicPersonB, getString(R.string.action_listening))
        binding.spinnerPersonALang.adapter = LanguageAdapter(requireContext(), languages)
        binding.spinnerPersonBLang.adapter = LanguageAdapter(requireContext(), languages)

        binding.spinnerPersonALang.setSelection(0) // Default Vietnamese
        binding.spinnerPersonBLang.setSelection(1) // Default Chinese

        binding.spinnerPersonBLang.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateVoiceSpinnerForTarget()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        updateVoiceSpinnerForTarget()
    }

    private fun updateHeadsetStatus(isConnected: Boolean) {
        if (_binding == null) return
        val icon = if (isConnected) R.drawable.ic_headset else R.drawable.ic_volume_up
        binding.tvHeadsetStatus.setText(if (isConnected) R.string.headset_connected else R.string.headset_speaker)
        binding.tvHeadsetStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
    }

    private fun detectLanguageAndRoute(spoken: String) {
        val langA = binding.spinnerPersonALang.selectedItem.toString()
        val langB = binding.spinnerPersonBLang.selectedItem.toString()

        val isChinese = spoken.contains(Regex("[\\u4e00-\\u9fa5]"))
        val isJapanese = spoken.contains(Regex("[\\u3040-\\u30ff\\u3400-\\u4dbf]"))
        val isVietnamese = spoken.contains(Regex("[àáảãạâầấẩẫậăằắẳẵặèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ]"))

        when {
            isChinese && langB.lowercase().contains("zh") -> {
                binding.tvPersonBText.text = spoken
                viewModel.translateConversation(spoken, langB, langA, speaker = "B")
            }
            isJapanese && langB.lowercase().contains("ja") -> {
                binding.tvPersonBText.text = spoken
                viewModel.translateConversation(spoken, langB, langA, speaker = "B")
            }
            isVietnamese && langA.lowercase().contains("vi") -> {
                binding.tvPersonAText.text = spoken
                viewModel.translateConversation(spoken, langA, langB, speaker = "A")
            }
            else -> {
                if (activeHandsFreeSpeaker == "A") {
                    binding.tvPersonAText.text = spoken
                    viewModel.translateConversation(spoken, langA, langB, speaker = "A")
                } else {
                    binding.tvPersonBText.text = spoken
                    viewModel.translateConversation(spoken, langB, langA, speaker = "B")
                }
            }
        }
    }

    private fun startHandsFreeTurn(speaker: String) {
        if (_binding == null || !binding.switchHandsFree.isChecked) return
        activeHandsFreeSpeaker = speaker

        if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(requireActivity(), arrayOf(android.Manifest.permission.RECORD_AUDIO), 101)
            binding.switchHandsFree.isChecked = false
            return
        }

        val currentLang = if (speaker == "A") binding.spinnerPersonALang.selectedItem.toString() else binding.spinnerPersonBLang.selectedItem.toString()
        val speakerLabel = getString(if (speaker == "A") R.string.person_1 else R.string.person_2)
        Toast.makeText(requireContext(), "$speakerLabel · ${currentLang.substringBefore(" (")}…", Toast.LENGTH_SHORT).show()

        ttsSttManager.startListening(currentLang, { spoken ->
            detectLanguageAndRoute(spoken)
        }, { err ->
            Log.e("STT_DEBUG", "HandsFree Mic Error Code: $err")
            if (_binding != null && binding.switchHandsFree.isChecked) {
                mainHandler.postDelayed({ startHandsFreeTurn(if (speaker == "A") "B" else "A") }, 1200)
            }
        })
    }

    private fun setupListeners() {
        binding.switchHandsFree.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                Toast.makeText(requireContext(), "Đã bật chế độ nghe liên tục", Toast.LENGTH_SHORT).show()
                startHandsFreeTurn("A")
            } else {
                ttsSttManager.stopListening()
                Toast.makeText(requireContext(), "Đã tắt chế độ lắng nghe liên tục.", Toast.LENGTH_SHORT).show()
            }
        }

        // Person A speaks -> Translate to Person B's language
        binding.btnMicPersonA.setOnClickListener {
            if (binding.switchHandsFree.isChecked) {
                Toast.makeText(requireContext(), "Đang ở chế độ tự động nhận diện liên tục!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(requireActivity(), arrayOf(android.Manifest.permission.RECORD_AUDIO), 101)
                Toast.makeText(requireContext(), "Vui lòng cấp quyền Micro", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val srcLang = binding.spinnerPersonALang.selectedItem.toString()
            val tgtLang = binding.spinnerPersonBLang.selectedItem.toString()

            micIndicatorA.setListening(true)
            ttsSttManager.startListening(srcLang, { spoken ->
                if (_binding == null) return@startListening
                micIndicatorA.setListening(false)
                binding.tvPersonAText.text = spoken
                viewModel.translateConversation(spoken, srcLang, tgtLang, speaker = "A")
            }, { err ->
                if (_binding == null) return@startListening
                micIndicatorA.setListening(false)
                Log.e("STT_DEBUG", "Person A Mic Error Code: $err")
                if (err == 2 || err == 4 || err == 5 || err == 11 || err == 12 || err == 13) {
                    launchSystemSpeechDialog(srcLang, speaker = "A")
                } else if (err != SpeechRecognizer.ERROR_NO_MATCH && err != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    Toast.makeText(requireContext(), "Vui lòng bấm nói lại", Toast.LENGTH_SHORT).show()
                }
            })
        }

        val speakActionA = {
            val text = binding.tvPersonAText.text.toString()
            val lang = binding.spinnerPersonALang.selectedItem.toString()
            val isHeadset = headsetAudioManager.isHeadsetConnected()
            val pan = if (isHeadset) -1.0f else 0.0f // Left Ear for Person A
            ttsSttManager.speak(text, lang, pan)
        }

        binding.btnInlineSpeakA.setOnClickListener { speakActionA() }

        // Person B speaks -> Translate to Person A's language
        binding.btnMicPersonB.setOnClickListener {
            if (binding.switchHandsFree.isChecked) {
                Toast.makeText(requireContext(), "Đang ở chế độ tự động nhận diện liên tục!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(requireActivity(), arrayOf(android.Manifest.permission.RECORD_AUDIO), 101)
                Toast.makeText(requireContext(), "Vui lòng cấp quyền Micro", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val srcLang = binding.spinnerPersonBLang.selectedItem.toString()
            val tgtLang = binding.spinnerPersonALang.selectedItem.toString()

            micIndicatorB.setListening(true)
            ttsSttManager.startListening(srcLang, { spoken ->
                if (_binding == null) return@startListening
                micIndicatorB.setListening(false)
                binding.tvPersonBText.text = spoken
                viewModel.translateConversation(spoken, srcLang, tgtLang, speaker = "B")
            }, { err ->
                if (_binding == null) return@startListening
                micIndicatorB.setListening(false)
                Log.e("STT_DEBUG", "Person B Mic Error Code: $err")
                if (err == 2 || err == 4 || err == 5 || err == 11 || err == 12 || err == 13) {
                    launchSystemSpeechDialog(srcLang, speaker = "B")
                } else if (err != SpeechRecognizer.ERROR_NO_MATCH && err != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    Toast.makeText(requireContext(), "Vui lòng bấm nói lại", Toast.LENGTH_SHORT).show()
                }
            })
        }

        val speakActionB = {
            val text = binding.tvPersonBText.text.toString()
            val lang = binding.spinnerPersonBLang.selectedItem.toString()
            val isHeadset = headsetAudioManager.isHeadsetConnected()
            val pan = if (isHeadset) 1.0f else 0.0f // Right Ear for Person B
            ttsSttManager.speak(text, lang, pan)
        }

        binding.btnInlineSpeakB.setOnClickListener { speakActionB() }
    }

    private fun observeViewModel() {
        viewModel.translationEvent.observe(viewLifecycleOwner) { event ->
            val isHeadset = headsetAudioManager.isHeadsetConnected()
            val shouldAutoSpeak = binding.switchAutoSpeak.isChecked

            if (event.speaker == "A") {
                binding.tvPersonBText.text = event.translated
                if (shouldAutoSpeak) {
                    val pan = if (isHeadset) 1.0f else 0.0f
                    ttsSttManager.speak(event.translated, event.targetLang, pan)
                }
            } else {
                binding.tvPersonAText.text = event.translated
                if (shouldAutoSpeak) {
                    val pan = if (isHeadset) -1.0f else 0.0f
                    ttsSttManager.speak(event.translated, event.targetLang, pan)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        mainHandler.removeCallbacksAndMessages(null)
        headsetAudioManager.unregister()
        ttsSttManager.shutdown()
        _binding = null
    }
}
