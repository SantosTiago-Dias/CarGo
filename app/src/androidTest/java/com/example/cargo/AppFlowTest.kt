package com.example.cargo

import android.app.Activity
import android.content.Context
import android.widget.AutoCompleteTextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.activity.ReviewCarActivity
import com.example.cargo.ui.adapter.IdentifyCar
import com.example.cargo.ui.database.CarDBHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db by lazy { CarDBHelper(ctx) }

    @Before
    fun clean() {
        // Never run as a real account: saving would add XP, cloud cars and map spots to it
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        db.deleteAllCars()
    }

    /** Copies a test asset photo into the app's files dir (like a captured photo). */
    private fun photo(asset: String): File {
        val out = File(ctx.filesDir, "test_${System.nanoTime()}.jpg")
        InstrumentationRegistry.getInstrumentation().context.assets.open(asset).use { input ->
            out.outputStream().use { input.copyTo(it) }
        }
        return out
    }

    // ---------- Database ----------

    @Test
    fun db_insertReadDelete() {
        val car = Car(brand = "Toyota", model = "Corolla", image = "/x.jpg", rarity = Tier.RARE)
        val id = db.insertCar(car)
        assertTrue(id > 0)
        val read = db.getCarById(id.toInt())!!
        assertEquals("Toyota", read.brand)
        assertEquals(Tier.RARE, read.rarity)
        assertEquals("N/A", read.city) // null location must not break the NOT NULL insert
        assertNotNull(read.found_date)
        assertTrue(db.existsByImage("/x.jpg"))
        assertEquals(1, db.deleteCar(id))
        assertNull(db.getCarById(id.toInt()))
    }

    // ---------- Firestore mapping (used to restore cars on login) ----------

    @Test
    fun firestore_mapsCarDocument() {
        val mapper = Class.forName("com.google.firebase.firestore.util.CustomClassMapper")
        val convert = mapper.methods.first { it.name == "convertToCustomClass" && it.parameterTypes.size == 3 }
        val doc = mapOf(
            "brand" to "BMW", "model" to "M3", "power" to 480L, "confidante" to 0.9,
            "rarity" to "RARE", "image" to "/a.jpg", "foundBy" to "uid", "city" to "Porto"
        )
        val car = convert.invoke(null, doc, Car::class.java, null) as Car
        assertEquals("M3", car.model)
        assertEquals(Tier.RARE, car.rarity)
        assertEquals(480, car.power)
    }

    // ---------- AI identification (real Groq call) ----------

    private fun identify(asset: String): Pair<Car?, String?> {
        val latch = CountDownLatch(1)
        var car: Car? = null
        var error: String? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            IdentifyCar().getDataFromCar(ctx, photo(asset),
                onSuccess = { car = it; latch.countDown() },
                onError = { error = it; latch.countDown() })
        }
        assertTrue("AI timed out", latch.await(90, TimeUnit.SECONDS))
        return car to error
    }

    @Test
    fun ai_identifiesCar() {
        var (car, error) = identify("car_test/car/corolla.jpg")
        if (error == "Demasiados pedidos, tenta daqui a pouco") {
            // Groq free tier: ~7000 input tokens/min, each photo ~3000. Wait for the window to reset.
            Thread.sleep(65_000)
            identify("car_test/car/corolla.jpg").let { car = it.first; error = it.second }
        }
        assertNull("AI error: $error", error)
        assertTrue("Got ${car?.brand} ${car?.model}", car!!.brand.contains("Toyota", ignoreCase = true))
    }

    @Test
    fun ai_rejectsPhotoWithoutCar() {
        val (car, error) = identify("car_test/no_car/sky.jpg")
        assertNull("Expected no car, got ${car?.brand} ${car?.model}", car)
        assertEquals("Nenhum carro detetado", error)
    }

    // ---------- Review screen ----------

    private fun reviewScenario(car: Car) =
        ActivityScenario.launchActivityForResult<ReviewCarActivity>(
            ReviewCarActivity.intent(ctx, car, 41.15, -8.61)
        )

    private val aiCar get() = Car(
        brand = "Toyota", model = "Corolla", range_year = "2019-2023", color = "white",
        modifications_visible = "N/A", modification_status = "original", engine = "1.8L hybrid",
        power = 122, confidante = 0.87f, image = photo("car_test/car/corolla.jpg").path,
        rarity = Tier.COMMON, city = "Porto", state = "Porto", country = "Portugal",
    )

    private fun waitForResult(scenario: ActivityScenario<ReviewCarActivity>) =
        scenario.result // blocks until the activity finishes

    @Test
    fun review_prefillsAiData() {
        reviewScenario(aiCar).use { s ->
            s.onActivity { a ->
                assertEquals("Toyota", a.findViewById<TextInputEditText>(R.id.brandInput).text.toString())
                assertEquals("Corolla", a.findViewById<TextInputEditText>(R.id.modelInput).text.toString())
                assertEquals("122", a.findViewById<TextInputEditText>(R.id.powerInput).text.toString())
                // "N/A" from the AI is shown as an empty field, not as text
                assertEquals("", a.findViewById<TextInputEditText>(R.id.modificationsInput).text.toString())
                assertEquals("Original", a.findViewById<AutoCompleteTextView>(R.id.statusInput).text.toString())
            }
        }
    }

    @Test
    fun review_requiresMakeAndModel() {
        reviewScenario(aiCar.copy(brand = "N/A", model = "N/A", confidante = 0f)).use { s ->
            s.onActivity { a ->
                assertEquals("", a.findViewById<TextInputEditText>(R.id.brandInput).text.toString())
                a.findViewById<MaterialButton>(R.id.saveButton).performClick()
                assertNotNull(a.findViewById<TextInputLayout>(R.id.brandLayout).error)
                assertNotNull(a.findViewById<TextInputLayout>(R.id.modelLayout).error)
                assertFalse(a.isFinishing)
            }
            assertTrue(db.getAllCars().isEmpty())
        }
    }

    @Test
    fun review_savesEditedDetails() {
        val s = reviewScenario(aiCar)
        s.onActivity { a ->
            a.findViewById<TextInputEditText>(R.id.modelInput).setText("Corolla GR Sport")
            a.findViewById<TextInputEditText>(R.id.powerInput).setText("196")
            a.findViewById<TextInputEditText>(R.id.modificationsInput).setText("Jantes pretas")
            a.findViewById<AutoCompleteTextView>(R.id.statusInput).setText("Modificado", false)
            a.findViewById<MaterialButton>(R.id.saveButton).performClick()
        }
        assertEquals(Activity.RESULT_OK, waitForResult(s).resultCode)
        val saved = db.getAllCars().single()
        assertEquals("Toyota", saved.brand)
        assertEquals("Corolla GR Sport", saved.model)
        assertEquals(196, saved.power)
        assertEquals("Jantes pretas", saved.modifications_visible)
        assertEquals("modified", saved.modification_status)
        assertEquals("Porto", saved.city)
        assertEquals(Tier.COMMON, saved.rarity) // rarity (XP) is not editable
    }

    /** Saves screenshots of the review screen (pulled with adb for a visual check). */
    @Test
    fun review_screenshots() {
        fun snap(name: String) {
            Thread.sleep(1500)
            val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use {
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        reviewScenario(aiCar).use { snap("review_filled") }
        reviewScenario(aiCar.copy(brand = "N/A", model = "N/A", confidante = 0f)).use { s ->
            s.onActivity { it.findViewById<MaterialButton>(R.id.saveButton).performClick() }
            snap("review_errors")
        }
    }

    @Test
    fun review_retakeSavesNothing() {
        val s = reviewScenario(aiCar)
        s.onActivity { it.findViewById<MaterialButton>(R.id.retakeButton).performClick() }
        assertEquals(Activity.RESULT_CANCELED, waitForResult(s).resultCode)
        assertTrue(db.getAllCars().isEmpty())
    }

    @Test
    fun review_backButtonActsAsRetake() {
        val s = reviewScenario(aiCar)
        s.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        assertEquals(Activity.RESULT_CANCELED, waitForResult(s).resultCode)
        assertTrue(db.getAllCars().isEmpty())
    }
}
