package com.example.cargo.ui.activity

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.cargo.MainActivity
import com.example.cargo.R
import com.example.cargo.ui.data.AuthRepository
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var loginBtn: Button

    private lateinit var registerBtn : TextView

    private lateinit var auth: AuthRepository




    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState);
        auth = AuthRepository(this)
        if (auth.getCurrentUser() != null)
        {
            goToMain()
            return
        }
        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.email_input)
        passwordInput = findViewById(R.id.password_input)
        loginBtn = findViewById(R.id.btnLogin)
        registerBtn = findViewById(R.id.btnRegister)

        loginBtn.setOnClickListener {
            lifecycleScope.launch {
                attemptLogin()
            }
        }
        registerBtn.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
    }


    private suspend fun attemptLogin() {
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

        auth.login(email, password) { task ->
            if (task.isSuccessful) {
                Toast.makeText(this, "Login successful", Toast.LENGTH_SHORT).show()
                goToMain()
            } else {
                Toast.makeText(this, "Login failed", Toast.LENGTH_SHORT).show()
                loginBtn.isEnabled = true
            }
        }
    }

    private fun goToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}