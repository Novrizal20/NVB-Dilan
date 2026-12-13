package com.example.nvb_dilan.Voucher

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.nvb_dilan.R
import com.example.nvb_dilan.data.model.UserVoucherModel
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MyVoucherAdapter(
    private val voucherList: List<UserVoucherModel>,
    private val onShowQrClick: (UserVoucherModel) -> Unit
) : RecyclerView.Adapter<MyVoucherAdapter.MyVoucherViewHolder>() {

    class MyVoucherViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNama: TextView = view.findViewById(R.id.tvNamaVoucher)
        val tvKode: TextView = view.findViewById(R.id.tvKodeKupon)
        val tvMasa: TextView = view.findViewById(R.id.tvMasaBerlaku)
        val tvPoin: TextView = view.findViewById(R.id.tvPoinTerpotong)
        val tvBadge: TextView = view.findViewById(R.id.tvStatusBadge)
        val btnQr: MaterialButton = view.findViewById(R.id.btnShowQr)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MyVoucherViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_my_voucher_row, parent, false)
        return MyVoucherViewHolder(view)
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

    override fun onBindViewHolder(holder: MyVoucherViewHolder, position: Int) {
        val v = voucherList[position]
        holder.tvNama.text = v.nama_voucher
        holder.tvKode.text = "Kode: ${v.kode_kupon}"
        holder.tvMasa.text = "Berlaku s.d. ${v.masa_berlaku}"

        val poinFormatted = String.format(Locale("id", "ID"), "%,d", v.poin_terpotong).replace(',', '.')
        holder.tvPoin.text = "★ $poinFormatted Poin"

        val context = holder.itemView.context
        val isUsed = (v.status ?: "").equals("TERPAKAI", ignoreCase = true)
        val isExpired = isVoucherExpired(v.masa_berlaku)

        if (isUsed) {
            // 2. Sudah diklaim / terpakai
            holder.tvBadge.visibility = View.VISIBLE
            holder.tvBadge.text = "TERPAKAI"
            holder.tvBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E0E0E0"))
            holder.tvBadge.setTextColor(Color.parseColor("#616161"))

            holder.btnQr.text = "Sudah Diklaim"
            holder.btnTukarDisabledStyle(context)
            holder.itemView.alpha = 0.65f

            val usedClick = {
                MaterialAlertDialogBuilder(context)
                    .setTitle("Voucher Sudah Ditukar")
                    .setMessage("Voucher '${v.nama_voucher}' dengan kode ${v.kode_kupon} telah digunakan di kasir.")
                    .setPositiveButton("Tutup", null)
                    .show()
            }
            holder.btnQr.setOnClickListener { usedClick() }
            holder.itemView.setOnClickListener { usedClick() }
        } else if (isExpired) {
            // 3. Kadaluarsa
            holder.tvBadge.visibility = View.VISIBLE
            holder.tvBadge.text = "KADALUARSA"
            holder.tvBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFCDD2"))
            holder.tvBadge.setTextColor(Color.parseColor("#C62828"))

            holder.btnQr.text = "Kadaluarsa"
            holder.btnTukarDisabledStyle(context)
            holder.itemView.alpha = 0.65f

            val expiredClick = {
                MaterialAlertDialogBuilder(context)
                    .setTitle("Voucher Kadaluarsa")
                    .setMessage("Maaf, voucher '${v.nama_voucher}' dengan kode ${v.kode_kupon} sudah kadaluarsa pada tanggal ${v.masa_berlaku} dan tidak dapat digunakan lagi.")
                    .setPositiveButton("Tutup", null)
                    .show()
            }
            holder.btnQr.setOnClickListener { expiredClick() }
            holder.itemView.setOnClickListener { expiredClick() }
        } else {
            // 1. Tunjukkan QR jika belum redeem & belum kadaluarsa
            holder.tvBadge.visibility = View.GONE
            holder.btnQr.text = "Tunjukkan QR"
            holder.btnTukarActiveStyle(context)
            holder.itemView.alpha = 1.0f

            holder.btnQr.setOnClickListener { onShowQrClick(v) }
            holder.itemView.setOnClickListener { onShowQrClick(v) }
        }
    }

    private fun MyVoucherViewHolder.btnTukarDisabledStyle(context: Context) {
        btnQr.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B0BEC5"))
        btnQr.setTextColor(Color.WHITE)
    }

    private fun MyVoucherViewHolder.btnTukarActiveStyle(context: Context) {
        btnQr.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.coffee_brown))
        btnQr.setTextColor(Color.WHITE)
    }

    override fun getItemCount(): Int = voucherList.size
}
