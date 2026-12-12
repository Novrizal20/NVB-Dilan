package com.example.nvb_dilan.Profil

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nvb_dilan.databinding.ActivityNotificationSettingsBinding
import com.example.nvb_dilan.setupToolbar

class NotificationSettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNotificationSettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar(binding.layoutToolbar.toolbar, "Manajemen Notifikasi")

        val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
        binding.switchPoin.isChecked = sharedPref.getBoolean("notif_poin", true)
        binding.switchVoucher.isChecked = sharedPref.getBoolean("notif_voucher", true)
        binding.switchTransaksi.isChecked = sharedPref.getBoolean("notif_transaksi", true)

        binding.btnSaveNotif.setOnClickListener {
            val poin = binding.switchPoin.isChecked
            val voucher = binding.switchVoucher.isChecked
            val transaksi = binding.switchTransaksi.isChecked

            sharedPref.edit()
                .putBoolean("notif", poin || voucher || transaksi)
                .putBoolean("notif_poin", poin)
                .putBoolean("notif_voucher", voucher)
                .putBoolean("notif_transaksi", transaksi)
                .apply()

            Toast.makeText(this, "Pengaturan notifikasi disimpan!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
