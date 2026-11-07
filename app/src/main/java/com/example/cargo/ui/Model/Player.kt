package com.example.cargo.ui.Model

import androidx.credentials.PasswordCredential
import org.w3c.dom.Text

data class Player(
    val id : Int = 0,
    val email : String = "",
    val username : String = "",
    val password: String = "",
    var progress : Int = 0,
    var level : Int = 0,

    )