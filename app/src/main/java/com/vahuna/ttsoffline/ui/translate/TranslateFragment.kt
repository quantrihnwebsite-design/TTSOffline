package com.vahuna.ttsoffline.ui.translate

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.Voice
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.vahuna.ttsoffline.R
import com.vahuna.ttsoffline.audio.TtsSttManager
import com.vahuna.ttsoffline.databinding.FragmentTranslateBinding
import com.vahuna.ttsoffline.settings.AppSettings
import com.vahuna.ttsoffline.ui.common.LanguageAdapter
import com.vahuna.ttsoffline.ui.common.MicIndicator

class TranslateFragment : Fragment() {

    private var _binding: FragmentTranslateBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: TranslateViewModel
    private lateinit var ttsSttManager: TtsSttManager
    private lateinit var appSettings: AppSettings

    private val languages = arrayOf("Tiếng Việt (VI)", "Tiếng Trung (ZH)", "Tiếng Anh (EN)", "Tiếng Nhật (JA)")
    private var availableVoicesForTarget = listOf<Voice>()
    private lateinit var micIndicator: MicIndicator

    private val speechIntentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty() && _binding != null) {
                binding.etSourceText.setText(matches[0])
                performTranslation()
            }
        }
    }

    private fun launchSystemSpeechDialog(langCode: String) {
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
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Đang nghe ($langCode)...")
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
        viewModel = ViewModelProvider(this)[TranslateViewModel::class.java]
        _binding = FragmentTranslateBinding.inflate(inflater, container, false)
        ttsSttManager = TtsSttManager(requireContext()) {
            updateVoiceSpinnerForTarget()
        }
        appSettings = AppSettings(requireContext())

        setupViews()
        observeViewModel()

        return binding.root
    }

    private fun updateVoiceSpinnerForTarget() {
        if (_binding == null) return
        val targetLang = binding.spinnerTargetLang.selectedItem?.toString() ?: "Chinese"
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

    private fun setupViews() {
        micIndicator = MicIndicator(binding.btnMicSource)
        binding.spinnerSourceLang.adapter = LanguageAdapter(requireContext(), languages)
        binding.spinnerTargetLang.adapter = LanguageAdapter(requireContext(), languages)

        binding.spinnerSourceLang.setSelection(0) // Default source Vietnamese
        binding.spinnerTargetLang.setSelection(1) // Default target Chinese

        binding.spinnerTargetLang.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateVoiceSpinnerForTarget()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        binding.btnTranslate.setOnClickListener {
            performTranslation()
        }

        binding.etSourceText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.btnClear.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnClear.setOnClickListener {
            binding.etSourceText.text?.clear()
            binding.tvTargetText.text = ""
        }

        binding.btnCopy.setOnClickListener {
            val result = binding.tvTargetText.text?.toString().orEmpty()
            if (result.isNotBlank()) {
                val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("translation", result))
                Toast.makeText(requireContext(), R.string.copied, Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnSwap.setOnClickListener {
            val srcIdx = binding.spinnerSourceLang.selectedItemPosition
            val tgtIdx = binding.spinnerTargetLang.selectedItemPosition
            binding.spinnerSourceLang.setSelection(tgtIdx)
            binding.spinnerTargetLang.setSelection(srcIdx)
            updateVoiceSpinnerForTarget()
        }

        binding.btnSpeakSource.setOnClickListener {
            val text = binding.etSourceText.text.toString()
            val lang = binding.spinnerSourceLang.selectedItem.toString()
            ttsSttManager.speak(text, lang)
        }

        binding.btnSpeakTarget.setOnClickListener {
            val text = binding.tvTargetText.text.toString()
            val lang = binding.spinnerTargetLang.selectedItem.toString()
            ttsSttManager.speak(text, lang)
        }

        binding.btnMicSource.setOnClickListener {
            if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(requireActivity(), arrayOf(android.Manifest.permission.RECORD_AUDIO), 101)
                Toast.makeText(requireContext(), "Vui lòng cấp quyền Micro", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val lang = binding.spinnerSourceLang.selectedItem.toString()
            micIndicator.setListening(true)
            ttsSttManager.startListening(lang, { spokenText ->
                if (_binding == null) return@startListening
                micIndicator.setListening(false)
                binding.etSourceText.setText(spokenText)
                performTranslation()
            }, { err ->
                if (_binding == null) return@startListening
                micIndicator.setListening(false)
                if (err == 2 || err == 4 || err == 5 || err == 11 || err == 12 || err == 13) {
                    launchSystemSpeechDialog(lang)
                } else if (err != SpeechRecognizer.ERROR_NO_MATCH && err != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    Toast.makeText(requireContext(), "Vui lòng bấm nói lại", Toast.LENGTH_SHORT).show()
                }
            })
        }
    }

    private fun performTranslation() {
        val text = binding.etSourceText.text.toString()
        val srcLang = binding.spinnerSourceLang.selectedItem.toString()
        val tgtLang = binding.spinnerTargetLang.selectedItem.toString()
        viewModel.translate(text, srcLang, tgtLang)
    }

    private fun observeViewModel() {
        viewModel.translatedText.observe(viewLifecycleOwner) { translated ->
            binding.tvTargetText.text = translated
            if (translated.isNotBlank() && !translated.startsWith("Translation error") && !translated.startsWith("Error")) {
                val tgtLang = binding.spinnerTargetLang.selectedItem.toString()
                ttsSttManager.speak(translated, tgtLang)
            }
        }
        viewModel.isLoading.observe(viewLifecycleOwner) { loading ->
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }
        viewModel.statusMessage.observe(viewLifecycleOwner) { status ->
            // Optionally update a status view if present
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ttsSttManager.shutdown()
        _binding = null
    }
}
