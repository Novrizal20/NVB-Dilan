package com.example.nvb_dilan.Home.myProjek

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.nvb_dilan.BaseActivity
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.data.model.UserModel
import com.example.nvb_dilan.databinding.ActivityLoginBinding
import com.example.nvb_dilan.setupToolbar
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class login : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sessionManager = SessionManager(this)

        // Pengaman: kalau sudah login sebagai pelanggan, langsung ke area Member+ Hub
        if (sessionManager.isLoggedIn()) {
            startActivity(Intent(this, BaseActivity::class.java))
            finish()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupToolbar(binding.layoutToolbar.toolbar, getString(R.string.title_login))

        binding.btnSubmit.setOnClickListener {
            val username = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Username dan password harus diisi!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Pengalihan otomatis untuk akun Admin ke Dashboard Web
            if (username.equals("admin", ignoreCase = true)) {
                Toast.makeText(this, "Akun Admin hanya dapat diakses melalui Dashboard Web Kopi Kenangan!", Toast.LENGTH_LONG).show()
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://project-kel9.vercel.app/"))
                startActivity(webIntent)
                return@setOnClickListener
            }

            val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
            val savedUser = sharedPref.getString("reg_username", null)
            val savedPass = sharedPref.getString("reg_password", null)
            val savedName = sharedPref.getString("reg_name", null)
            val savedEmail = sharedPref.getString("reg_email", null)
            val savedPhone = sharedPref.getString("reg_phone", null)

            // Validasi ketat: Wajib sesuai dengan data registrasi lokal (Register & OTP) atau Supabase
            val isLocalValid = !savedUser.isNullOrEmpty() && !savedPass.isNullOrEmpty() &&
                    username.equals(savedUser, ignoreCase = true) && password == savedPass

            lifecycleScope.launch {
                var isSupabaseValid = false
                var supabaseUser: UserModel? = null

                try {
                    val response = SupabaseClient.instance.loginUser("eq.$username", "eq.$password")
                    if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                        val user = response.body()!![0]
                        if (!user.role.equals("admin", ignoreCase = true)) {
                            supabaseUser = user
                            isSupabaseValid = true
                        }
                    }
                } catch (e: Exception) {
                    // Abaikan jika offline
                }

                if (isLocalValid || isSupabaseValid) {
                    // Gunakan id = null jika offline/lokal agar tidak menarik data milik user ID 2 di Supabase
                    val baseUser = supabaseUser ?: UserModel(
                        id = null,
                        nama_lengkap = savedName ?: username,
                        username = savedUser ?: username,
                        email = savedEmail ?: "$username@gmail.com",
                        password = password,
                        no_hp = savedPhone ?: "+62 821-4412-998",
                        saldo_poin = sharedPref.getInt("saldo_poin", 500),
                        level_member = "Bronze Member",
                        role = "user"
                    )

                    val activeUser = baseUser.copy(password = password)

                    // Jika berganti akun berbeda dari sesi sebelumnya, bersihkan sisa cache & foto profil lama
                    val prevUsername = sessionManager.getUser()?.username ?: sharedPref.getString("username", null)
                    val isDifferentUser = !prevUsername.isNullOrEmpty() &&
                            !prevUsername.equals(activeUser.username, ignoreCase = true)

                    if (isDifferentUser) {
                        sharedPref.edit().clear().apply()
                        sessionManager.saveProfilePhotoUri("")
                    }

                    sessionManager.saveUser(activeUser)

                    sharedPref.edit()
                        // Hapus key global lama agar tidak tercampur antar-akun
                        .remove("claimed_voucher_names")
                        .remove("claimed_vouchers_list")
                        .remove("stat_voucher")
                        .remove("stat_transaksi")
                        .putBoolean("isLogin", true)
                        .putString("username", activeUser.username)
                        .putString("password", password)
                        .putString("reg_username", activeUser.username)
                        .putString("reg_password", password)
                        .putString("reg_name", activeUser.nama_lengkap)
                        .putString("reg_email", activeUser.email)
                        .putString("reg_phone", activeUser.no_hp)
                        .putInt("saldo_poin", activeUser.saldo_poin)
                        .apply()

                    Toast.makeText(this@login, "Selamat datang, ${activeUser.nama_lengkap}!", Toast.LENGTH_SHORT).show()

                    val intent = Intent(this@login, BaseActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                } else {
                    MaterialAlertDialogBuilder(this@login)
                        .setTitle("Login Gagal")
                        .setMessage("Username atau Password tidak terdaftar! Silakan lakukan pendaftaran terlebih dahulu melalui halaman Register & OTP.")
                        .setPositiveButton("OK", null)
                        .show()
                }
            }
        }

        // Ke halaman pendaftaran (register)
        binding.btnRegister.setOnClickListener {
            startActivity(Intent(this, register::class.java))
        }
    }
}