package com.example.nvb_dilan.data.model

data class UserVoucherModel(
    val id: Long? = null,
    val user_id: Long,
    val nama_voucher: String,
    val kode_kupon: String,
    val poin_terpotong: Int,
    val masa_berlaku: String,
    val status: String? = "AKTIF",
    val created_at: String? = null
)
