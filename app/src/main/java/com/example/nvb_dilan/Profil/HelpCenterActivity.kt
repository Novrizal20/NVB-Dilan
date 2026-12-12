package com.example.nvb_dilan.Profil

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nvb_dilan.databinding.ActivityHelpCenterBinding
import com.example.nvb_dilan.setupToolbar

class HelpCenterActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHelpCenterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHelpCenterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar(binding.layoutToolbar.toolbar, "Pusat Bantuan & FAQ")

        binding.btnContactCS.setOnClickListener {
            try {
                val waUrl = "https://wa.me/6287856646588?text=Halo%20CS%20Member%2B%20Hub,%20saya%20butuh%20bantuan"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl))
                startActivity(intent)
            } catch (e: Exception) {
                try {
                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:087856646588"))
                    startActivity(dialIntent)
                } catch (e2: Exception) {
                    Toast.makeText(this, "Hubungi CS kami di 087856646588", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
