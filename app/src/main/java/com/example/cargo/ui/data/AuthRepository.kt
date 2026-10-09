package com.example.cargo.ui.data

import com.google.android.gms.tasks.OnCompleteListener
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

class AuthRepository {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    //To get current user, if ok return user else return null
    fun getCurrentUser (): FirebaseUser? {
        if (auth.currentUser != null)
            return auth.currentUser
        else
            return null
    }


    fun login(email: String, password: String, listener: OnCompleteListener<AuthResult>) {
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(listener)
    }

    fun register(email: String, password: String, listener: OnCompleteListener<AuthResult>) {
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(listener)
    }

    fun logout(){
        auth.signOut()
    }
}