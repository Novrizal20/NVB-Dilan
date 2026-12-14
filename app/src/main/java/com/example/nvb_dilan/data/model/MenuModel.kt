package com.example.nvb_dilan.data.model

data class MenuModel(
    val id: Long? = null,
    val nama_menu: String? = null,
    val kategori: String? = null,
    val deskripsi: String? = null,
    val harga: Int? = null,
    val poin_cashback: Int? = null,
    val icon: String? = "☕"
)
