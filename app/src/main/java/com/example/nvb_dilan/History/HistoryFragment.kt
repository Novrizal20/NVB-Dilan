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
        val sessionManager = SessionManager(requireContext())
        val user = sessionManager.getUser()
        val userId = user?.id ?: 1L

        lifecycleScope.launch {
            try {
                val response = SupabaseClient.instance.getTransaksi("eq.$userId")
                if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                    val listData = response.body()!!.map { item ->
                        HistoryModel(
                            id = item.id,
                            userId = item.user_id,
                            judul = item.judul_transaksi,
                            tanggal = "Hari ini",
                            nominal = if (item.tipe == "TUKAR_VOUCHER") "Voucher Redeem" else "Pesanan Selesai",
                            poinText = if (item.tipe == "TUKAR_VOUCHER") "-${item.poin} Poin" else "+${item.poin} Poin",
                            isMasuk = item.tipe != "TUKAR_VOUCHER",
                            catatan = item.catatan
                        )
                    }
                    tampilkanList(listData)
                } else {
                    tampilkanDefaultDemo()
                }
            } catch (e: Exception) {
                tampilkanDefaultDemo()
            }
        }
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
        allHistoryList = historyList
        val selectedPosition = binding.tabLayoutHistory.selectedTabPosition
        filterHistoryByTab(if (selectedPosition >= 0) selectedPosition else 0)
    }

    private fun tampilkanListInternal(historyList: List<HistoryModel>) {
        binding.rvHistoryList.adapter = HistoryAdapter(historyList)
        binding.tvJumlahTransaksi.text = "${historyList.size} Transaksi"
    }

    private fun tampilkanDefaultDemo() {
        val defaultList = listOf(
            HistoryModel(1L, 1L, "Kopi Kenangan - MKG 3", "15 Apr 2025, 14:10", "Rp 75.000", "+150 Poin", true, "Pembelian 2x Kopi Mantan"),
            HistoryModel(2L, 1L, "Kopi Kenangan - Sudirman", "14 Apr 2025, 08:45", "Rp 45.000", "+90 Poin", true, "Pembelian 1x Latte"),
            HistoryModel(3L, 1L, "Kopi Kenangan - Grand Indonesia", "13 Apr 2025, 13:05", "Rp 60.000", "+120 Poin", true, "Pembelian 2x Americano"),
            HistoryModel(4L, 1L, "Penukaran Voucher Diskon Rp 25.000", "10 Apr 2025, 16:45", "Voucher Redeem", "-2.500 Poin", false, "Voucher berhasil ditukar")
        )
        tampilkanList(defaultList)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
