package com.example.nvb_dilan.Dashboard

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.model.MenuModel
import java.util.Locale

class MenuDashboardAdapter(
    private val menuList: List<MenuModel>,
    private val onItemClick: (MenuModel) -> Unit
) : RecyclerView.Adapter<MenuDashboardAdapter.MenuViewHolder>() {

    class MenuViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvIcon: TextView = view.findViewById(R.id.tvMenuIcon)
        val tvNama: TextView = view.findViewById(R.id.tvNamaMenu)
        val tvDesc: TextView = view.findViewById(R.id.tvDescMenu)
        val tvHarga: TextView = view.findViewById(R.id.tvHargaMenu)
        val tvPoin: TextView = view.findViewById(R.id.tvPoinCashback)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_menu_card, parent, false)
        return MenuViewHolder(view)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        val m = menuList[position]
        holder.tvIcon.text = m.icon ?: "☕"
        holder.tvNama.text = m.nama_menu ?: "Menu Kopi"
        holder.tvDesc.text = m.deskripsi ?: "Kopi susu gula aren"

        val harga = m.harga ?: 18000
        val hargaFormatted = String.format(Locale("id", "ID"), "%,d", harga).replace(',', '.')
        holder.tvHarga.text = "Rp $hargaFormatted"

        val poin = m.poin_cashback ?: 18
        holder.tvPoin.text = "+$poin poin"

        holder.itemView.setOnClickListener { onItemClick(m) }
    }

    override fun getItemCount(): Int = menuList.size
}
