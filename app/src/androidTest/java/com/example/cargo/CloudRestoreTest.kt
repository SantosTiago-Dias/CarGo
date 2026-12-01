package com.example.cargo

import android.app.Activity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.activity.ReviewCarActivity
import com.example.cargo.ui.cloud.CloudRepository
import com.example.cargo.ui.data.AuthRepository
import com.example.cargo.ui.database.CarDBHelper
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Reinstall test, run by hand in three steps:
 *  1. [seed_saveCarWithPhoto]  log in and save a car (its photo goes to the cloud)
 *  2. uninstall the app (local DB + photos are deleted) and install it again
 *  3. [loginAfterReinstall_restoresPlayerAndCars]  log in again: level/XP, cars and photos must come back
 *
 * Both need: -e email <email> -e password <password>, e.g.
 *  adb shell am instrument -w -e class com.example.cargo.CloudRestoreTest#seed_saveCarWithPhoto \
 *      -e email <email> -e password <password> com.example.cargo.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class CloudRestoreTest {

    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val cloud = CloudRepository()

    private fun login(): AuthRepository {
        val email = args.getString("email")
        val password = args.getString("password")
        assumeTrue("pass -e email and -e password", email != null && password != null)
        val auth = AuthRepository(ctx)
        val latch = CountDownLatch(1)
        var ok = false
        instr.runOnMainSync { auth.login(email!!, password!!) { ok = it.isSuccessful; latch.countDown() } }
        assertTrue("Login timed out", latch.await(60, TimeUnit.SECONDS))
        assertTrue("Login failed", ok)
        return auth
    }

    private val uid get() = FirebaseAuth.getInstance().currentUser!!.uid

    @Test
    fun seed_saveCarWithPhoto() {
        login()
        val before = runBlocking { cloud.getCars(uid) }.size

        // Save through the real review screen, like a user would
        val dir = ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
        val photo = File(dir, "IMG_seed_${System.currentTimeMillis()}.jpg")
        instr.context.assets.open("car_test/car/corolla.jpg").use { i -> photo.outputStream().use { i.copyTo(it) } }
        val car = Car(
            brand = "Toyota", model = "Corolla", range_year = "2019-2023", color = "vermelho",
            modification_status = "original", engine = "1.8L híbrido", power = 122, confidante = 0.95f,
            image = photo.path, rarity = Tier.COMMON, city = "Porto", state = "Porto", country = "Portugal",
        )
        val scenario = ActivityScenario.launchActivityForResult<ReviewCarActivity>(
            ReviewCarActivity.intent(ctx, car, 41.15, -8.61)
        )
        Thread.sleep(4000) // leave the review screen visible on the emulator
        scenario.onActivity { it.findViewById<MaterialButton>(R.id.saveButton).performClick() }
        assertEquals(Activity.RESULT_OK, scenario.result.resultCode)

        // The cloud write runs in the background: wait until it lands (with its photo)
        var cloudCars = emptyList<Car>()
        for (i in 1..30) {
            cloudCars = runBlocking { cloud.getCars(uid) }
            if (cloudCars.size > before) break
            Thread.sleep(1000)
        }
        assertEquals("Car not saved to the cloud", before + 1, cloudCars.size)
        assertTrue("Photo not saved to the cloud",
            cloudCars.any { File(it.image).name == photo.name && it.photoBase64.isNotEmpty() })
        println("SEED OK: cloud cars=${cloudCars.size}")
    }

    @Test
    fun loginAfterReinstall_restoresPlayerAndCars() {
        val db = CarDBHelper(ctx)
        assertTrue("Expected a fresh install (empty garage)", db.getAllCars().isEmpty())

        val auth = login()
        val cloudPlayer = runBlocking { cloud.getPlayer(uid) }
        val cloudCars = runBlocking { cloud.getCars(uid) }

        // Player progress
        val local = auth.getCurrentUser()
        assertNotNull("Player not restored", local)
        assertNotNull("Player missing in the cloud", cloudPlayer)
        assertEquals("Level", cloudPlayer!!.level, local!!.level)
        assertEquals("XP", cloudPlayer.progress, local.progress)

        // Cars: same sightings as the cloud
        assertTrue("Account has no cars in the cloud to restore", cloudCars.isNotEmpty())
        val cars = db.getAllCars()
        assertEquals("Number of cars", cloudCars.size, cars.size)
        assertEquals(
            cloudCars.map { "${it.brand} ${it.model}" }.sorted(),
            cars.map { "${it.brand} ${it.model}" }.sorted()
        )

        // Photos: every car whose photo is in the cloud must have it back on this phone
        val withPhoto = cloudCars.filter { it.photoBase64.isNotEmpty() }.map { File(it.image).name }.toSet()
        assertTrue("No car in the account has a cloud photo (run the seed step first)", withPhoto.isNotEmpty())
        val restored = cars.filter { File(it.image).name in withPhoto }
        val missing = restored.filter { !File(it.image).exists() }
        assertEquals("Restored cars with photos", withPhoto.size, restored.size)
        assertTrue("Photos not restored: " + missing.joinToString { it.image }, missing.isEmpty())

        val legacy = cloudCars.size - withPhoto.size
        println("RESTORE OK: level=${local.level} xp=${local.progress} cars=${cars.size} " +
                "photos restored=${restored.size} old cars without cloud photo=$legacy")
    }
}
