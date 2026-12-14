package com.example.nvb_dilan.data.model

data class TransaksiModel(
    val id: Long? = null,
    val user_id: Long,
    val judul_transaksi: String,
    val tipe: String? = null,
    val jenis_transaksi: String? = null,
    val poin: Int = 0,
    val jumlah_poin: Int = 0,
    val nominal_rupiah: Int? = 0,
    val catatan: String? = null,
    val tanggal: String? = null,
    val created_at: String? = null
) {
    val resolvedTipe: String
        get() = tipe?.ifEmpty { null } ?: jenis_transaksi ?: "DAPAT_POIN"

    val resolvedPoin: Int
        get() = if (poin > 0) poin else jumlah_poin
}
