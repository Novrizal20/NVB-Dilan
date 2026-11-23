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
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.api.SupabaseClient
import com.example.nvb_dilan.databinding.FragmentVoucherBinding
import kotlinx.coroutines.launch
import java.util.Locale

class VoucherFragment : Fragment() {
    private var _binding: FragmentVoucherBinding? = null
    private val binding get() = _binding!!

    // kartu yang diizinkan oleh kategori yang sedang dipilih
    private var kategoriTampil: List<View> = emptyList()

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

        val semuaKartu = listOf(
            binding.cardVoucher1, binding.cardVoucher2, binding.cardVoucher3,
            binding.cardVoucher4, binding.cardVoucher5, binding.cardVoucher6
        )
        kategoriTampil = semuaKartu

        // Kategori: Semua Promo, Kopi, Kue & Roti, Paket Hemat
        binding.pillSemuaPromo.setOnClickListener { pilihKategori(binding.pillSemuaPromo, semuaKartu) }
        binding.pillKopi.setOnClickListener {
            pilihKategori(binding.pillKopi, listOf(binding.cardVoucher1, binding.cardVoucher2, binding.cardVoucher3))
        }
        binding.pillKue.setOnClickListener {
            pilihKategori(binding.pillKue, listOf(binding.cardVoucher4, binding.cardVoucher5))
        }
        binding.pillPaket.setOnClickListener {
            pilihKategori(binding.pillPaket, listOf(binding.cardVoucher2, binding.cardVoucher3, binding.cardVoucher6))
        }

        // Kolom cari: menyaring voucher setiap kali teks berubah
        binding.etCari.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                terapkanFilter()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Klik banner
        val v1Action = { showDetail("Kopi Kenangan - Voucher Diskon Rp 25.000", 2500, "Berlaku untuk semua varian kopi di seluruh gerai Kopi Kenangan.") }
        binding.cardFlash.setOnClickListener { v1Action() }

        // Datang dari Dashboard (kartu menu kopi / kue / promo) -> kategori langsung terpilih
        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        when (sharedPref.getString("kategori_voucher", null)) {
            "kopi" -> binding.pillKopi.performClick()
            "kue" -> binding.pillKue.performClick()
            "paket" -> binding.pillPaket.performClick()
        }
        sharedPref.edit().remove("kategori_voucher").apply()

        // Muat daftar voucher dari Supabase untuk pelanggan
        muatVoucherSupabase()
    }

    private fun muatVoucherSupabase() {
        lifecycleScope.launch {
            try {
                val response = SupabaseClient.instance.getVouchers()
                if (response.isSuccessful && response.body() != null) {
                    val listVouchers = response.body()!!

                    val kartuList = listOf(
                        Triple(binding.cardVoucher1, binding.cardVoucher1Nama, binding.cardVoucher1Poin),
                        Triple(binding.cardVoucher2, binding.cardVoucher2Nama, binding.cardVoucher2Poin),
                        Triple(binding.cardVoucher3, binding.cardVoucher3Nama, binding.cardVoucher3Poin),
                        Triple(binding.cardVoucher4, binding.cardVoucher4Nama, binding.cardVoucher4Poin),
                        Triple(binding.cardVoucher5, binding.cardVoucher5Nama, binding.cardVoucher5Poin),
                        Triple(binding.cardVoucher6, binding.cardVoucher6Nama, binding.cardVoucher6Poin)
                    )

                    for (i in kartuList.indices) {
                        val (card, tvNama, tvPoin) = kartuList[i]
                        if (i < listVouchers.size) {
                            val v = listVouchers[i]
                            card.visibility = View.VISIBLE
                            tvNama.text = v.nama_voucher
                            val poinFormatted = String.format(Locale("id", "ID"), "%,d", v.poin_dibutuhkan).replace(',', '.')
                            tvPoin.text = "★ $poinFormatted Poin"

                            val action = { showDetail(v.nama_voucher, v.poin_dibutuhkan, v.deskripsi) }
                            card.setOnClickListener { action() }
                        } else {
                            card.visibility = View.GONE
                        }
                    }

                    terapkanFilter()
                }
            } catch (e: Exception) {
                // Fallback offline
            }
        }
    }

    private fun pilihKategori(aktif: TextView, tampil: List<View>) {
        kategoriTampil = tampil
        val semuaPill = listOf(binding.pillSemuaPromo, binding.pillKopi, binding.pillKue, binding.pillPaket)
        for (pill in semuaPill) {
            val on = pill == aktif
            pill.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), if (on) R.color.coffee_brown else R.color.white)
            )
            pill.setTextColor(ContextCompat.getColor(requireContext(), if (on) R.color.white else R.color.espresso))
        }
        terapkanFilter()
    }

    private fun terapkanFilter() {
        val kata = binding.etCari.text.toString().trim()
        val pasangan = listOf(
            binding.cardVoucher1 to binding.cardVoucher1Nama,
            binding.cardVoucher2 to binding.cardVoucher2Nama,
            binding.cardVoucher3 to binding.cardVoucher3Nama,
            binding.cardVoucher4 to binding.cardVoucher4Nama,
            binding.cardVoucher5 to binding.cardVoucher5Nama,
            binding.cardVoucher6 to binding.cardVoucher6Nama
        )
        var adaYangTampil = false
        for ((kartu, nama) in pasangan) {
            val cocok = kartu in kategoriTampil && (kata.isEmpty() || nama.text.contains(kata, ignoreCase = true))
            kartu.visibility = if (cocok) View.VISIBLE else View.GONE
            if (cocok) adaYangTampil = true
        }
        binding.tvVoucherKosong.visibility = if (adaYangTampil) View.GONE else View.VISIBLE
    }

    private fun showDetail(nama: String, poin: Int, berlaku: String) {
        val intent = Intent(requireContext(), DetailPromoActivity::class.java).apply {
            putExtra("EXTRA_NAMA", nama)
            putExtra("EXTRA_POIN", poin)
            putExtra("EXTRA_BERLAKU", berlaku)
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
