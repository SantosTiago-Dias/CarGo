package com.example.cargo

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.databinding.ActivityMainBinding
import com.example.cargo.ui.LoginActivity
import com.example.cargo.ui.RegisterActivity
import data.AuthRepository
import database.DBHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val auth = AuthRepository()
    private val dbHelper = DBHelper(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

    }

    override fun onStart() {
        super.onStart()
        val user = auth.getCurrentUser()
        if (user == null) {
            goToLogin()
            return
        }
        binding.username.text = user.email.toString()
        dbHelper.addInfo()

    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}