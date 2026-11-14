package com.example.cargo.ui.data

import android.content.Context
import android.util.Log
import com.example.cargo.ui.Model.Player
import com.example.cargo.ui.cloud.CloudRepository
import com.example.cargo.ui.database.CarDBHelper
import com.example.cargo.ui.database.PlayerDBHelper
import com.google.android.gms.tasks.OnCompleteListener
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class AuthRepository(context: Context) {
    private val auth = FirebaseAuth.getInstance()

    private val playerDB = PlayerDBHelper(context.applicationContext)
    private val carsDB = CarDBHelper(context.applicationContext)
    private val cloudRepository = CloudRepository()

    //To get current user, if ok return user else return null
    fun getCurrentUser(): Player? {
        val email = auth.currentUser?.email ?: return null
        return playerDB.getPlayerByEmail(email)
    }

    suspend fun updatePlayer(player: Player) {
        val uid = auth.currentUser?.uid ?: return
        withContext(Dispatchers.IO) { playerDB.updatePlayer(player) }
        cloudRepository.updatePlayer(player, uid)
    }

    fun login(email: String, password: String, listener: OnCompleteListener<AuthResult>) {
        val hashedPassword = PasswordHasher.hash(password, "Bw==")

        auth.signInWithEmailAndPassword(email, hashedPassword).addOnCompleteListener { task ->

            if (!task.isSuccessful) {
                listener.onComplete(task)
                return@addOnCompleteListener
            }

            val uid = task.result.user?.uid
            scope.launch {
                try {
                    // Player: take the cloud copy, or create a local one if the cloud has none
                    val cloudPlayer = cloudRepository.getPlayer(uid)
                    val player = cloudPlayer
                        ?: Player(email = email, username = email.substringBefore('@'), password = hashedPassword, level = 1)
                    withContext(Dispatchers.IO) { playerDB.upsertPlayer(player.copy(email = email, password = hashedPassword)) }
                    if (cloudPlayer == null) cloudRepository.savePlayer(uid, player)

                    // Cars: the photo path identifies a sighting, so use it to skip duplicates
                    val cloudCars = cloudRepository.getCars(uid)
                    withContext(Dispatchers.IO) {
                        cloudCars.forEach { car ->
                            if (!carsDB.existsByImage(car.image)) carsDB.insertCar(car)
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

    fun register(username: String, email: String, password: String, listener: OnCompleteListener<AuthResult>, onError: (String) -> Unit) {
        if (playerDB.getPlayerByEmail(email) != null) {
            onError("Username or email already in use")
            return
        }

        val passwordEncrypt = PasswordHasher.hash(password, "Bw==")

        auth.createUserWithEmailAndPassword(email, passwordEncrypt)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    listener.onComplete(task)
                    return@addOnCompleteListener
                }
                val player = Player(id = 0, email = email, username = username, password = passwordEncrypt, level = 1, progress = 0)
                playerDB.insertPlayer(player)
                // A previous user's cars must not show up in the new account's garage
                carsDB.deleteAllCars()
                scope.launch {
                    cloudRepository.savePlayer(auth.currentUser?.uid, player)
                }
                listener.onComplete(task)
            }
    }

    fun validateInput(username: String, email: String, password: String, confirmPassword: String): String? {
        if (username.isEmpty()) {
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

    fun logout() {
        auth.signOut()
        // The local garage belongs to the user who logged out; it is re-synced from the cloud on login
        carsDB.deleteAllCars()
    }

    companion object {
        // App-wide scope: login/sync work must outlive the screen that started it
        private val scope = MainScope()
    }
}
