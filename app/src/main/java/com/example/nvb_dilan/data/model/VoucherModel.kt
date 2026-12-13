package com.example.nvb_dilan.data.model

data class VoucherModel(
    val id: Long? = null,
    val nama_voucher: String? = "Voucher Promo",
    val merchant: String? = "Kopi Kenangan",
    val kategori: String? = "kopi",
    val poin_dibutuhkan: Int? = 500,
    val masa_berlaku: String? = "2026-12-12",
    val deskripsi: String? = ""
)
