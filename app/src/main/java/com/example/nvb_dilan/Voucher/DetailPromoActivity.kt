package com.example.nvb_dilan.Voucher

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.SimpleAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.nvb_dilan.BaseActivity
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.databinding.ActivityDetailPromoBinding
import com.example.nvb_dilan.setupToolbar
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Date
import java.util.HashMap
import java.util.Locale

class DetailPromoActivity : AppCompatActivity() {
    private lateinit var binding: ActivityDetailPromoBinding

    private var notifMenunggu: Pair<String, String>? = null
    private val izinNotifikasi = registerForActivityResult(ActivityResultContracts.RequestPermission()) { diberi ->
        if (diberi) notifMenunggu?.let { (nama, kode) -> kirimNotifikasi(nama, kode) }
        notifMenunggu = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailPromoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar(binding.layoutToolbar.toolbar, "Detail Promo")

        val namaVoucher = intent.getStringExtra("EXTRA_NAMA") ?: "Voucher Kopi Kenangan"
        val hargaPoin = intent.getIntExtra("EXTRA_POIN", 500)
        val deskripsiVoucher = intent.getStringExtra("EXTRA_DESC") ?: intent.getStringExtra("EXTRA_BERLAKU") ?: "Berlaku untuk semua varian."
        val masaBerlaku = intent.getStringExtra("EXTRA_MASA") ?: "2026-12-12"

        val sessionManager = SessionManager(this)
        val userSession = sessionManager.getUser()

        val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
        val saldoSaatIni = userSession?.saldo_poin ?: sharedPref.getInt("saldo_poin", 0)

        val poinFormatted = String.format(Locale("id", "ID"), "%,d", hargaPoin).replace(',', '.')
        val saldoFormatted = String.format(Locale("id", "ID"), "%,d", saldoSaatIni).replace(',', '.')

        binding.tvBannerTitle.text = "Penawaran Spesial Member+"
        binding.tvBannerSub.text = "Tukarkan poinmu dengan diskon menarik"
        binding.tvNamaVoucher.text = namaVoucher
        binding.tvBadgePoin.text = "★ $poinFormatted Poin"
        binding.tvDeskripsiVoucher.text = deskripsiVoucher
        binding.tvSaldoKamu.text = "$saldoFormatted Poin"

        // Modul 10: ListView menggunakan SimpleAdapter untuk Syarat & Ketentuan / Cara Penggunaan
        val rulesList = ArrayList<HashMap<String, String>>()
        rulesList.add(hashMapOf("judul" to "Masa Berlaku", "keterangan" to "Voucher berlaku hingga $masaBerlaku."))
        rulesList.add(hashMapOf("judul" to "Lokasi Penukaran", "keterangan" to "Berlaku di seluruh outlet Kopi Kenangan."))
        rulesList.add(hashMapOf("judul" to "Ketentuan Promo", "keterangan" to deskripsiVoucher))
        rulesList.add(hashMapOf("judul" to "Batas Penggunaan", "keterangan" to "Maksimal penukaran 2 voucher per akun setiap minggunya."))
        rulesList.add(hashMapOf("judul" to "Cara Pakai di Kasir", "keterangan" to "Tunjukkan QR Code kupon pada kasir saat memesan untuk potongan otomatis."))

        val adapter = SimpleAdapter(
            this,
            rulesList,
            android.R.layout.simple_list_item_2,
            arrayOf("judul", "keterangan"),
            intArrayOf(android.R.id.text1, android.R.id.text2)
        )
        binding.lvSyaratKetentuan.adapter = adapter

        val isExpired = isVoucherExpired(masaBerlaku)
        if (isExpired) {
            binding.btnKonfirmasiTukar.isEnabled = false
            binding.btnKonfirmasiTukar.text = "Voucher Kadaluarsa"
            binding.btnKonfirmasiTukar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B0BEC5"))
        }

        binding.lvSyaratKetentuan.setOnItemClickListener { _, _, position, _ ->
            val item = rulesList[position]
            Toast.makeText(this, "${item["judul"]}: ${item["keterangan"]}", Toast.LENGTH_SHORT).show()
        }

        binding.btnKonfirmasiTukar.setOnClickListener {
            if (isExpired) {
                Toast.makeText(this, "Maaf, voucher ini sudah kadaluarsa!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val currentUser = sessionManager.getUser()
            val userId = currentUser?.id ?: 0L
            val latestSaldo = currentUser?.saldo_poin ?: sharedPref.getInt("saldo_poin", 0)
            val latestSaldoFormatted = String.format(Locale("id", "ID"), "%,d", latestSaldo).replace(',', '.')

            // Cek kecukupan saldo poin
            if (latestSaldo < hargaPoin) {
                MaterialAlertDialogBuilder(this)
                    .setTitle("Saldo Poin Tidak Cukup")
                    .setMessage("Saldo poin kamu saat ini ($latestSaldoFormatted Poin) tidak mencukupi untuk menukar voucher ini ($poinFormatted Poin). Yuk tingkatkan transaksi kamu!")
                    .setPositiveButton("OK", null)
                    .show()
                return@setOnClickListener
            }

            // Kurangi saldo poin & simpan ke SessionManager & SharedPreferences per akun
            val sisaPoin = latestSaldo - hargaPoin
            sessionManager.updateSaldoPoin(sisaPoin)

            val keyClaimedNames = "claimed_voucher_names_$userId"
            val keyClaimedList = "claimed_vouchers_list_$userId"

            val currentVoucherCount = sharedPref.getInt("stat_voucher_$userId", 0) + 1
            val currentTransaksiCount = sharedPref.getInt("stat_transaksi_$userId", 0) + 1
            val claimedSet = sharedPref.getStringSet(keyClaimedNames, emptySet()) ?: emptySet()
            val newSet = claimedSet.toMutableSet()
            newSet.add(namaVoucher.trim().lowercase())

            val kodeKupon = "KK-" + (100000..999999).random()

            // Simpan rincian kupon lokal per userId
            val voucherJson = "$namaVoucher|$kodeKupon|$hargaPoin|$masaBerlaku|AKTIF"
            val localList = sharedPref.getStringSet(keyClaimedList, emptySet()) ?: emptySet()
            val updatedList = localList.toMutableSet()
            updatedList.add(voucherJson)

            sharedPref.edit()
                .putInt("saldo_poin", sisaPoin)
                .putInt("stat_voucher_$userId", currentVoucherCount)
                .putInt("stat_transaksi_$userId", currentTransaksiCount)
                .putStringSet(keyClaimedNames, newSet)
                .putStringSet(keyClaimedList, updatedList)
                .apply()

            val sisaFormatted = String.format(Locale("id", "ID"), "%,d", sisaPoin).replace(',', '.')
            binding.tvSaldoKamu.text = "$sisaFormatted Poin"

            // Update Supabase API & catat transaksi penukaran voucher hanya jika userId valid
            if (userId > 0L) {
                lifecycleScope.launch {
                    try {
                        SupabaseClient.instance.updateSaldoPoin("eq.$userId", mapOf("saldo_poin" to sisaPoin))

                        val transaksiBody = mapOf<String, Any>(
                            "user_id" to userId,
                            "judul_transaksi" to "Penukaran $namaVoucher",
                            "tipe" to "TUKAR_VOUCHER",
                            "poin" to hargaPoin,
                            "catatan" to "Kode Kupon: $kodeKupon"
                        )
                        SupabaseClient.instance.createTransaksi(transaksiBody)

                        val cleanMasaBerlaku = if (masaBerlaku.contains("-") && masaBerlaku.trim().length >= 10) {
                            masaBerlaku.trim().take(10)
                        } else {
                            "2026-12-12"
                        }

                        val userVoucherBody = mapOf<String, Any>(
                            "user_id" to userId,
                            "nama_voucher" to namaVoucher,
                            "kode_kupon" to kodeKupon,
                            "poin_terpotong" to hargaPoin,
                            "masa_berlaku" to cleanMasaBerlaku,
                            "status" to "AKTIF"
                        )
                        val resUV = SupabaseClient.instance.createUserVoucher(userVoucherBody)
                        if (!resUV.isSuccessful) {
                            Log.e("DetailPromoActivity", "Gagal insert user_voucher (${resUV.code()}): ${resUV.errorBody()?.string()}")
                        } else {
                            Log.d("DetailPromoActivity", "Sukses insert user_voucher ke Supabase!")
                        }
                    } catch (e: Exception) {
                        // Fallback lokal sudah tersimpan
                    }
                }
            }

            // Cek pengaturan notifikasi
            val notifAktif = sharedPref.getBoolean("notif", true)
            if (notifAktif) {
                notifikasiTukar(namaVoucher, kodeKupon)
            }

            // Tampilkan Dialog Berhasil
            MaterialAlertDialogBuilder(this)
                .setTitle("🎉 Penukaran Poin Berhasil!")
                .setMessage(
                    "Selamat! Penukaran poin berhasil dilakukan.\n\n" +
                            "Voucher: $namaVoucher\n" +
                            "Kode Kupon: $kodeKupon\n" +
                            "Poin Terpotong: -$poinFormatted Poin\n" +
                            "Sisa Saldo Poin: $sisaFormatted Poin\n\n" +
                            "Tunjukkan QR Code di menu Member+ kepada kasir saat bertransaksi."
                )
                .setPositiveButton("Selesai") { dialog, _ ->
                    dialog.dismiss()
                    finish()
                }
                .show()
        }
    }

    private fun notifikasiTukar(nama: String, kodeKupon: String) {
        val perluIzin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (perluIzin) {
            notifMenunggu = nama to kodeKupon
            izinNotifikasi.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            kirimNotifikasi(nama, kodeKupon)
        }
    }

    private fun kirimNotifikasi(nama: String, kodeKupon: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        val channelId = "voucher_member"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Voucher Member+", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val intent = Intent(this, BaseActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val notifikasi = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notif_voucher)
            .setContentTitle("Voucher berhasil ditukar")
            .setContentText("$nama | Kode kupon: $kodeKupon")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$nama\nKode kupon: $kodeKupon\nTunjukkan QR Member ke kasir saat memesan."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notifikasi)
    }

    private fun isVoucherExpired(masaBerlaku: String?): Boolean {
        if (masaBerlaku.isNullOrEmpty()) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val expiryDate = sdf.parse(masaBerlaku) ?: return false
            val currentDate = Date()
            currentDate.after(expiryDate)
        } catch (e: Exception) {
            false
        }
    }
}