package com.example.nvb_dilan.Point

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nvb_dilan.BaseActivity
import com.example.nvb_dilan.History.HistoryAdapter
import com.example.nvb_dilan.History.HistoryModel
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.databinding.FragmentPointBinding
import com.example.nvb_dilan.utils.SessionManager
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class PointFragment : Fragment() {
    private var _binding: FragmentPointBinding? = null
    private val binding get() = _binding!!

    private var allHistoryList: List<HistoryModel> = emptyList()
    private var selectedTabPosition: Int = 0 // 0: Semua, 1: Poin Masuk, 2: Poin Keluar

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentPointBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.layoutToolbar.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_poin_saya)
        }

        binding.rvPointHistory.layoutManager = LinearLayoutManager(requireContext())

        // Tab Filter
        binding.pillSemua.setOnClickListener { selectTab(0, binding.pillSemua) }
        binding.pillMasuk.setOnClickListener { selectTab(1, binding.pillMasuk) }
        binding.pillKeluar.setOnClickListener { selectTab(2, binding.pillKeluar) }

        // "Lihat Semua" -> Riwayat Transaksi
        binding.tvLihatSemua.setOnClickListener { (requireActivity() as BaseActivity).showHistory() }

        muatDataPoinDanRiwayat()
    }

    override fun onResume() {
        super.onResume()
        updateDataPoin()
        muatDataPoinDanRiwayat()
    }

    private fun selectTab(position: Int, pillView: TextView) {
        selectedTabPosition = position
        val semuaPill = listOf(binding.pillSemua, binding.pillMasuk, binding.pillKeluar)
        for (pill in semuaPill) {
            val on = pill == pillView
            pill.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), if (on) R.color.coffee_brown else R.color.white)
            )
            pill.setTextColor(ContextCompat.getColor(requireContext(), if (on) R.color.white else R.color.espresso))
        }
        filterListByTab()
    }

    private fun filterListByTab() {
        val b = _binding ?: return
        val filtered = when (selectedTabPosition) {
            1 -> allHistoryList.filter { it.isMasuk }
            2 -> allHistoryList.filter { !it.isMasuk }
            else -> allHistoryList
        }
        binding.rvPointHistory.adapter = HistoryAdapter(filtered)
        binding.tvPointKosong.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun muatDataPoinDanRiwayat() {
        val ctx = context ?: return
        if (_binding == null || !isAdded) return

        val sessionManager = SessionManager(ctx)
        val user = sessionManager.getUser()
        val userId = if ((user?.id ?: 0L) > 0L) user!!.id!! else 2L

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val combinedList = mutableListOf<HistoryModel>()

                // 1. Ambil transaksi dari Supabase (transaksi_poin)
                val resT = SupabaseClient.instance.getTransaksi("eq.$userId")
                if (resT.isSuccessful && !resT.body().isNullOrEmpty()) {
                    val listT = resT.body()!!.map { item ->
                        val tType = item.resolvedTipe.uppercase()
                        val isMasuk = !tType.contains("TUKAR") && !tType.contains("KELUAR")
                        val finalPoin = item.resolvedPoin
                        HistoryModel(
                            id = item.id ?: 0L,
                            userId = item.user_id,
                            judul = item.judul_transaksi,
                            tanggal = item.created_at?.take(10) ?: "Baru saja",
                            nominal = if (isMasuk) "Pesanan Selesai" else "Voucher Redeem",
                            poinText = if (isMasuk) "+$finalPoin Poin" else "-$finalPoin Poin",
                            isMasuk = isMasuk,
                            catatan = item.catatan
                        )
                    }
                    combinedList.addAll(listT)
                }

                // 2. Ambil user_vouchers dari Supabase (hanya sebagai cadangan jika belum tercatat di transaksi_poin)
                val resV = SupabaseClient.instance.getUserVouchers("eq.$userId")
                if (resV.isSuccessful && !resV.body().isNullOrEmpty()) {
                    for (v in resV.body()!!) {
                        val kode = v.kode_kupon.trim()
                        val sudahAdaDiTransaksi = combinedList.any { item ->
                            (kode.isNotEmpty() && item.catatan?.contains(kode, ignoreCase = true) == true) ||
                                    (item.judul.equals("Penukaran ${v.nama_voucher}", ignoreCase = true) &&
                                            item.tanggal == (v.created_at?.take(10) ?: "Baru saja"))
                        }

                        if (!sudahAdaDiTransaksi) {
                            combinedList.add(
                                HistoryModel(
                                    id = v.id ?: 0L,
                                    userId = v.user_id,
                                    judul = "Penukaran ${v.nama_voucher}",
                                    tanggal = v.created_at?.take(10) ?: "Baru saja",
                                    nominal = "Voucher Redeem",
                                    poinText = "-${v.poin_terpotong} Poin",
                                    isMasuk = false,
                                    catatan = "Kode Kupon: ${v.kode_kupon} (Valid s.d. ${v.masa_berlaku})"
                                )
                            )
                        }
                    }
                }

                val sortedList = combinedList.sortedWith(
                    compareByDescending<HistoryModel> { it.tanggal }
                        .thenByDescending { it.id }
                )

                // Berhenti jika halaman sudah ditinggalkan sebelum menyentuh UI
                if (_binding == null || !isAdded) return@launch

                allHistoryList = sortedList
                filterListByTab()
            } catch (e: Exception) {
                // Jangan tangkap pembatalan coroutine saat user pindah halaman
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                if (_binding == null || !isAdded) return@launch

                allHistoryList = emptyList()
                filterListByTab()
            }
        }
    }

    private fun tampilkanDefaultDemo() {
        allHistoryList = listOf(
            HistoryModel(3L, 1L, "Kopi Kenangan - Kelapa Gading", "12 Apr 2025", "Pesanan Selesai", "+450 Poin", true, "Pembelian 3x Kopi & Roti"),
            HistoryModel(2L, 1L, "Penukaran Voucher Kopi Diskon Rp 25.000", "14 Apr 2025", "Voucher Redeem", "-2.500 Poin", false, "Kode Kupon: KK-981245"),
            HistoryModel(1L, 1L, "Kopi Kenangan - Grand Indonesia", "Kemarin, 14:20", "Pesanan Selesai", "+150 Poin", true, "Pembelian 2x Kopi Mantan")
        ).sortedByDescending { it.id }
        filterListByTab()
    }

    private fun updateDataPoin() {
        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val sessionManager = SessionManager(requireContext())
        val userSession = sessionManager.getUser()
        val name = userSession?.nama_lengkap?.ifEmpty { null }
            ?: sharedPref.getString("reg_name", null)
            ?: sharedPref.getString("username", null)
            ?: "NOVRIZAL"

        val saldo = userSession?.saldo_poin ?: sharedPref.getInt("saldo_poin", 7450)

        binding.tvHeaderNama.text = "${name.uppercase(Locale.ROOT)} · MEMBER+"

        val saldoFormatted = String.format(Locale("id", "ID"), "%,d", saldo).replace(',', '.')
        binding.tvSaldoPoin.text = saldoFormatted

        val rupiah = saldo * 10
        val rupiahFormatted = String.format(Locale("id", "ID"), "%,d", rupiah).replace(',', '.')
        binding.tvSetaraRupiah.text = "Setara Rp $rupiahFormatted saldo belanja"

        binding.progressTier.max = 10000
        binding.progressTier.progress = saldo.coerceAtMost(10000)

        val sisa = (10000 - saldo).coerceAtLeast(0)
        val sisaFormatted = String.format(Locale("id", "ID"), "%,d", sisa).replace(',', '.')
        binding.tvSisaPoinLagi.text = "$sisaFormatted Poin Lagi"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
