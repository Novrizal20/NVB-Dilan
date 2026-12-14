package com.example.nvb_dilan.History

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.databinding.FragmentHistoryBinding
import com.example.nvb_dilan.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryFragment : Fragment() {
    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private var allHistoryList: List<HistoryModel> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.layoutToolbar.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_riwayat)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
        }
        binding.layoutToolbar.toolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        binding.rvHistoryList.layoutManager = LinearLayoutManager(requireContext())

        setupTabLayout()

        // READ: Muat transaksi dari Supabase
        muatTransaksiSupabase()
    }

    private fun setupTabLayout() {
        val tabLayout = binding.tabLayoutHistory
        tabLayout.removeAllTabs()
        tabLayout.addTab(tabLayout.newTab().setText("Semua"))
        tabLayout.addTab(tabLayout.newTab().setText("Poin Masuk"))
        tabLayout.addTab(tabLayout.newTab().setText("Penukaran"))

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                tab?.let { filterHistoryByTab(it.position) }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun muatTransaksiSupabase() {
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
                            poinText = if (isMasuk) "+$finalPoin Poin" else "-${finalPoin} Poin",
                            isMasuk = isMasuk,
                            catatan = item.catatan,
                            nominalRupiah = item.nominal_rupiah?.takeIf { it > 0 }
                                ?: parseNominalDariCatatan(item.catatan)
                        )
                    }
                    combinedList.addAll(listT)
                }

                // 2. Ambil user_vouchers dari Supabase (lewati jika kode kupon sudah ada di transaksi_poin)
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

                if (_binding == null || !isAdded) return@launch

                val sortedList = combinedList.sortedWith(
                    compareByDescending<HistoryModel> { it.tanggal }
                        .thenByDescending { it.id }
                )
                tampilkanList(sortedList)
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                if (_binding == null || !isAdded) return@launch
                tampilkanList(emptyList())
            }
        }
    }

    override fun onResume() {
        super.onResume()
        muatTransaksiSupabase()
    }

    private fun filterHistoryByTab(position: Int) {
        val filteredList = when (position) {
            1 -> allHistoryList.filter { it.isMasuk }
            2 -> allHistoryList.filter { !it.isMasuk }
            else -> allHistoryList
        }
        tampilkanListInternal(filteredList)
    }

    private fun tampilkanList(historyList: List<HistoryModel>) {
        val b = _binding ?: return
        allHistoryList = historyList
        val selectedPosition = b.tabLayoutHistory.selectedTabPosition
        filterHistoryByTab(if (selectedPosition >= 0) selectedPosition else 0)
    }

    private fun tampilkanListInternal(historyList: List<HistoryModel>) {
        val b = _binding ?: return
        b.rvHistoryList.adapter = HistoryAdapter(historyList)
        // Total & jumlah transaksi = pesanan (bukan voucher) bulan berjalan, tidak terpengaruh tab
        val pesananBulanIni = allHistoryList.filter { it.isMasuk && isBulanIni(it.tanggal) }
        b.tvJumlahTransaksi.text = "${pesananBulanIni.size} Transaksi"

        val totalBelanja = pesananBulanIni.sumOf { it.nominalRupiah }
        val totalFormatted = String.format(Locale("id", "ID"), "%,d", totalBelanja).replace(',', '.')
        b.tvTotalBelanja.text = "Rp $totalFormatted"

        // Periode bulan & tahun secara dinamis
        val monthYear = SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(Date())
        b.tvPeriode.text = "Periode: $monthYear"
    }
    private fun isBulanIni(tanggal: String): Boolean {
        if (tanggal == "Baru saja") return true
        val bulanIni = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        return tanggal.startsWith(bulanIni)
    }

    // Ambil nominal dari catatan format: "Pesanan 2x Kopi (Rp 36.000)"
    private fun parseNominalDariCatatan(catatan: String?): Int {
        if (catatan.isNullOrEmpty()) return 0
        val match = Regex("""\(Rp\s*([\d.]+)\)""").find(catatan) ?: return 0
        return match.groupValues[1].replace(".", "").toIntOrNull() ?: 0
    }
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
