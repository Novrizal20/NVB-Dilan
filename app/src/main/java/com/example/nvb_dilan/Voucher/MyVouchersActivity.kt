package com.example.nvb_dilan.Voucher

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.data.model.UserVoucherModel
import com.example.nvb_dilan.databinding.ActivityMyVouchersBinding
import com.example.nvb_dilan.setupToolbar
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MyVouchersActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMyVouchersBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyVouchersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar(binding.layoutToolbar.toolbar, "Voucher Anda")

        binding.rvMyVouchers.layoutManager = LinearLayoutManager(this)

        muatVoucherAktif()
    }

    override fun onResume() {
        super.onResume()
        muatVoucherAktif()
    }

    private fun showVoucherList(list: List<UserVoucherModel>) {
        if (list.isEmpty()) {
            showEmptyState()
            return
        }
        binding.rvMyVouchers.visibility = View.VISIBLE
        binding.tvEmptyVouchers.visibility = View.GONE
        binding.rvMyVouchers.adapter = MyVoucherAdapter(list) { voucher ->
            showQrDialog(voucher)
        }
    }

    private fun showEmptyState() {
        binding.rvMyVouchers.visibility = View.GONE
        binding.tvEmptyVouchers.visibility = View.VISIBLE
    }

    private fun muatVoucherAktif() {
        val sessionManager = SessionManager(this)
        val user = sessionManager.getUser()
        val rawUserId = user?.id
        val validUserId = if (rawUserId != null && rawUserId > 0L) rawUserId else null
        val localUserIdKey = validUserId ?: 0L

        val localVouchers = ambilVoucherLokal(localUserIdKey)

        // Jika akun lokal tanpa ID Supabase, tampilkan hanya voucher lokal milik akun tersebut (kosong jika belum menukar)
        if (validUserId == null) {
            showVoucherList(urutkanVoucher(localVouchers))
            return
        }

        lifecycleScope.launch {
            try {
                val response = SupabaseClient.instance.getUserVouchers("eq.$validUserId")
                val combinedList = mutableListOf<UserVoucherModel>()

                if (response.isSuccessful && response.body() != null) {
                    combinedList.addAll(response.body()!!)
                }

                // Gabungkan voucher lokal yang belum tersinkron ke server (berdasarkan kode_kupon)
                for (localV in localVouchers) {
                    val sudahAda = combinedList.any {
                        it.kode_kupon.equals(localV.kode_kupon, ignoreCase = true)
                    }
                    if (!sudahAda) {
                        combinedList.add(localV)
                    }
                }

                showVoucherList(urutkanVoucher(combinedList))
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                // Jika offline, tampilkan data lokal akun aktif (atau empty state jika kosong)
                showVoucherList(urutkanVoucher(localVouchers))
            }
        }
    }

    private fun urutkanVoucher(list: List<UserVoucherModel>): List<UserVoucherModel> {
        // 1. Tunjukkan QR (Aktif & Belum Terpakai), 2. Sudah Diklaim (Terpakai), 3. Kadaluarsa
        return list.sortedBy { v ->
            val isUsed = (v.status ?: "").equals("TERPAKAI", ignoreCase = true)
            val isExpired = isVoucherExpired(v.masa_berlaku)
            when {
                !isUsed && !isExpired -> 0
                isUsed -> 1
                else -> 2
            }
        }
    }

    private fun ambilVoucherLokal(userIdKey: Long): List<UserVoucherModel> {
        val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
        val localSet = sharedPref.getStringSet("claimed_vouchers_list_$userIdKey", emptySet()) ?: emptySet()
        val result = mutableListOf<UserVoucherModel>()
        var index = 1L

        for (entry in localSet) {
            val parts = entry.split("|")
            if (parts.size >= 4) {
                val nama = parts[0]
                val kode = parts[1]
                val poin = parts[2].toIntOrNull() ?: 0
                val masa = parts[3]
                val status = if (parts.size >= 5) parts[4] else "AKTIF"
                result.add(
                    UserVoucherModel(
                        id = index++,
                        user_id = userIdKey,
                        nama_voucher = nama,
                        kode_kupon = kode,
                        poin_terpotong = poin,
                        masa_berlaku = masa,
                        status = status
                    )
                )
            }
        }
        return result
    }

    private fun isVoucherExpired(masaBerlaku: String?): Boolean {
        if (masaBerlaku.isNullOrEmpty()) return false
        val formats = listOf("yyyy-MM-dd", "d MMMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd'T'HH:mm:ss")
        val currentDate = Date()
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.getDefault())
                val expiryDate = sdf.parse(masaBerlaku)
                if (expiryDate != null) {
                    return currentDate.after(expiryDate)
                }
            } catch (e: Exception) {
                // Lanjut format berikutnya
            }
        }
        return false
    }

    private fun showQrDialog(voucher: UserVoucherModel) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_qr_voucher, null)
        val imgQr: ImageView = dialogView.findViewById(R.id.imgVoucherQr)
        val tvCode: TextView = dialogView.findViewById(R.id.tvVoucherCode)
        val tvDetails: TextView = dialogView.findViewById(R.id.tvVoucherDetails)
        val tvTitle: TextView = dialogView.findViewById(R.id.tvVoucherTitle)

        tvTitle.text = voucher.nama_voucher
        tvDetails.text = "Kode Kupon: ${voucher.kode_kupon}\nBerlaku s.d. ${voucher.masa_berlaku}"
        tvCode.text = voucher.kode_kupon

        // URL Netlify Kasir Otomatis:
        val netlifyUrl = "https://scanbarcode-kasir.netlify.app//?kode=${voucher.kode_kupon}"

        val qrBitmap = generateQrCode(netlifyUrl)
        if (qrBitmap != null) {
            imgQr.setImageBitmap(qrBitmap)
        }

        MaterialAlertDialogBuilder(this)
            .setView(dialogView)
            .setPositiveButton("Tutup") { _, _ ->
                muatVoucherAktif()
            }
            .show()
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
            null
        }
    }
}