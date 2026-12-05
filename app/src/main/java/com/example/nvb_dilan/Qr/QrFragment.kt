package com.example.nvb_dilan.Qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import com.example.nvb_dilan.R
import com.example.nvb_dilan.databinding.FragmentQrBinding
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.util.Locale

class QrFragment : Fragment() {
    private var _binding: FragmentQrBinding? = null
    private val binding get() = _binding!!

    private var countDownTimer: CountDownTimer? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentQrBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.layoutToolbar.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_qr)
        }
    }

    override fun onResume() {
        super.onResume()
        updateDataQr()
        startQrTimer()
    }

    override fun onPause() {
        super.onPause()
        countDownTimer?.cancel()
    }

    private fun updateDataQr() {
        val sessionManager = SessionManager(requireContext())
        val user = sessionManager.getUser()

        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val name = user?.nama_lengkap?.ifEmpty { null }
            ?: sharedPref.getString("reg_name", null)
            ?: sharedPref.getString("username", null)
            ?: "Novrizal"

        val userId = user?.id ?: 1L

        binding.tvQrNama.text = name

        // Generate QR Code menggunakan ZXing berdasarkan ID & username user aktif
        val kodeMember = "MEMBER-$userId-${user?.username ?: "user"}"
        val qrBitmap = generateQrCode(kodeMember)
        if (qrBitmap != null) {
            binding.imgQr.setImageBitmap(qrBitmap)
        }
    }

    private fun startQrTimer() {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(30000, 1000) { // 30 detik
            override fun onTick(millisUntilFinished: Long) {
                val minutes = (millisUntilFinished / 1000) / 60
                val seconds = (millisUntilFinished / 1000) % 60
                if (_binding != null) {
                    binding.tvQrTimer.text = String.format(Locale.US, "QR diperbarui otomatis dalam: %02d:%02d", minutes, seconds)
                }
            }

            override fun onFinish() {
                // Ketika waktu habis, tampilkan pop-up dialog konfirmasi untuk refresh
                if (_binding != null && isAdded) {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("QR Code Kedaluwarsa")
                        .setMessage("Waktu habis! Silakan refresh kembali untuk memperbarui kode QR Anda.")
                        .setPositiveButton("Refresh Sekarang") { dialog, _ ->
                            updateDataQr()
                            startQrTimer()
                            dialog.dismiss()
                        }
                        .setCancelable(false)
                        .show()
                }
            }
        }.start()
    }

    private fun generateQrCode(content: String): Bitmap? {
        return try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, 512, 512)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countDownTimer?.cancel()
        _binding = null
    }
}
