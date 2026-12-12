package com.example.nvb_dilan.Profil

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.databinding.ActivityChangePasswordBinding
import com.example.nvb_dilan.setupToolbar
import com.example.nvb_dilan.utils.SessionManager
import kotlinx.coroutines.launch

class ChangePasswordActivity : AppCompatActivity() {
    private lateinit var binding: ActivityChangePasswordBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChangePasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar(binding.layoutToolbar.toolbar, "Keamanan Kata Sandi")

        // Hapus error secara otomatis saat user mengetik perbaikan
        binding.etOldPassword.doOnTextChanged { _, _, _, _ ->
            binding.tilOldPassword.error = null
        }
        binding.etNewPassword.doOnTextChanged { _, _, _, _ ->
            binding.tilNewPassword.error = null
        }
        binding.etConfirmPassword.doOnTextChanged { _, _, _, _ ->
            binding.tilConfirmPassword.error = null
        }

        binding.btnSavePassword.setOnClickListener {
            val oldPassword = binding.etOldPassword.text.toString().trim()
            val newPassword = binding.etNewPassword.text.toString().trim()
            val confirmPassword = binding.etConfirmPassword.text.toString().trim()

            if (oldPassword.isEmpty()) {
                binding.tilOldPassword.error = "Masukkan kata sandi saat ini"
                return@setOnClickListener
            }

            if (newPassword.length < 6) {
                binding.tilNewPassword.error = "Kata sandi minimal 6 karakter"
                return@setOnClickListener
            }

            if (newPassword != confirmPassword) {
                binding.tilConfirmPassword.error = "Konfirmasi kata sandi tidak cocok"
                return@setOnClickListener
            }

            // Ambil kata sandi aktif dari SessionManager atau SharedPreferences
            val sessionManager = SessionManager(this)
            val user = sessionManager.getUser()
            val userId = user?.id ?: 1L

            val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
            val activePassword = user?.password?.ifEmpty { null }
                ?: sharedPref.getString("password", null)
                ?: sharedPref.getString("reg_password", null)

            // Validasi: Cek apakah kata sandi saat ini yang diketik cocok
            if (!activePassword.isNullOrEmpty() && oldPassword != activePassword) {
                binding.tilOldPassword.error = "Kata sandi saat ini salah / tidak cocok!"
                return@setOnClickListener
            }

            fun updateLocalAndFinish() {
                sessionManager.updatePassword(newPassword)
                sharedPref.edit()
                    .putString("password", newPassword)
                    .putString("reg_password", newPassword)
                    .apply()

                Toast.makeText(this@ChangePasswordActivity, "Kata sandi berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                finish()
            }

            lifecycleScope.launch {
                try {
                    val body = mapOf<String, Any>(
                        "password" to newPassword
                    )
                    SupabaseClient.instance.updateUser("eq.$userId", body)
                    updateLocalAndFinish()
                } catch (e: Exception) {
                    updateLocalAndFinish()
                }
            }
        }
    }
}
