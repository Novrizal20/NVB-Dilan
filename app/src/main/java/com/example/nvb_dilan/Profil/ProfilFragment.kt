package com.example.nvb_dilan.Profil

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.nvb_dilan.Home.HomeActivity
import com.example.nvb_dilan.R
import com.example.nvb_dilan.databinding.FragmentProfilBinding
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.util.Locale

class ProfilFragment : Fragment() {
    private var _binding: FragmentProfilBinding? = null
    private val binding get() = _binding!!

    private var currentPhotoUri: Uri? = null

    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openCamera()
        } else {
            Toast.makeText(requireContext(), "Izin kamera diperlukan untuk mengambil foto profil.", Toast.LENGTH_SHORT).show()
        }
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && currentPhotoUri != null) {
            try {
                val photoUriStr = currentPhotoUri.toString()
                binding.imgProfile.setImageURI(currentPhotoUri)

                val sessionManager = SessionManager(requireContext())
                sessionManager.saveProfilePhotoUri(photoUriStr)

                Toast.makeText(requireContext(), "Foto profil berhasil diperbarui!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Gagal menampilkan foto profil: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val pickGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val photoUriStr = uri.toString()
                binding.imgProfile.setImageURI(uri)

                val sessionManager = SessionManager(requireContext())
                sessionManager.saveProfilePhotoUri(photoUriStr)

                Toast.makeText(requireContext(), "Foto profil berhasil diperbarui!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Gagal menampilkan foto profil: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentProfilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.layoutToolbar.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_profil_saya)
        }

        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)

        // Klik foto profil atau tombol kamera -> Ganti Foto Profil via Bottom Sheet
        val changePhotoAction = {
            val bottomSheet = PhotoOptionBottomSheetFragment(
                onCameraClick = {
                    if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        openCamera()
                    } else {
                        requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onGalleryClick = {
                    pickGalleryLauncher.launch("image/*")
                }
            )
            bottomSheet.show(childFragmentManager, PhotoOptionBottomSheetFragment.TAG)
        }

        binding.btnChangePhoto.setOnClickListener { changePhotoAction() }
        binding.imgProfile.setOnClickListener { changePhotoAction() }

        // Klik Data Akun Diri -> Buka EditProfilActivity
        binding.rowDataAkun.setOnClickListener {
            startActivity(Intent(requireContext(), EditProfilActivity::class.java))
        }

        binding.rowNotifikasi.setOnClickListener {
            val aktif = sharedPref.getBoolean("notif", true)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Manajemen Notifikasi")
                .setMessage("Notifikasi poin dan voucher saat ini: " + if (aktif) "Aktif" else "Nonaktif")
                .setPositiveButton("Aktifkan") { dialog, _ ->
                    sharedPref.edit().putBoolean("notif", true).apply()
                    dialog.dismiss()
                    Snackbar.make(binding.root, "Notifikasi diaktifkan", Snackbar.LENGTH_SHORT).setAction("Tutup") { }.show()
                }
                .setNegativeButton("Matikan") { dialog, _ ->
                    sharedPref.edit().putBoolean("notif", false).apply()
                    dialog.dismiss()
                    Snackbar.make(binding.root, "Notifikasi dimatikan", Snackbar.LENGTH_SHORT).setAction("Tutup") { }.show()
                }
                .show()
        }

        binding.rowBahasa.setOnClickListener {
            val bahasa = sharedPref.getString("bahasa", "Indonesia")
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Pilihan Bahasa")
                .setMessage("Bahasa saat ini: $bahasa")
                .setPositiveButton("Indonesia") { dialog, _ ->
                    sharedPref.edit().putString("bahasa", "Indonesia").apply()
                    dialog.dismiss()
                    Snackbar.make(binding.root, "Bahasa diubah ke Indonesia", Snackbar.LENGTH_SHORT).setAction("Tutup") { }.show()
                }
                .setNegativeButton("English") { dialog, _ ->
                    sharedPref.edit().putString("bahasa", "English").apply()
                    dialog.dismiss()
                    Snackbar.make(binding.root, "Bahasa diubah ke English", Snackbar.LENGTH_SHORT).setAction("Tutup") { }.show()
                }
                .show()
        }

        binding.rowSandi.setOnClickListener {
            showInfo("Keamanan Kata Sandi", "Kata sandi akun diatur saat login. Fitur ubah kata sandi masuk roadmap Fase 2.")
        }
        binding.rowBantuan.setOnClickListener {
            showInfo("Pusat Bantuan Pelanggan", "Butuh bantuan penukaran poin atau transaksi? Hubungi kasir di outlet terdekat atau baca Syarat & Ketentuan Penggunaan.")
        }
        binding.rowSyarat.setOnClickListener {
            showInfo(
                "Syarat & Ketentuan Penggunaan",
                "1. Poin diperoleh dari setiap transaksi di merchant partner.\n" +
                "2. Poin dapat ditukar dengan voucher di Katalog Promo.\n" +
                "3. Voucher tidak dapat diuangkan atau digabungkan dengan promo cash back lain.\n" +
                "4. Maksimal penukaran 2 voucher per akun setiap minggunya."
            )
        }
        binding.rowPrivasi.setOnClickListener {
            showInfo("Kebijakan Privasi Data", "Data akun dan riwayat transaksi hanya dipakai untuk program Member+ dan tidak dibagikan tanpa persetujuanmu. (Teks contoh)")
        }

        // Tombol keluar: hapus sesi di SessionManager dan user_pref
        binding.btnKeluar.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar akun?")
                .setMessage("Kamu akan keluar dari Member+ Hub dan harus login lagi.")
                .setPositiveButton("Keluar") { _, _ ->
                    SessionManager(requireContext()).logout()
                    sharedPref.edit().remove("isLogin").remove("username").apply()

                    val intent = Intent(requireContext(), HomeActivity::class.java)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    startActivity(intent)
                    requireActivity().finish()
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        updateDataProfil()
    }

    private fun createImageUri(): Uri? {
        val context = requireContext()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "PROFILE_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MembershipApp")
            }
        }
        return context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
    }

    private fun openCamera() {
        val uri = createImageUri()
        if (uri != null) {
            currentPhotoUri = uri
            takePictureLauncher.launch(uri)
        } else {
            Toast.makeText(requireContext(), "Gagal membuat file foto di MediaStore", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateDataProfil() {
        val sessionManager = SessionManager(requireContext())
        val userSession = sessionManager.getUser()

        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)

        val name = userSession?.nama_lengkap?.ifEmpty { null }
            ?: sharedPref.getString("reg_name", null)
            ?: sharedPref.getString("username", null)
            ?: "Novrizal"

        val email = userSession?.email?.ifEmpty { null }
            ?: sharedPref.getString("reg_email", null)
            ?: "Novrizal@gmail.com"

        val phone = userSession?.no_hp?.ifEmpty { null }
            ?: sharedPref.getString("reg_phone", null)
            ?: "+62 821-4412-998"

        binding.tvNamaProfil.text = name
        binding.tvKontak.text = "$email • $phone"

        // Muat foto profil dari SessionManager secara lokal
        val savedPhotoUriStr = sessionManager.getProfilePhotoUri()
        if (!savedPhotoUriStr.isNullOrEmpty()) {
            try {
                binding.imgProfile.setImageURI(Uri.parse(savedPhotoUriStr))
            } catch (e: Exception) {
                binding.imgProfile.setImageResource(R.drawable.foto_gue)
            }
        } else {
            binding.imgProfile.setImageResource(R.drawable.foto_gue)
        }

        val saldo = userSession?.saldo_poin ?: sharedPref.getInt("saldo_poin", 7450)
        val saldoFormatted = String.format(Locale("id", "ID"), "%,d", saldo).replace(',', '.')

        binding.tvStatPoin.text = saldoFormatted
        binding.tvKemajuanNilai.text = "$saldoFormatted / 10.000 Poin"

        binding.progressKemajuan.max = 10000
        binding.progressKemajuan.progress = saldo.coerceAtMost(10000)

        val sisa = (10000 - saldo).coerceAtLeast(0)
        val sisaFormatted = String.format(Locale("id", "ID"), "%,d", sisa).replace(',', '.')
        binding.tvKemajuanLabel.text = "Menuju Platinum ($sisaFormatted Poin lagi)"
    }

    private fun showInfo(judul: String, pesan: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(judul)
            .setMessage(pesan)
            .setPositiveButton("Tutup") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
