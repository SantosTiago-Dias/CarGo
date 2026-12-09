package com.example.cargo.ui.data

import android.content.Context
import android.util.Log
import android.os.Environment
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Player
import com.example.cargo.ui.adapter.savePhotoFromBase64
import java.io.File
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
    private val photosDir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        ?: context.applicationContext.filesDir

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

    /**
     * Signs in, then restores the player and their cars from the cloud before calling [listener].
     * If the player can't be read from the cloud, the sign-in is undone and [onError] is called
     * instead: guessing a new level-1 player there would overwrite the real progress.
     */
    fun login(
        email: String,
        password: String,
        onError: (String) -> Unit = {},
        listener: OnCompleteListener<AuthResult>,
    ) {
        val hashedPassword = PasswordHasher.hash(password, com.example.cargo.BuildConfig.PASSWORD_SALT)

        auth.signInWithEmailAndPassword(email, hashedPassword).addOnCompleteListener { task ->

            if (!task.isSuccessful) {
                listener.onComplete(task)
                return@addOnCompleteListener
            }

            val uid = task.result.user?.uid
            scope.launch {
                val cloudPlayer = try {
                    cloudRepository.getPlayer(uid)
                } catch (e: Exception) {
                    Log.e("Login", "Could not read the player from the cloud", e)
                    auth.signOut()
                    onError("Não foi possível carregar os teus dados. Tenta novamente.")
                    return@launch
                }
                try {
                    // Player: take the cloud copy, or create one only if the cloud really has none
                    val player = cloudPlayer
                        ?: Player(email = email, username = email.substringBefore('@'), password = hashedPassword, level = 1)
                    withContext(Dispatchers.IO) { playerDB.upsertPlayer(player.copy(email = email, password = hashedPassword)) }
                    if (cloudPlayer == null) cloudRepository.savePlayer(uid, player)

                    // Cars: the photo path identifies a sighting, so use it to skip duplicates
                    val cloudCars = cloudRepository.getCars(uid)
                    // Oldest first: the garage orders by insert id, so the newest must be inserted last
                    cloudCars.sortedBy { it.found_date.orEmpty() }.forEach { cloudCar ->
                        // An unknown date stays unknown ("") instead of becoming "now" in CarDBHelper
                        val car = restorePhoto(cloudCar).let { it.copy(found_date = it.found_date ?: "") }
                        withContext(Dispatchers.IO) {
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

    /**
     * After a reinstall the photo file is gone: rebuild it from the copy stored in the cloud.
     * The file keeps its original name, so logging in twice doesn't duplicate the sighting.
     */
    private suspend fun restorePhoto(car: Car): Car {
        if (car.image.isNotEmpty() && File(car.image).exists()) return car
        if (car.photoBase64.isEmpty()) return car // saved before photos were synced
        val name = File(car.image).name.ifEmpty { "IMG_restored_${car.hashCode()}.jpg" }
        val file = File(photosDir, name)
        return if (savePhotoFromBase64(car.photoBase64, file)) car.copy(image = file.path) else car
    }

    fun register(username: String, email: String, password: String, listener: OnCompleteListener<AuthResult>, onError: (String) -> Unit) {
        if (playerDB.getPlayerByEmail(email) != null) {
            onError("Nome de utilizador ou email já em uso")
            return
        }

        val passwordEncrypt = PasswordHasher.hash(password, com.example.cargo.BuildConfig.PASSWORD_SALT)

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
            return "Indica o nome de utilizador"
        }
        if (email.isEmpty()) {
            return "Indica o email"
        }
        if (password.isEmpty()) {
            return "Indica a palavra-passe"
        }
        // Firebase only ever sees the long hash, so its own 6-character minimum never applies
        if (password.length < MIN_PASSWORD_LENGTH) {
            return "A palavra-passe tem de ter pelo menos $MIN_PASSWORD_LENGTH caracteres"
        }
        if (confirmPassword.isEmpty()) {
            return "Confirma a palavra-passe"
        }
        if (password != confirmPassword) {
            return "As palavras-passe não coincidem"
        }
        return null
    }

    fun logout() {
        auth.signOut()
        // The local garage belongs to the user who logged out; it is re-synced from the cloud on login
        carsDB.deleteAllCars()
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6

        // App-wide scope: login/sync work must outlive the screen that started it
        private val scope = MainScope()
    }
}
