package com.example.nvb_dilan.Dashboard

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.nvb_dilan.R
import com.example.nvb_dilan.Voucher.DetailPromoActivity
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.data.model.MenuModel
import com.example.nvb_dilan.databinding.FragmentDashboardBinding
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class DashboardFragment : Fragment() {
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.layoutToolbar.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_dashboard)
        }

        // Foto profil di header -> pindah ke tab Profil lewat bottom navigation
        binding.imgProfile.setOnClickListener { goToTab(R.id.profil) }

        // Kartu Gold: tombol "Eksklusif Gold" -> AlertDialog keuntungan member Gold
        binding.btnEksklusif.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keuntungan Member Gold")
                .setMessage("1. Cashback 5% untuk setiap transaksi.\n2. Promo kopi dan kue eksklusif member Gold.\n3. Poin dapat ditukar voucher di Katalog Promo.")
                .setPositiveButton("Tutup") { dialog, _ -> dialog.dismiss() }
                .show()
        }

        // Tantangan Hari Ini -> tab Poin
        binding.cardTantangan.setOnClickListener { goToTab(R.id.point) }
        binding.tvLihatSemuaPromo.setOnClickListener { goToTab(R.id.voucher) }

        muatMenuDatabase()
    }

    override fun onResume() {
        super.onResume()
        updateDataDashboard()
    }

    private fun updateDataDashboard() {
        val sessionManager = SessionManager(requireContext())
        val userSession = sessionManager.getUser()

        // Muat foto profil dari SessionManager ke header Dashboard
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

        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val name = userSession?.nama_lengkap?.ifEmpty { null }
            ?: sharedPref.getString("reg_name", null)
            ?: sharedPref.getString("username", null)
            ?: "Novrizal"

        val saldo = userSession?.saldo_poin ?: sharedPref.getInt("saldo_poin", 7450)

        binding.tvGreeting.text = "Hai, $name!"

        val saldoFormatted = String.format(Locale("id", "ID"), "%,d", saldo).replace(',', '.')
        binding.tvPoinValue.text = saldoFormatted

        val rupiah = saldo * 10
        val rupiahFormatted = String.format(Locale("id", "ID"), "%,d", rupiah).replace(',', '.')
        binding.tvKonversiValue.text = "Rp $rupiahFormatted"

        // Hitung Tier Level berdasarkan Poin Akumulasi Seumur Hidup (bukan saldo yang bisa berkurang saat tukar voucher)
        val localAkumulasi = sharedPref.getInt("total_poin_akumulasi", saldo)
        val poinAkumulasi = maxOf(saldo, localAkumulasi)
        updateTierUi(poinAkumulasi)

        // Muat Promo & User Data terbaru dari Supabase
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val userId = userSession?.id ?: 1L
                val resUser = SupabaseClient.instance.getUserById("eq.$userId")
                if (resUser.isSuccessful && !resUser.body().isNullOrEmpty()) {
                    val latestUser = resUser.body()!!.first()
                    sessionManager.saveUser(latestUser)
                    sessionManager.updateSaldoPoin(latestUser.saldo_poin)
                    updateTierUi(latestUser.saldo_poin, latestUser.level_member)
                }

                val resT = SupabaseClient.instance.getTransaksi("eq.$userId")
                if (resT.isSuccessful && !resT.body().isNullOrEmpty()) {
                    val listT = resT.body()!!
                    val totalDapatDB = listT.filter { it.tipe != "TUKAR_VOUCHER" }.sumOf { it.poin }
                    val finalAkumulasi = maxOf(poinAkumulasi, totalDapatDB)
                    updateTierUi(finalAkumulasi, userSession?.level_member)
                }

                val res = SupabaseClient.instance.getVouchers()
                val resMyVouchers = SupabaseClient.instance.getUserVouchers("eq.$userId")
                val claimedNames = mutableSetOf<String>()
                if (resMyVouchers.isSuccessful && resMyVouchers.body() != null) {
                    for (myV in resMyVouchers.body()!!) {
                        claimedNames.add(myV.nama_voucher.trim().lowercase())
                    }
                }
                val localClaimed = sharedPref.getStringSet("claimed_voucher_names", emptySet()) ?: emptySet()
                claimedNames.addAll(localClaimed)

                if (res.isSuccessful && !res.body().isNullOrEmpty()) {
                    val list = res.body()!!
                    val specialList = list.filter {
                        val cat = (it.kategori ?: "").lowercase()
                        cat == "spesial" || cat == "paket" || cat == "bundling"
                    }.sortedBy { it.id ?: 0L }
                    val targetPool = if (specialList.isNotEmpty()) specialList else list.sortedBy { it.id ?: 0L }

                    val availablePromo = targetPool.firstOrNull {
                        !claimedNames.contains((it.nama_voucher ?: "").trim().lowercase())
                    } ?: targetPool.first()

                    val isAlreadyClaimed = claimedNames.contains((availablePromo.nama_voucher ?: "").trim().lowercase())

                    val nama = availablePromo.nama_voucher ?: "Diskon 20%"
                    val desc = if (isAlreadyClaimed) "Sudah diklaim - Cek di menu Voucher Anda" else (availablePromo.deskripsi ?: "Enak nyooo")
                    val poin = availablePromo.poin_dibutuhkan ?: 10
                    val masa = availablePromo.masa_berlaku ?: "2026-12-29"

                    binding.tvPromoEmoji.text = if (isAlreadyClaimed) "✅" else "🎁"
                    binding.tvPromoJudul.text = if (isAlreadyClaimed) "$nama (Sudah Diklaim)" else nama
                    binding.tvPromoDesc.text = desc

                    binding.cardPromoEks.setOnClickListener {
                        if (isAlreadyClaimed) {
                            Toast.makeText(requireContext(), "Voucher ini sudah diklaim! Cek di menu Voucher Anda.", Toast.LENGTH_SHORT).show()
                        } else {
                            val intent = Intent(requireContext(), DetailPromoActivity::class.java).apply {
                                putExtra("EXTRA_NAMA", nama)
                                putExtra("EXTRA_POIN", poin)
                                putExtra("EXTRA_DESC", desc)
                                putExtra("EXTRA_MASA", masa)
                            }
                            startActivity(intent)
                        }
                    }
                }
            } catch (e: Exception) {
                // Pertahankan promo default jika offline
            }
        }

        // Logika Tantangan Harian (Daily Challenge Reset pukul 00:00 / tengah malam)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val todayStr = sdf.format(Date())
        val lastDate = sharedPref.getString("last_challenge_date", "") ?: ""

        if (lastDate != todayStr) {
            sharedPref.edit()
                .putString("last_challenge_date", todayStr)
                .putInt("progress_tantangan", 0)
                .putBoolean("tantangan_claimed", false)
                .apply()
        }

        val progressTantangan = sharedPref.getInt("progress_tantangan", 0)
        val isSelesai = progressTantangan >= 2

        if (isSelesai) {
            binding.cardTantangan.visibility = View.GONE
        } else {
            binding.cardTantangan.visibility = View.VISIBLE
            binding.tvProgressValue.text = "$progressTantangan / 2 Cup"
            binding.progressBar.progress = progressTantangan * 50
            binding.cardTantangan.setOnClickListener { goToTab(R.id.point) }
        }
    }

    private fun muatMenuDatabase() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = SupabaseClient.instance.getMenu()
                if (res.isSuccessful && !res.body().isNullOrEmpty()) {
                    val listMenu = res.body()!!
                    val listKopi = listMenu.filter { (it.kategori ?: "").lowercase() == "kopi" }
                    val listKue = listMenu.filter {
                        val cat = (it.kategori ?: "").lowercase()
                        cat == "kue" || cat == "roti" || cat == "pastry"
                    }

                    if (listKopi.isNotEmpty()) {
                        binding.rvMenuKopi.adapter = MenuDashboardAdapter(listKopi) { item ->
                            val hargaFormatted = "Rp " + String.format(Locale("id", "ID"), "%,d", item.harga ?: 18000).replace(',', '.')
                            bukaDetailMenu(item.icon ?: "☕", item.nama_menu ?: "Kopi Kenangan", item.deskripsi ?: "", hargaFormatted, item.poin_cashback ?: 18)
                        }
                    } else {
                        tampilkanDefaultKopi()
                    }

                    if (listKue.isNotEmpty()) {
                        binding.rvMenuKue.adapter = MenuDashboardAdapter(listKue) { item ->
                            val hargaFormatted = "Rp " + String.format(Locale("id", "ID"), "%,d", item.harga ?: 22000).replace(',', '.')
                            bukaDetailMenu(item.icon ?: "🍰", item.nama_menu ?: "Kue & Roti", item.deskripsi ?: "", hargaFormatted, item.poin_cashback ?: 22)
                        }
                    } else {
                        tampilkanDefaultKue()
                    }
                } else {
                    tampilkanDefaultMenu()
                }
            } catch (e: Exception) {
                tampilkanDefaultMenu()
            }
        }
    }

    private fun tampilkanDefaultMenu() {
        tampilkanDefaultKopi()
        tampilkanDefaultKue()
    }

    private fun tampilkanDefaultKopi() {
        val defaultKopi = listOf(
            MenuModel(1L, "Kopi Kenangan Mantan", "kopi", "Kopi susu gula aren", 18000, 18, "☕"),
            MenuModel(2L, "Caffe Latte", "kopi", "Espresso dan susu steamed", 24000, 24, "☕"),
            MenuModel(3L, "Cappuccino", "kopi", "Foam lembut, rasa pekat", 24000, 24, "☕"),
            MenuModel(4L, "Americano", "kopi", "Espresso dan air panas", 20000, 20, "☕")
        )
        binding.rvMenuKopi.adapter = MenuDashboardAdapter(defaultKopi) { item ->
            val hargaFormatted = "Rp " + String.format(Locale("id", "ID"), "%,d", item.harga ?: 18000).replace(',', '.')
            bukaDetailMenu(item.icon ?: "☕", item.nama_menu ?: "Kopi Kenangan", item.deskripsi ?: "", hargaFormatted, item.poin_cashback ?: 18)
        }
    }

    private fun tampilkanDefaultKue() {
        val defaultKue = listOf(
            MenuModel(5L, "Mont Blanc", "kue", "Krim kastanye lembut", 28000, 28, "🍰"),
            MenuModel(6L, "Croissant Almond", "kue", "Renyah dengan isi almond", 22000, 22, "🥐"),
            MenuModel(7L, "Brownies Choco", "kue", "Cokelat pekat dan lembut", 18000, 18, "🍫"),
            MenuModel(8L, "Donat Gula", "kue", "Empuk, taburan gula halus", 12000, 12, "🍩")
        )
        binding.rvMenuKue.adapter = MenuDashboardAdapter(defaultKue) { item ->
            val hargaFormatted = "Rp " + String.format(Locale("id", "ID"), "%,d", item.harga ?: 22000).replace(',', '.')
            bukaDetailMenu(item.icon ?: "🍰", item.nama_menu ?: "Kue & Roti", item.deskripsi ?: "", hargaFormatted, item.poin_cashback ?: 22)
        }
    }

    private fun bukaDetailMenu(icon: String, nama: String, desc: String, harga: String, poin: Int) {
        val intent = Intent(requireContext(), DetailMenuActivity::class.java).apply {
            putExtra("EXTRA_ICON", icon)
            putExtra("EXTRA_NAMA", nama)
            putExtra("EXTRA_DESC", desc)
            putExtra("EXTRA_HARGA", harga)
            putExtra("EXTRA_POIN", poin)
        }
        startActivity(intent)
    }

    private fun updateTierUi(poinAkumulasi: Int, dbLevel: String? = null) {
        if (_binding == null) return
        val sessionManager = SessionManager(requireContext())
        val userSession = sessionManager.getUser()
        val rawLevel = dbLevel ?: userSession?.level_member ?: ""

        val tierBadgeText: String
        val cardTierText: String
        val btnTierText: String
        val promoHeaderText: String

        if (rawLevel.contains("Platinum", ignoreCase = true)) {
            tierBadgeText = "PLATINUM MEMBER"
            cardTierText = "MEMBER+ PLATINUM"
            btnTierText = "Eksklusif Platinum"
            promoHeaderText = "Promo Eksklusif Platinum"
        } else if (rawLevel.contains("Gold", ignoreCase = true)) {
            tierBadgeText = "GOLD MEMBER"
            cardTierText = "MEMBER+ GOLD"
            btnTierText = "Eksklusif Gold"
            promoHeaderText = "Promo Eksklusif Gold"
        } else if (rawLevel.contains("Silver", ignoreCase = true)) {
            tierBadgeText = "SILVER MEMBER"
            cardTierText = "MEMBER+ SILVER"
            btnTierText = "Eksklusif Silver"
            promoHeaderText = "Promo Eksklusif Silver"
        } else if (rawLevel.contains("Bronze", ignoreCase = true)) {
            tierBadgeText = "BRONZE MEMBER"
            cardTierText = "MEMBER+ BRONZE"
            btnTierText = "Eksklusif Bronze"
            promoHeaderText = "Promo Eksklusif Bronze"
        } else {
            if (poinAkumulasi < 2500) {
                tierBadgeText = "BRONZE MEMBER"
                cardTierText = "MEMBER+ BRONZE"
                btnTierText = "Eksklusif Bronze"
                promoHeaderText = "Promo Eksklusif Bronze"
            } else if (poinAkumulasi < 5000) {
                tierBadgeText = "SILVER MEMBER"
                cardTierText = "MEMBER+ SILVER"
                btnTierText = "Eksklusif Silver"
                promoHeaderText = "Promo Eksklusif Silver"
            } else if (poinAkumulasi < 10000) {
                tierBadgeText = "GOLD MEMBER"
                cardTierText = "MEMBER+ GOLD"
                btnTierText = "Eksklusif Gold"
                promoHeaderText = "Promo Eksklusif Gold"
            } else {
                tierBadgeText = "PLATINUM MEMBER"
                cardTierText = "MEMBER+ PLATINUM"
                btnTierText = "Eksklusif Platinum"
                promoHeaderText = "Promo Eksklusif Platinum"
            }
        }

        binding.badgeHeaderGold.text = tierBadgeText
        binding.tvCardTier.text = cardTierText
        binding.btnEksklusif.text = btnTierText
        binding.tvPromoEks.text = "Promo Eksklusif"
    }

    private fun goToTab(itemId: Int) {
        requireActivity().findViewById<BottomNavigationView>(R.id.bottom_nav_view).selectedItemId = itemId
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
