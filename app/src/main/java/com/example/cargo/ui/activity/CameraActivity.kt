package com.example.cargo.ui.activity

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.example.cargo.R
import com.example.cargo.ui.adapter.IdentifyCar
import com.example.cargo.ui.adapter.XpUpdater
import com.example.cargo.ui.cloud.CloudRepository
import com.example.cargo.ui.database.CarDBHelper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.cargo.ui.adapter.reverseGeocode
import com.example.cargo.ui.cloud.ServerRepository
import com.example.cargo.ui.data.AuthRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CameraActivity : AppCompatActivity() {

    // lazy: the Activity has no valid Context until onCreate
    private val carDB by lazy { CarDBHelper(this) }
    private val cloudRepository = CloudRepository()
    private val identifyCar = IdentifyCar()
    private val xpUpdater = XpUpdater()
    private val shareRepo = ServerRepository()

    private lateinit var previewView: PreviewView
    private lateinit var captureButton: ImageButton
    private lateinit var closeButton: ImageButton
    private lateinit var fusedClient: FusedLocationProviderClient





    private var imageCapture: ImageCapture? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK

    // Asks for camera + location together. Camera is required, location is optional.
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasCameraPermission()) {
                startCamera()
            } else {
                Toast.makeText(this, "Camera permission is required", Toast.LENGTH_LONG).show()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_photo)

        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        previewView = findViewById(R.id.previewView)
        captureButton = findViewById(R.id.captureButton)
        closeButton = findViewById(R.id.closeButton)

        // MainActivity is still underneath; starting a new one stacked duplicates
        closeButton.setOnClickListener { finish() }

        captureButton.setOnClickListener { takePhoto() }

        val missing = REQUIRED_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            startCamera()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    @android.annotation.SuppressLint("MissingPermission") // checked in hasLocationPermission()
    private fun getLocation(onResult: (Location?) -> Unit) {
        if (!hasLocationPermission()) {
            onResult(null)
            return
        }
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnCompleteListener { task ->
                onResult(if (task.isSuccessful) task.result else null)
            }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)

        providerFuture.addListener({
            val cameraProvider = providerFuture.get()

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture)
            } catch (e: Exception) {
                Log.e(TAG, "Could not start camera", e)
                Toast.makeText(this, "Could not start camera", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        captureButton.isEnabled = false

        getLocation { location ->
            capturePhoto(capture, location)
        }
    }

    private fun capturePhoto(capture: ImageCapture, location: Location?) {
        val dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: filesDir
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date())
        val photoFile = File(dir, "IMG_$timestamp.jpg")

        val metadata = ImageCapture.Metadata().apply {
            this.location = location
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile)
            .setMetadata(metadata)
            .build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {

                    identifyCar.getDataFromCar(
                        this@CameraActivity,
                        photoFile,
                        onSuccess = { car ->
                            lifecycleScope.launch {
                                if (car.model == "N/A" || car.brand == "N/A") {
                                    captureButton.isEnabled = true
                                    Toast.makeText(this@CameraActivity, "Erro ao reconhecer o carro", Toast.LENGTH_SHORT).show()
                                    return@launch
                                }

                                val place = location?.let { reverseGeocode(this@CameraActivity, it) }
                                if (place == null) {
                                    captureButton.isEnabled = true
                                    Toast.makeText(this@CameraActivity, "Erro ao aceder a localização", Toast.LENGTH_SHORT).show()
                                    return@launch
                                }

                                val carWithPlace = car.copy(
                                    city = place.city,
                                    state = place.state,
                                    country = place.country,
                                )

                                // Save locally first: cloud writes can hang while offline
                                val inserted = withContext(Dispatchers.IO) { carDB.insertCar(carWithPlace) }
                                if (inserted == -1L) {
                                    captureButton.isEnabled = true
                                    Toast.makeText(this@CameraActivity, "Erro ao guardar o carro", Toast.LENGTH_SHORT).show()
                                    return@launch
                                }

                                // XP + cloud sync outlive this screen (and must not block it when offline)
                                val appContext = applicationContext
                                val uid = FirebaseAuth.getInstance().currentUser?.uid
                                val player = AuthRepository(appContext).getCurrentUser()
                                backgroundScope.launch {
                                    try {
                                        xpUpdater.updateXpOfPlayer(car, appContext)
                                    } catch (e: Exception) {
                                        Log.e(TAG, "XP update failed", e)
                                    }
                                    cloudRepository.saveCar(uid, carWithPlace)
                                    try {
                                        shareRepo.shareSpot(place.latitude, place.longitude, player, carWithPlace)
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Sharing spot failed", e)
                                    }
                                }

                                Toast.makeText(this@CameraActivity, "Carro adicionado com sucesso", Toast.LENGTH_SHORT).show()
                                finish()
                            }
                        },
                        onError = { msg ->
                            captureButton.isEnabled = true
                            Toast.makeText(this@CameraActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    captureButton.isEnabled = true
                    Log.e(TAG, "Photo capture failed", exception)
                    Toast.makeText(this@CameraActivity, "Falha a tirar a fotografia", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    companion object {
        private const val TAG = "CameraActivity"
        private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }
}