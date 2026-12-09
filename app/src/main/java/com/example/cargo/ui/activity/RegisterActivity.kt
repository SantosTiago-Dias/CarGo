package com.example.cargo.ui.activity

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.MainActivity
import com.example.cargo.R
import com.example.cargo.ui.data.AuthRepository
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

class RegisterActivity : AppCompatActivity() {

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var confirmPasswordInput: EditText
    private lateinit var username: EditText
    private lateinit var registerBtn : Button
    private lateinit var loginBtn: TextView
    private lateinit var auth: AuthRepository


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register)

        auth = AuthRepository(this)

        emailInput = findViewById(R.id.emailRegister)
        passwordInput = findViewById(R.id.passwordRegister)
        confirmPasswordInput = findViewById(R.id.confirmPasswordRegister)
        username = findViewById(R.id.usernameRegister)
        loginBtn = findViewById(R.id.btnLogin)
        registerBtn = findViewById(R.id.btnRegister)


        registerBtn.setOnClickListener { attemptRegister() }
        // LoginActivity is already underneath; going back avoids stacking a new copy
        loginBtn.setOnClickListener { finish() }
    }

    private fun attemptRegister() {
        // Trimmed like in LoginActivity: keyboards often add a space after autocompleting
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        val confirmPassword = confirmPasswordInput.text.toString()
        val username = username.text.toString().trim()

        //If have some error, stop here (previously it registered anyway)
        val error = auth.validateInput(username, email, password, confirmPassword)
        if (error != null) {
            Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            return
        }

        registerBtn.isEnabled = false


        auth.register(
            username, email, password,
            listener = { task ->
                registerBtn.isEnabled = true
                if (task.isSuccessful) {
                    Toast.makeText(this, "Conta criada com sucesso", Toast.LENGTH_SHORT).show()
                    // Clear Login/Register from the back stack
                    startActivity(Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                    finish()
                } else {
                    val msg = when (task.exception) {
                        is FirebaseAuthWeakPasswordException -> "A palavra-passe precisa de pelo menos 6 caracteres"
                        is FirebaseAuthInvalidCredentialsException -> "Email inválido"
                        is FirebaseAuthUserCollisionException -> "Este email já está registado"
                        else -> task.exception?.localizedMessage ?: "Não foi possível criar a conta"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            },
            onError = { message ->
                registerBtn.isEnabled = true
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        )
    }
}