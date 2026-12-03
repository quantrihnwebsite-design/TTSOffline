package com.vahuna.ttsoffline.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
import com.vahuna.ttsoffline.databinding.FragmentSettingsBinding
import com.vahuna.ttsoffline.settings.AppSettings

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: SettingsViewModel
    private lateinit var ttsSttManager: TtsSttManager

    private val filePickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
            val path = uri.path ?: uri.toString()
            binding.etLlmPath.setText(path)
            viewModel.updateLlmPath(path)
            Toast.makeText(requireContext(), "Đã chọn file model: ${uri.lastPathSegment}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        viewModel = ViewModelProvider(this)[SettingsViewModel::class.java]
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        ttsSttManager = TtsSttManager(requireContext()) {
            setupVoiceSpinner()
        }

        loadSettingsToUi()
        setupListeners()

        return binding.root
    }

    private fun setupVoiceSpinner() {
        if (_binding == null) return
        val availableVoices = ttsSttManager.getInstalledOfflineVoices()
        if (availableVoices.isEmpty()) return

        val voiceNames = mutableListOf("🤖 Tự động chọn giọng Offline tốt nhất")
        voiceNames.addAll(availableVoices.map { voice ->
            "🔊 ${voice.locale.displayLanguage} - ${voice.name.substringAfterLast("-").uppercase()} (Offline)"
        })

        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, voiceNames)
        binding.spinnerVoices.adapter = adapter

        val currentSavedVoice = viewModel.appSettings.ttsVoiceName
        val selectedIdx = availableVoices.indexOfFirst { it.name == currentSavedVoice }
        if (selectedIdx >= 0) {
            binding.spinnerVoices.setSelection(selectedIdx + 1)
        } else {
            binding.spinnerVoices.setSelection(0)
        }

        binding.spinnerVoices.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position == 0) {
                    viewModel.appSettings.ttsVoiceName = ""
                } else if (position - 1 < availableVoices.size) {
                    val chosenVoice = availableVoices[position - 1]
                    viewModel.appSettings.ttsVoiceName = chosenVoice.name
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun loadSettingsToUi() {
        val settings = viewModel.appSettings

        when (settings.activeModel) {
            AppSettings.MODEL_QWEN_2_5 -> binding.rbQwen.isChecked = true
            AppSettings.MODEL_LLAMA_3_2 -> binding.rbLlama.isChecked = true
            else -> binding.rbMlKit.isChecked = true
        }

        binding.etLlmPath.setText(settings.customLlmPath)

        when (settings.ttsPitch) {
            0.8f -> binding.rbPitchMale.isChecked = true
            1.2f -> binding.rbPitchFemale.isChecked = true
            else -> binding.rbPitchNormal.isChecked = true
        }

        when (settings.ttsRate) {
            0.8f -> binding.rbSpeedSlow.isChecked = true
            1.2f -> binding.rbSpeedFast.isChecked = true
            else -> binding.rbSpeedNormal.isChecked = true
        }
    }

    private fun showSystemDiagnosticDialog() {
        val viVoices = ttsSttManager.getOfflineVoicesForLanguage("vi").size
        val zhVoices = ttsSttManager.getOfflineVoicesForLanguage("zh").size
        val enVoices = ttsSttManager.getOfflineVoicesForLanguage("en").size
        val jaVoices = ttsSttManager.getOfflineVoicesForLanguage("ja").size

        val sttEngines = ttsSttManager.getAvailableSttEngines()

        val micPermission = if (androidx.core.content.ContextCompat.checkSelfPermission(
                requireContext(),
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) "✓ Đã cấp quyền Micro" else "❌ Chưa cấp quyền Micro"

        val report = StringBuilder().apply {
            append("🎙️ QUYỀN MICRO:\n  $micPermission\n\n")
            append("🔊 BỘ DỮ LIỆU GIỌNG ĐỌC OFFLINE (TTS):\n")
            append("  • Tiếng Việt (VI): $viVoices giọng offline\n")
            append("  • Tiếng Trung (ZH): $zhVoices giọng offline\n")
            append("  • Tiếng Anh (EN): $enVoices giọng offline\n")
            append("  • Tiếng Nhật (JA): $jaVoices giọng offline\n\n")
            append("🗣️ BỘ THU ÂM NHẬN DIỆN GIỌNG NÓI (STT):\n")
            if (sttEngines.isNotEmpty()) {
                sttEngines.forEachIndexed { idx, engine ->
                    append("  ${idx + 1}. $engine\n")
                }
            } else {
                append("  • Mặc định: Google STT Engine\n")
            }
            append("\n🤖 MÔ HÌNH DỊCH THUẬT AI:\n")
            append("  • Đang dùng: ${viewModel.appSettings.activeModel}\n")
        }.toString()

        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_diagnostic_title)
            .setMessage(report)
            .setPositiveButton("Đóng") { dialog, _ -> dialog.dismiss() }
            .setNegativeButton("Mở Cài Đặt STT") { dialog, _ ->
                dialog.dismiss()
                binding.btnOpenSttSettings.performClick()
            }
            .show()
    }

    private fun setupListeners() {
        // "Nâng cao" section (LLM file path) is collapsed by default
        binding.tvAdvancedToggle.setOnClickListener {
            val expand = binding.layoutAdvanced.visibility != View.VISIBLE
            binding.layoutAdvanced.visibility = if (expand) View.VISIBLE else View.GONE
            binding.tvAdvancedToggle.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, 0, if (expand) R.drawable.ic_expand_less else R.drawable.ic_expand_more, 0
            )
        }

        binding.btnRunDiagnostic.setOnClickListener {
            showSystemDiagnosticDialog()
        }

        binding.btnPickLlmFile.setOnClickListener {
            filePickerLauncher.launch(arrayOf("*/*"))
        }

        binding.rgAiModel.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.rbQwen -> viewModel.updateModel(AppSettings.MODEL_QWEN_2_5)
                R.id.rbLlama -> viewModel.updateModel(AppSettings.MODEL_LLAMA_3_2)
                else -> viewModel.updateModel(AppSettings.MODEL_ML_KIT)
            }
        }

        binding.etLlmPath.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                viewModel.updateLlmPath(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.rgPitch.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.rbPitchMale -> viewModel.updatePitch(0.8f)
                R.id.rbPitchFemale -> viewModel.updatePitch(1.2f)
                else -> viewModel.updatePitch(1.0f)
            }
        }

        binding.rgSpeed.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.rbSpeedSlow -> viewModel.updateRate(0.8f)
                R.id.rbSpeedFast -> viewModel.updateRate(1.2f)
                else -> viewModel.updateRate(1.0f)
            }
        }

        binding.btnOpenTtsSettings.setOnClickListener {
            try {
                val intent = Intent("com.android.settings.TTS_SETTINGS")
                startActivity(intent)
            } catch (e: Exception) {
                try {
                    val intent = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    startActivity(intent)
                } catch (ex: Exception) {
                    Toast.makeText(requireContext(), "Mở Cài đặt Android > Phát âm văn bản (TTS) trên điện thoại.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnOpenSttSettings.setOnClickListener {
            try {
                val intent = Intent("com.google.android.googlequicksearchbox.VOICE_SEARCH_SETTINGS").apply {
                    setPackage("com.google.android.googlequicksearchbox")
                }
                startActivity(intent)
            } catch (e: Exception) {
                try {
                    val intent = Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS)
                    startActivity(intent)
                } catch (ex: Exception) {
                    Toast.makeText(requireContext(), "Mở Cài đặt Google App > Tìm kiếm giọng nói (Voice Search) > Gói ngôn ngữ offline.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnTestVi.setOnClickListener {
            Toast.makeText(requireContext(), "Thử giọng đọc Tiếng Việt...", Toast.LENGTH_SHORT).show()
            ttsSttManager.speak("Xin chào, đây là giọng đọc thử nghiệm Tiếng Việt.", "vi")
        }

        binding.btnTestZh.setOnClickListener {
            Toast.makeText(requireContext(), "Thử giọng đọc Tiếng Trung...", Toast.LENGTH_SHORT).show()
            ttsSttManager.speak("你好，这是中文测试语音。", "zh")
        }

        binding.btnTestEn.setOnClickListener {
            Toast.makeText(requireContext(), "Thử giọng đọc Tiếng Anh...", Toast.LENGTH_SHORT).show()
            ttsSttManager.speak("Hello, this is English voice test sample.", "en")
        }

        binding.btnTestJa.setOnClickListener {
            Toast.makeText(requireContext(), "Thử giọng đọc Tiếng Nhật...", Toast.LENGTH_SHORT).show()
            ttsSttManager.speak("こんにちは、これは日本語のテスト音声です。", "ja")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ttsSttManager.shutdown()
        _binding = null
    }
}
