package com.example.nvb_dilan.Voucher

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.model.VoucherModel
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VoucherAdapter(
    private var voucherList: List<VoucherModel>,
    private val claimedVoucherNames: Set<String>,
    private val onItemClick: (VoucherModel) -> Unit
) : RecyclerView.Adapter<VoucherAdapter.VoucherViewHolder>() {

    class VoucherViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvIcon: TextView = view.findViewById(R.id.tvIconVoucher)
        val tvMerchant: TextView = view.findViewById(R.id.tvMerchant)
        val tvNama: TextView = view.findViewById(R.id.tvNamaVoucher)
        val tvPoin: TextView = view.findViewById(R.id.tvPoin)
        val btnTukar: MaterialButton = view.findViewById(R.id.btnTukar)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VoucherViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_voucher_row, parent, false)
        return VoucherViewHolder(view)
    }

    private fun isVoucherExpired(masaBerlaku: String?): Boolean {
        if (masaBerlaku.isNullOrEmpty()) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val expiryDate = sdf.parse(masaBerlaku) ?: return false
            val currentDate = Date()
            currentDate.after(expiryDate)
        } catch (e: Exception) {
            false
        }
    }

    override fun onBindViewHolder(holder: VoucherViewHolder, position: Int) {
        val v = voucherList[position]
        val nama = v.nama_voucher ?: "Voucher Promo"
        val merchant = v.merchant ?: "Kopi Kenangan"
        val poin = v.poin_dibutuhkan ?: 500
        val kategori = (v.kategori ?: "kopi").lowercase()

        holder.tvNama.text = nama
        holder.tvMerchant.text = merchant

        val poinFormatted = String.format(Locale("id", "ID"), "%,d", poin).replace(',', '.')
        holder.tvPoin.text = "★ $poinFormatted Poin"

        holder.tvIcon.text = when (kategori) {
            "kopi" -> "☕"
            "kue", "roti", "croissant", "pastry" -> "🍰"
            "spesial", "paket", "bundling" -> "🎁"
            else -> "⭐"
        }

        val context = holder.itemView.context
        val isExpired = isVoucherExpired(v.masa_berlaku)
        val isClaimed = claimedVoucherNames.contains(nama.trim().lowercase())

        if (isExpired) {
            holder.btnTukar.text = "Kadaluarsa"
            holder.btnTukar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B0BEC5"))
            holder.itemView.alpha = 0.6f
            val expiredClick = {
                Toast.makeText(context, "Maaf, voucher ini sudah kadaluarsa!", Toast.LENGTH_SHORT).show()
            }
            holder.itemView.setOnClickListener { expiredClick() }
            holder.btnTukar.setOnClickListener { expiredClick() }
        } else if (isClaimed) {
            holder.btnTukar.text = "Sudah Diklaim"
            holder.btnTukar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#9E9E9E"))
            holder.itemView.alpha = 0.8f
            val claimedClick = {
                Toast.makeText(context, "Voucher ini sudah diklaim dan ada di menu 'Voucher Anda'!", Toast.LENGTH_SHORT).show()
            }
            holder.itemView.setOnClickListener { claimedClick() }
            holder.btnTukar.setOnClickListener { claimedClick() }
        } else {
            holder.btnTukar.text = "Tukar"
            holder.btnTukar.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.coffee_brown))
            holder.itemView.alpha = 1.0f
            holder.itemView.setOnClickListener { onItemClick(v) }
            holder.btnTukar.setOnClickListener { onItemClick(v) }
        }
    }

    override fun getItemCount(): Int = voucherList.size

    fun updateList(newList: List<VoucherModel>) {
        voucherList = newList
        notifyDataSetChanged()
    }
}
