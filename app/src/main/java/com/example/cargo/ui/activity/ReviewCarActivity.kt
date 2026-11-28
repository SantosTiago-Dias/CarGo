package com.example.cargo.ui.activity

import com.example.cargo.ui.Model.MODIFICATION_STATUS_VALUES
import com.example.cargo.ui.Model.MODIFICATION_STATUS_LABELS
import com.example.cargo.ui.Model.label
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.cargo.R
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.adapter.XpUpdater
import com.example.cargo.ui.adapter.loadThumbnail
import com.example.cargo.ui.cloud.CloudRepository
import com.example.cargo.ui.cloud.ServerRepository
import com.example.cargo.ui.data.AuthRepository
import com.example.cargo.ui.database.CarDBHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shown after a photo is taken: the user checks the picture and the details the AI
 * guessed, fixes anything wrong and only then the car is saved.
 * Returns RESULT_OK when saved, RESULT_CANCELED when the user wants to retake the photo.
 */
class ReviewCarActivity : AppCompatActivity() {

    private val carDB by lazy { CarDBHelper(this) }

    private lateinit var car: Car
    private var latitude = 0.0
    private var longitude = 0.0

    private lateinit var brandLayout: TextInputLayout
    private lateinit var modelLayout: TextInputLayout
    private lateinit var brandInput: TextInputEditText
    private lateinit var modelInput: TextInputEditText
    private lateinit var yearInput: TextInputEditText
    private lateinit var colorInput: TextInputEditText
    private lateinit var engineInput: TextInputEditText
    private lateinit var powerInput: TextInputEditText
    private lateinit var modificationsInput: TextInputEditText
    private lateinit var statusInput: AutoCompleteTextView
    private lateinit var saveButton: MaterialButton
    private lateinit var retakeButton: MaterialButton

    private val statusValues = MODIFICATION_STATUS_VALUES
    private val statusLabels = MODIFICATION_STATUS_LABELS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_review_car)

        car = readCar(intent)
        latitude = intent.getDoubleExtra(EXTRA_LAT, 0.0)
        longitude = intent.getDoubleExtra(EXTRA_LNG, 0.0)

        brandLayout = findViewById(R.id.brandLayout)
        modelLayout = findViewById(R.id.modelLayout)
        brandInput = findViewById(R.id.brandInput)
        modelInput = findViewById(R.id.modelInput)
        yearInput = findViewById(R.id.yearInput)
        colorInput = findViewById(R.id.colorInput)
        engineInput = findViewById(R.id.engineInput)
        powerInput = findViewById(R.id.powerInput)
        modificationsInput = findViewById(R.id.modificationsInput)
        statusInput = findViewById(R.id.statusInput)
        saveButton = findViewById(R.id.saveButton)
        retakeButton = findViewById(R.id.retakeButton)

        findViewById<ImageView>(R.id.reviewImage).setImageBitmap(loadThumbnail(car.image, 1080))
        findViewById<TextView>(R.id.reviewRarity).text = car.rarity.label
        findViewById<TextView>(R.id.reviewXp).text = "+${car.rarity.xp} XP"
        findViewById<TextView>(R.id.reviewPlace).text =
            listOf(car.city, car.country).filter { !it.isNullOrBlank() && it != "N/A" }
                .joinToString(", ").ifEmpty { "Local desconhecido" }
        val confidence = ((car.confidante ?: 0f) * 100).toInt()
        findViewById<TextView>(R.id.reviewConfidence).text =
            if (confidence > 0) "Confiança da IA: $confidence%" else "A IA não reconheceu o carro, preenche os dados"

        statusInput.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, statusLabels))

        // Only fill on first creation; after rotation the views restore what the user typed
        if (savedInstanceState == null) fillForm()

        saveButton.setOnClickListener { save() }
        retakeButton.setOnClickListener { retake() }
        findViewById<android.view.View>(R.id.reviewBack).setOnClickListener { retake() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = retake()
        })
    }

    private fun String?.orBlank() = if (this == null || this == "N/A") "" else this

    private fun fillForm() {
        brandInput.setText(car.brand.orBlank())
        modelInput.setText(car.model.orBlank())
        yearInput.setText(car.range_year.orBlank())
        colorInput.setText(car.color.orBlank())
        engineInput.setText(car.engine.orBlank())
        powerInput.setText(car.power?.takeIf { it > 0 }?.toString() ?: "")
        modificationsInput.setText(car.modifications_visible.orBlank())
        val index = statusValues.indexOf(car.modification_status).takeIf { it >= 0 } ?: statusValues.lastIndex
        statusInput.setText(statusLabels[index], false)
    }

    private fun TextInputEditText.value() = text?.toString()?.trim().orEmpty()

    private fun save() {
        val brand = brandInput.value()
        val model = modelInput.value()
        brandLayout.error = if (brand.isEmpty()) "Indica a marca" else null
        modelLayout.error = if (model.isEmpty()) "Indica o modelo" else null
        if (brand.isEmpty() || model.isEmpty()) return

        val statusIndex = statusLabels.indexOf(statusInput.text.toString())
        val edited = car.copy(
            brand = brand,
            model = model,
            range_year = yearInput.value().ifEmpty { "N/A" },
            color = colorInput.value().ifEmpty { "N/A" },
            engine = engineInput.value().ifEmpty { "N/A" },
            power = powerInput.value().toIntOrNull() ?: 0,
            modifications_visible = modificationsInput.value().ifEmpty { "N/A" },
            modification_status = statusValues.getOrElse(statusIndex) { "N/A" },
            // Set here (not only in the DB insert) so the cloud copy keeps the real sighting time
            found_date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
        )

        setSaving(true)
        lifecycleScope.launch {
            // Save locally first: cloud writes can hang while offline
            val inserted = withContext(Dispatchers.IO) { carDB.insertCar(edited) }
            if (inserted == -1L) {
                setSaving(false)
                Toast.makeText(this@ReviewCarActivity, "Erro ao guardar o carro", Toast.LENGTH_SHORT).show()
                return@launch
            }

            // XP + cloud sync outlive this screen (and must not block it when offline)
            val appContext = applicationContext
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            val player = AuthRepository(appContext).getCurrentUser()
            val lat = latitude
            val lng = longitude
            backgroundScope.launch {
                try {
                    XpUpdater().updateXpOfPlayer(edited, appContext)
                } catch (e: Exception) {
                    Log.e(TAG, "XP update failed", e)
                }
                CloudRepository().saveCar(uid, edited)
                // No logged-in player = nobody to credit; don't publish an anonymous spot
                if (player != null) try {
                    ServerRepository().shareSpot(lat, lng, player, edited)
                } catch (e: Exception) {
                    Log.e(TAG, "Sharing spot failed", e)
                }
            }

            Toast.makeText(this@ReviewCarActivity, "Carro adicionado com sucesso", Toast.LENGTH_SHORT).show()
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun setSaving(saving: Boolean) {
        saveButton.isEnabled = !saving
        retakeButton.isEnabled = !saving
        saveButton.setText(if (saving) R.string.a_guardar else R.string.guardar_carro)
    }

    private fun retake() {
        if (!saveButton.isEnabled) return // saving in progress
        setResult(RESULT_CANCELED)
        finish()
    }


    companion object {
        private const val TAG = "ReviewCarActivity"
        private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        private const val EXTRA_BRAND = "brand"
        private const val EXTRA_MODEL = "model"
        private const val EXTRA_YEAR = "range_year"
        private const val EXTRA_COLOR = "color"
        private const val EXTRA_MODS = "modifications_visible"
        private const val EXTRA_STATUS = "modification_status"
        private const val EXTRA_ENGINE = "engine"
        private const val EXTRA_POWER = "power"
        private const val EXTRA_CONFIDENCE = "confidence"
        private const val EXTRA_IMAGE = "image"
        private const val EXTRA_RARITY = "rarity"
        private const val EXTRA_CITY = "city"
        private const val EXTRA_STATE = "state"
        private const val EXTRA_COUNTRY = "country"
        private const val EXTRA_LAT = "lat"
        private const val EXTRA_LNG = "lng"

        fun intent(context: Context, car: Car, lat: Double, lng: Double): Intent =
            Intent(context, ReviewCarActivity::class.java)
                .putExtra(EXTRA_BRAND, car.brand)
                .putExtra(EXTRA_MODEL, car.model)
                .putExtra(EXTRA_YEAR, car.range_year)
                .putExtra(EXTRA_COLOR, car.color)
                .putExtra(EXTRA_MODS, car.modifications_visible)
                .putExtra(EXTRA_STATUS, car.modification_status)
                .putExtra(EXTRA_ENGINE, car.engine)
                .putExtra(EXTRA_POWER, car.power ?: 0)
                .putExtra(EXTRA_CONFIDENCE, car.confidante ?: 0f)
                .putExtra(EXTRA_IMAGE, car.image)
                .putExtra(EXTRA_RARITY, car.rarity.name)
                .putExtra(EXTRA_CITY, car.city)
                .putExtra(EXTRA_STATE, car.state)
                .putExtra(EXTRA_COUNTRY, car.country)
                .putExtra(EXTRA_LAT, lat)
                .putExtra(EXTRA_LNG, lng)

        private fun readCar(intent: Intent) = Car(
            brand = intent.getStringExtra(EXTRA_BRAND).orEmpty(),
            model = intent.getStringExtra(EXTRA_MODEL).orEmpty(),
            range_year = intent.getStringExtra(EXTRA_YEAR),
            color = intent.getStringExtra(EXTRA_COLOR),
            modifications_visible = intent.getStringExtra(EXTRA_MODS),
            modification_status = intent.getStringExtra(EXTRA_STATUS),
            engine = intent.getStringExtra(EXTRA_ENGINE),
            power = intent.getIntExtra(EXTRA_POWER, 0),
            confidante = intent.getFloatExtra(EXTRA_CONFIDENCE, 0f),
            image = intent.getStringExtra(EXTRA_IMAGE).orEmpty(),
            rarity = Tier.entries.find { it.name == intent.getStringExtra(EXTRA_RARITY) } ?: Tier.COMMON,
            city = intent.getStringExtra(EXTRA_CITY),
            state = intent.getStringExtra(EXTRA_STATE),
            country = intent.getStringExtra(EXTRA_COUNTRY),
        )
    }
}
