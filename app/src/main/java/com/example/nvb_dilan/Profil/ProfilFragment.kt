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
import androidx.lifecycle.lifecycleScope
import com.example.nvb_dilan.Home.HomeActivity
import com.example.nvb_dilan.R
import com.example.nvb_dilan.Voucher.MyVouchersActivity
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.databinding.FragmentProfilBinding
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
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
            startActivity(Intent(requireContext(), NotificationSettingsActivity::class.java))
        }

        binding.cardStatVoucher.setOnClickListener {
            startActivity(Intent(requireContext(), MyVouchersActivity::class.java))
        }



        binding.rowSandi.setOnClickListener {
            startActivity(Intent(requireContext(), ChangePasswordActivity::class.java))
        }
        binding.rowBantuan.setOnClickListener {
            startActivity(Intent(requireContext(), HelpCenterActivity::class.java))
        }
        binding.rowSyarat.setOnClickListener {
            startActivity(Intent(requireContext(), SyaratKetentuanActivity::class.java))
        }
        binding.rowPrivasi.setOnClickListener {
            startActivity(Intent(requireContext(), PrivacyPolicyActivity::class.java))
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

        val name = sharedPref.getString("reg_name", null)?.ifEmpty { null }
            ?: userSession?.nama_lengkap?.ifEmpty { null }
            ?: sharedPref.getString("username", null)
            ?: "Novrizal"

        val email = sharedPref.getString("reg_email", null)?.ifEmpty { null }
            ?: userSession?.email?.ifEmpty { null }
            ?: "$name@gmail.com"

        val phone = sharedPref.getString("reg_phone", null)?.ifEmpty { null }
            ?: userSession?.no_hp?.ifEmpty { null }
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

        val currentSaldo = userSession?.saldo_poin ?: sharedPref.getInt("saldo_poin", 500)
        val saldoFormatted = String.format(Locale("id", "ID"), "%,d", currentSaldo).replace(',', '.')
        binding.tvStatPoin.text = saldoFormatted

        // Hitung Tier Level berdasarkan Poin Akumulasi Seumur Hidup (bukan saldo yang bisa berkurang saat tukar voucher)
        val localAkumulasi = sharedPref.getInt("total_poin_akumulasi", currentSaldo)
        val poinAkumulasi = maxOf(currentSaldo, localAkumulasi)
        updateTierUi(poinAkumulasi)

        // Muat jumlah transaksi & voucher aktif secara dinamis (Lokal + Supabase Sync)
        val localTransaksiCount = sharedPref.getInt("stat_transaksi", 0)
        val localVoucherCount = sharedPref.getInt("stat_voucher", 0)
        binding.tvStatTransaksi.text = localTransaksiCount.toString()
        binding.tvStatVoucher.text = localVoucherCount.toString()

        val userId = userSession?.id ?: 1L
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Sync data user terbaru dari Supabase (level_member & saldo_poin)
                val resUser = SupabaseClient.instance.getUserById("eq.$userId")
                if (resUser.isSuccessful && !resUser.body().isNullOrEmpty()) {
                    val latestUser = resUser.body()!!.first()
                    sessionManager.saveUser(latestUser)
                    sessionManager.updateSaldoPoin(latestUser.saldo_poin)
                    updateTierUi(latestUser.saldo_poin, latestUser.level_member)
                }

                // Sync transaksi & akumulasi poin seumur hidup dari Supabase
                val resT = SupabaseClient.instance.getTransaksi("eq.$userId")
                if (resT.isSuccessful && !resT.body().isNullOrEmpty()) {
                    val listT = resT.body()!!
                    val totalTransaksi = maxOf(listT.size, localTransaksiCount)
                    binding.tvStatTransaksi.text = totalTransaksi.toString()
                }

                // Sync voucher aktif dari tabel user_vouchers (hanya yang status AKTIF dan belum expired)
                val resV = SupabaseClient.instance.getUserVouchers("eq.$userId")
                if (resV.isSuccessful && resV.body() != null) {
                    val listV = resV.body()!!
                    val activeVouchers = listV.count { v ->
                        val status = v.status ?: "AKTIF"
                        status.equals("AKTIF", ignoreCase = true) && !isVoucherExpired(v.masa_berlaku)
                    }
                    val finalVoucher = maxOf(activeVouchers, localVoucherCount)
                    binding.tvStatVoucher.text = finalVoucher.toString()
                }
            } catch (e: Exception) {
                // Pertahankan nilai lokal jika offline
            }
        }
    }

    private fun updateTierUi(poinAkumulasi: Int, dbLevel: String? = null) {
        if (_binding == null) return
        val sessionManager = SessionManager(requireContext())
        val userSession = sessionManager.getUser()
        val rawLevel = dbLevel ?: userSession?.level_member ?: ""

        val levelNum: Int
        val tierName: String
        val threshold: Int
        val nextName: String

        if (rawLevel.contains("Platinum", ignoreCase = true)) {
            levelNum = 4
            tierName = "Platinum Member"
            threshold = 10000
            nextName = "Maksimal"
        } else if (rawLevel.contains("Gold", ignoreCase = true)) {
            levelNum = 3
            tierName = "Gold Member"
            threshold = 10000
            nextName = "Platinum"
        } else if (rawLevel.contains("Silver", ignoreCase = true)) {
            levelNum = 2
            tierName = "Silver Member"
            threshold = 5000
            nextName = "Gold"
        } else if (rawLevel.contains("Bronze", ignoreCase = true)) {
            levelNum = 1
            tierName = "Bronze Member"
            threshold = 2500
            nextName = "Silver"
        } else {
            when {
                poinAkumulasi < 2500 -> {
                    levelNum = 1
                    tierName = "Bronze Member"
                    threshold = 2500
                    nextName = "Silver"
                }
                poinAkumulasi < 5000 -> {
                    levelNum = 2
                    tierName = "Silver Member"
                    threshold = 5000
                    nextName = "Gold"
                }
                poinAkumulasi < 10000 -> {
                    levelNum = 3
                    tierName = "Gold Member"
                    threshold = 10000
                    nextName = "Platinum"
                }
                else -> {
                    levelNum = 4
                    tierName = "Platinum Member"
                    threshold = 10000
                    nextName = "Maksimal"
                }
            }
        }

        binding.tvTingkatJudul.text = "Tingkat Eksklusif Level $levelNum dari 4"
        binding.tvTingkatNama.text = tierName
        binding.tvBadgeSejak.text = tierName.uppercase()

        binding.progressKemajuan.max = threshold
        binding.progressKemajuan.progress = poinAkumulasi.coerceAtMost(threshold)

        val akumulasiFormatted = String.format(Locale("id", "ID"), "%,d", poinAkumulasi).replace(',', '.')
        binding.tvKemajuanNilai.text = "$akumulasiFormatted / ${String.format(Locale("id", "ID"), "%,d", threshold).replace(',', '.')} Poin"

        val sisa = (threshold - poinAkumulasi).coerceAtLeast(0)
        val sisaFormatted = String.format(Locale("id", "ID"), "%,d", sisa).replace(',', '.')
        if (levelNum < 4) {
            binding.tvKemajuanLabel.text = "Menuju $nextName ($sisaFormatted Poin lagi)"
        } else {
            binding.tvKemajuanLabel.text = "Tingkat Tertinggi (Platinum Member)"
        }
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
