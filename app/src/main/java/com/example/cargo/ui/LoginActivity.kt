package com.example.cargo.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.R
import data.AuthRepository

class LoginActivity : AppCompatActivity() {

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var loginBtn: Button

    private lateinit var registerBtn : TextView

    private val auth = AuthRepository()



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState);

        if (auth.getCurrentUser() != null)
        {
            setContentView(R.layout.activity_main)
        }
        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.email_input)
        passwordInput = findViewById(R.id.password_input)
        loginBtn = findViewById(R.id.btnLogin)
        registerBtn = findViewById(R.id.btnRegister)

        loginBtn.setOnClickListener { attemptLogin() }
        registerBtn.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
    }


    private fun attemptLogin() {
        val email = emailInput.text.toString()
        val password = passwordInput.text.toString()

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

        loginBtn.isEnabled = false

        auth.login(email,password){task ->
            if (task.isSuccessful)
            {
                Toast.makeText(this, "Login sucessfel", Toast.LENGTH_SHORT).show()
                setContentView(R.layout.activity_main);
            }
            else
            {
                Toast.makeText(this,"Login Failed", Toast.LENGTH_SHORT).show()
                loginBtn.isEnabled = true
            }
        }




    }
}