package com.example.nvb_dilan.Voucher

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.data.model.VoucherModel
import com.example.nvb_dilan.databinding.FragmentVoucherBinding
import com.example.nvb_dilan.utils.SessionManager
import kotlinx.coroutines.launch

class VoucherFragment : Fragment() {
    private var _binding: FragmentVoucherBinding? = null
    private val binding get() = _binding!!

    private var allVouchers: List<VoucherModel> = emptyList()
    private var selectedCategory: String = "semua"
    private var currentClaimedNames: Set<String> = emptySet()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentVoucherBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.layoutToolbar.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_voucher)
        }

        binding.rvVoucherList.layoutManager = LinearLayoutManager(requireContext())

        // Pill Kategori Click Listeners
        binding.pillSemuaPromo.setOnClickListener { filterCategory("semua", binding.pillSemuaPromo) }
        binding.pillKopi.setOnClickListener { filterCategory("kopi", binding.pillKopi) }
        binding.pillKue.setOnClickListener { filterCategory("kue", binding.pillKue) }
        binding.pillPaket.setOnClickListener { filterCategory("spesial", binding.pillPaket) }

        // Kolom pencarian
        binding.etCari.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilterAndSearch()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Datang dari Dashboard
        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        when (sharedPref.getString("kategori_voucher", null)) {
            "kopi" -> binding.pillKopi.performClick()
            "kue" -> binding.pillKue.performClick()
            "paket" -> binding.pillPaket.performClick()
        }
        sharedPref.edit().remove("kategori_voucher").apply()

        muatVoucherSupabase()
    }

    override fun onResume() {
        super.onResume()
        muatVoucherSupabase()
    }

    private fun muatVoucherSupabase() {
        val ctx = context ?: return
        if (_binding == null || !isAdded) return

        // Reset state voucher yang sudah diklaim sebelum memuat data akun aktif
        currentClaimedNames = emptySet()

        val sessionManager = SessionManager(ctx)
        val rawUserId = sessionManager.getUser()?.id
        val userId = if (rawUserId != null && rawUserId > 0L) rawUserId else null

        val sharedPref = ctx.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val localClaimed = if (userId != null) {
            sharedPref.getStringSet("claimed_voucher_names_$userId", emptySet()) ?: emptySet()
        } else {
            emptySet()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val resVouchers = SupabaseClient.instance.getVouchers()
                val claimedNames = mutableSetOf<String>()
                claimedNames.addAll(localClaimed)

                if (userId != null) {
                    val resMyVouchers = SupabaseClient.instance.getUserVouchers("eq.$userId")
                    if (resMyVouchers.isSuccessful && resMyVouchers.body() != null) {
                        for (myV in resMyVouchers.body()!!) {
                            claimedNames.add(myV.nama_voucher.trim().lowercase())
                        }
                    }
                }

                if (_binding == null || !isAdded) return@launch
                currentClaimedNames = claimedNames

                if (resVouchers.isSuccessful && resVouchers.body() != null) {
                    allVouchers = resVouchers.body()!!
                    applyFilterAndSearch()
                } else {
                    tampilkanFallbackVouchers()
                }
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                if (_binding == null || !isAdded) return@launch

                currentClaimedNames = localClaimed
                tampilkanFallbackVouchers()
            }
        }
    }

    private fun tampilkanFallbackVouchers() {
        if (_binding == null || !isAdded) return
        allVouchers = listOf(
            VoucherModel(1L, "Beli 2 Gratis 1", "Kopi Kenangan", "kopi", 500, "2026-12-12", "Letss goo"),
            VoucherModel(2L, "Diskon 20%", "Kopi Kenangan", "spesial", 1000, "2026-12-12", "Enak nyooo"),
            VoucherModel(3L, "Gratis 1 Croissant Almond", "Kopi Kenangan", "kue", 500, "2026-12-12", "Minimal belanja rp200.000")
        )
        applyFilterAndSearch()
    }

    private fun filterCategory(category: String, pillView: TextView) {
        val b = _binding ?: return
        val ctx = context ?: return

        selectedCategory = category
        val semuaPill = listOf(b.pillSemuaPromo, b.pillKopi, b.pillKue, b.pillPaket)
        for (pill in semuaPill) {
            val on = pill == pillView
            pill.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(ctx, if (on) R.color.coffee_brown else R.color.white)
            )
            pill.setTextColor(ContextCompat.getColor(ctx, if (on) R.color.white else R.color.espresso))
        }

        applyFilterAndSearch()
    }

    private fun applyFilterAndSearch() {
        val b = _binding ?: return
        val query = b.etCari.text.toString().trim().lowercase()

        val filtered = allVouchers.filter { v ->
            val cat = (v.kategori ?: "").lowercase()
            val matchCategory = when (selectedCategory) {
                "semua" -> true
                "kopi" -> cat == "kopi"
                "kue" -> cat == "kue" || cat == "roti" || cat == "pastry"
                "spesial", "paket" -> cat == "spesial" || cat == "paket" || cat == "bundling"
                else -> true
            }
            val matchQuery = query.isEmpty() || (v.nama_voucher?.lowercase()?.contains(query) == true)
            matchCategory && matchQuery
        }

        b.rvVoucherList.adapter = VoucherAdapter(filtered, currentClaimedNames) { v ->
            showDetail(
                nama = v.nama_voucher ?: "Voucher Promo",
                poin = v.poin_dibutuhkan ?: 500,
                desc = v.deskripsi ?: "Berlaku untuk semua varian.",
                masa = v.masa_berlaku ?: "2026-12-12"
            )
        }

        b.tvVoucherKosong.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showDetail(nama: String, poin: Int, desc: String, masa: String) {
        val ctx = context ?: return
        val intent = Intent(ctx, DetailPromoActivity::class.java).apply {
            putExtra("EXTRA_NAMA", nama)
            putExtra("EXTRA_POIN", poin)
            putExtra("EXTRA_DESC", desc)
            putExtra("EXTRA_MASA", masa)
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}