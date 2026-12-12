package com.example.nvb_dilan.Profil

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.nvb_dilan.databinding.ActivitySyaratKetentuanBinding
import com.example.nvb_dilan.setupToolbar

class SyaratKetentuanActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySyaratKetentuanBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySyaratKetentuanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar(binding.layoutToolbar.toolbar, "Syarat & Ketentuan Penggunaan")
    }
}
