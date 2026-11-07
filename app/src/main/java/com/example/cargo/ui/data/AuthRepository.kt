package com.example.cargo.ui.data

import android.content.ContentValues
import android.content.Context
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.ui.Model.Player
import com.example.cargo.ui.cloud.CloudRepository
import com.example.cargo.ui.database.PlayerDBHelper
import com.google.android.gms.tasks.OnCompleteListener
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import androidx.lifecycle.lifecycleScope
import com.example.cargo.ui.database.CarDBHelper
import kotlinx.coroutines.launch


class AuthRepository(context: Context) : AppCompatActivity() {
    private val auth = FirebaseAuth.getInstance()

    private val playerDB = PlayerDBHelper(context.applicationContext)
    private val carsDB = CarDBHelper(context.applicationContext)
    private val cloudRepository = CloudRepository()
    //To get current user, if ok return user else return null
    fun getCurrentUser (): Player? {

        if (auth.currentUser != null)
        {
            val playerData = playerDB.getPlayerByEmail(auth.currentUser?.email.toString())
            return playerData
        }
        else
            return null
    }

    suspend fun updatePlayer(player: Player) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        playerDB.updatePlayer(player)
        cloudRepository.updatePlayer(player,uid)
    }

    fun login(email: String, password: String, listener: OnCompleteListener<AuthResult>) {
        val hashedPassword=PasswordHasher.hash(password,"Bw==")

        auth.signInWithEmailAndPassword(email, hashedPassword).addOnCompleteListener { task ->

            if (!task.isSuccessful) {
                listener.onComplete(task)
                return@addOnCompleteListener
            }

            val uid = task.result.user?.uid
            lifecycleScope.launch {
                try {
                    cloudRepository.getPlayer(uid)?.let { playerDB.insertPlayer(it) }

                    val localIds = carsDB.getAllCars().map { it.id }.toSet()
                    //TODO: FIX BUG
                    cloudRepository.getCars(uid).forEach { car ->
                        if (car.id !in localIds)
                        {
                            carsDB.insertCar(car)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("Login", "Failed to sync data", e)
                } finally {
                    listener.onComplete(task) // only now go to MainActivity
                }
            }
        }
    }

    fun register(username: String,email: String,password: String,listener: OnCompleteListener<AuthResult>,onError: (String) -> Unit) {
        if (playerDB.getPlayerByEmail(email) != null) {
            onError("Username or email already in use")
            return
        }

        val passwordEncrypt = PasswordHasher.hash(password,"Bw==")

        auth.createUserWithEmailAndPassword(email, passwordEncrypt)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val player = Player(id = 0, email = email, username = username, password = passwordEncrypt, level = 1, progress = 0)
                    playerDB.insertPlayer(player)
                    cloudRepository.savePlayer(auth.currentUser?.uid,player)
                }
                listener.onComplete(task)
            }

    }

    fun validateInput(username: String,email: String, password: String, confirmPassword: String): String? {
        if (username.isEmpty())
        {
            return "Username required"
        }
        if (email.isEmpty()) {
            return "Email required"
        }
        if (password.isEmpty()) {
            return "Password required"
        }
        if (confirmPassword.isEmpty()) {
            return "Confirm password required"
        }
        if (password != confirmPassword) {
            return "Passwords don't match"
        }
        return null
    }

    fun logout(){
        auth.signOut()
    }
}