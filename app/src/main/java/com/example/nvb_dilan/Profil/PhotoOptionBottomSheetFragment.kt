package com.example.nvb_dilan.Profil

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.nvb_dilan.databinding.LayoutBottomSheetPhotoBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class PhotoOptionBottomSheetFragment(
    private val onCameraClick: () -> Unit,
    private val onGalleryClick: () -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: LayoutBottomSheetPhotoBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutBottomSheetPhotoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnOptionCamera.setOnClickListener {
            dismiss()
            onCameraClick()
        }

        binding.btnOptionGallery.setOnClickListener {
            dismiss()
            onGalleryClick()
        }

        binding.btnOptionCancel.setOnClickListener {
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "PhotoOptionBottomSheet"
    }
}
