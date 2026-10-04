package com.example.cargo

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.databinding.ActivityMainBinding
import com.example.cargo.ui.LoginActivity
import com.example.cargo.ui.RegisterActivity
import data.AuthRepository

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val auth = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val user = auth.getCurrentUser()
        if (user == null) {
            goToLogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvUserEmail.text = "Logged in as: ${user.email}"

        binding.btnLogout.setOnClickListener {
            auth.logout()
            goToLogin()
        }
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
    }
}