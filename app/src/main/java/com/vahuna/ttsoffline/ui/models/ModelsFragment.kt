package com.vahuna.ttsoffline.ui.models

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.vahuna.ttsoffline.R
import com.vahuna.ttsoffline.databinding.FragmentModelsBinding

class ModelsFragment : Fragment() {

    private var _binding: FragmentModelsBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: ModelsViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        viewModel = ViewModelProvider(this)[ModelsViewModel::class.java]
        _binding = FragmentModelsBinding.inflate(inflater, container, false)

        setupListeners()
        observeViewModel()
        viewModel.checkDownloadedStates()

        return binding.root
    }

    private fun setupListeners() {
        binding.btnDownloadEn.setOnClickListener {
            viewModel.checkAndDownloadModel("en")
        }
        binding.btnDownloadZh.setOnClickListener {
            viewModel.checkAndDownloadModel("zh")
        }
        binding.btnDownloadVi.setOnClickListener {
            viewModel.checkAndDownloadModel("vi")
        }
        binding.btnDownloadJa.setOnClickListener {
            viewModel.checkAndDownloadModel("ja")
        }

        binding.btnDownloadQwen.setOnClickListener {
            viewModel.downloadLlmModel("qwen")
        }
        binding.btnDownloadLlama.setOnClickListener {
            viewModel.downloadLlmModel("llama")
        }
    }

    private fun observeViewModel() {
        viewModel.modelStatus.observe(viewLifecycleOwner) { status ->
            binding.tvModelStatus.text = status
        }
        viewModel.downloadedMap.observe(viewLifecycleOwner) { map ->
            if (map["en"] == true) {
                binding.btnDownloadEn.text = getString(R.string.model_downloaded)
                binding.btnDownloadEn.isEnabled = false
            } else {
                binding.btnDownloadEn.text = getString(R.string.model_download)
                binding.btnDownloadEn.isEnabled = true
            }

            if (map["zh"] == true) {
                binding.btnDownloadZh.text = getString(R.string.model_downloaded)
                binding.btnDownloadZh.isEnabled = false
            } else {
                binding.btnDownloadZh.text = getString(R.string.model_download)
                binding.btnDownloadZh.isEnabled = true
            }

            if (map["vi"] == true) {
                binding.btnDownloadVi.text = getString(R.string.model_downloaded)
                binding.btnDownloadVi.isEnabled = false
            } else {
                binding.btnDownloadVi.text = getString(R.string.model_download)
                binding.btnDownloadVi.isEnabled = true
            }

            if (map["ja"] == true) {
                binding.btnDownloadJa.text = getString(R.string.model_downloaded)
                binding.btnDownloadJa.isEnabled = false
            } else {
                binding.btnDownloadJa.text = getString(R.string.model_download)
                binding.btnDownloadJa.isEnabled = true
            }

            if (map["qwen"] == true) {
                binding.btnDownloadQwen.text = getString(R.string.model_downloaded)
                binding.btnDownloadQwen.isEnabled = false
            } else {
                binding.btnDownloadQwen.text = getString(R.string.model_download)
                binding.btnDownloadQwen.isEnabled = true
            }

            if (map["llama"] == true) {
                binding.btnDownloadLlama.text = getString(R.string.model_downloaded)
                binding.btnDownloadLlama.isEnabled = false
            } else {
                binding.btnDownloadLlama.text = getString(R.string.model_download)
                binding.btnDownloadLlama.isEnabled = true
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
