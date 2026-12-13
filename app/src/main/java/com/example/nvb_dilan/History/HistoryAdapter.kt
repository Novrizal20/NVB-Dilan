package com.example.nvb_dilan.History

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.nvb_dilan.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.util.Locale

class HistoryAdapter(
    private val historyList: List<HistoryModel>
) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    class HistoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivIcon)
        val tvJudul: TextView = view.findViewById(R.id.tvJudul)
        val tvTanggal: TextView = view.findViewById(R.id.tvTanggal)
        val tvCatatan: TextView = view.findViewById(R.id.tvCatatan)
        val tvNominal: TextView = view.findViewById(R.id.tvNominal)
        val tvPoin: TextView = view.findViewById(R.id.tvPoin)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history_card, parent, false)
        return HistoryViewHolder(view)
    }

    private fun generateQrCode(content: String): Bitmap? {
        return try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, 512, 512)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val item = historyList[position]
        holder.tvJudul.text = item.judul
        holder.tvTanggal.text = item.tanggal
        holder.tvNominal.text = item.nominal
        holder.tvPoin.text = item.poinText

        if (!item.catatan.isNullOrEmpty()) {
            holder.tvCatatan.visibility = View.VISIBLE
            holder.tvCatatan.text = "Catatan: ${item.catatan}"
        } else {
            holder.tvCatatan.visibility = View.GONE
        }

        val context = holder.itemView.context
        if (item.isMasuk) {
            holder.ivIcon.setImageResource(R.drawable.ic_history)
            holder.ivIcon.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E8F5E9"))
            holder.tvPoin.setTextColor(ContextCompat.getColor(context, R.color.poin_masuk))
        } else {
            holder.ivIcon.setImageResource(R.drawable.ic_voucher)
            holder.ivIcon.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FCE4EC"))
            holder.tvPoin.setTextColor(ContextCompat.getColor(context, R.color.poin_keluar))
        }

        // Ketika item diklik
        holder.itemView.setOnClickListener {
            val isVoucherRedeem = !item.isMasuk || item.nominal.contains("Voucher", ignoreCase = true) || item.judul.contains("Penukaran", ignoreCase = true)

            if (isVoucherRedeem) {
                val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_qr_voucher, null)
                val imgQr: ImageView = dialogView.findViewById(R.id.imgVoucherQr)
                val tvCode: TextView = dialogView.findViewById(R.id.tvVoucherCode)
                val tvDetails: TextView = dialogView.findViewById(R.id.tvVoucherDetails)
                val tvTitle: TextView = dialogView.findViewById(R.id.tvVoucherTitle)

                tvTitle.text = item.judul
                tvDetails.text = "Waktu: ${item.tanggal}\nStatus: ${item.nominal} (${item.poinText})"

                val rawCatatan = item.catatan ?: ""
                val codeToEncode = if (rawCatatan.contains("KK-")) {
                    val extracted = rawCatatan.substringAfter("KK-").takeWhile { !it.isWhitespace() }
                    "KK-$extracted"
                } else {
                    "VOUCHER-${item.id}"
                }

                tvCode.text = codeToEncode

                val qrBitmap = generateQrCode(codeToEncode)
                if (qrBitmap != null) {
                    imgQr.setImageBitmap(qrBitmap)
                }

                MaterialAlertDialogBuilder(context)
                    .setView(dialogView)
                    .setPositiveButton("Tutup", null)
                    .show()
            } else {
                val detailPesan = "Aktivitas: ${item.judul}\n\n" +
                        "Waktu: ${item.tanggal}\n" +
                        "Status: ${item.nominal}\n" +
                        "Poin: ${item.poinText}\n" +
                        (if (!item.catatan.isNullOrEmpty()) "Catatan: ${item.catatan}" else "Catatan: -")

                MaterialAlertDialogBuilder(context)
                    .setTitle("Informasi Transaksi")
                    .setMessage(detailPesan)
                    .setPositiveButton("Tutup", null)
                    .show()
            }
        }
    }

    override fun getItemCount(): Int = historyList.size
}
