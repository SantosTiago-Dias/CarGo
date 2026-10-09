package com.example.cargo.ui.activity

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.R
import com.example.cargo.ui.data.AuthRepository

class RegisterActivity : AppCompatActivity() {

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var confirmPasswordInput: EditText
    private lateinit var registerBtn : Button
    private lateinit var loginBtn: TextView


    private val auth = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register)


        emailInput = findViewById(R.id.emailRegister)
        passwordInput = findViewById(R.id.passwordRegister)
        confirmPasswordInput = findViewById(R.id.confirmPasswordRegister)
        loginBtn = findViewById(R.id.btnLogin)
        registerBtn = findViewById(R.id.btnRegister)

        registerBtn.setOnClickListener { attemptRegister() }
        loginBtn.setOnClickListener { startActivity(Intent(this, LoginActivity::class.java)) }
    }

    private fun attemptRegister() {
        val email = emailInput.text.toString()
        val password = passwordInput.text.toString()
        val confirmPassword = confirmPasswordInput.text.toString()

        if (email.isEmpty())
        {
            Toast.makeText(this,"Email required",Toast.LENGTH_SHORT).show()
            return
        }
        if (password.isEmpty())
        {
            Toast.makeText(this,"password required",Toast.LENGTH_SHORT).show()
            return
        }

        if (confirmPassword.isEmpty())
        {
            Toast.makeText(this,"Confirm password required",Toast.LENGTH_SHORT).show()
            return
        }

        if (password != confirmPassword)
        {
            Toast.makeText(this,"Passwords dont mactch",Toast.LENGTH_SHORT).show()
            return
        }

        registerBtn.isEnabled = false

        auth.register(email,password){task ->
            if (task.isSuccessful)
            {
                Toast.makeText(this, "Register sucess", Toast.LENGTH_SHORT).show()
                setContentView(R.layout.activity_main);
            }
            else
            {
                Toast.makeText(this,"Register Failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
}