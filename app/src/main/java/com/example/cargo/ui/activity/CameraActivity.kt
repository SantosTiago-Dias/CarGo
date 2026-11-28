package com.example.cargo.ui.activity

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.View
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
import androidx.lifecycle.lifecycleScope
import com.example.cargo.R
import com.example.cargo.ui.adapter.IdentifyCar
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import com.example.cargo.ui.adapter.reverseGeocode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CameraActivity : AppCompatActivity() {

    // lazy: the Activity has no valid Context until onCreate
    private val identifyCar = IdentifyCar()

    private lateinit var previewView: PreviewView
    private lateinit var captureButton: ImageButton
    private lateinit var closeButton: ImageButton
    private lateinit var fusedClient: FusedLocationProviderClient

    private lateinit var loadingOverlay: View

    // Photo waiting for the user's review; deleted if they choose to retake it
    private var pendingPhoto: File? = null

    private val reviewLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                // Car saved from the review screen: back to the garage
                finish()
            } else {
                // Retake: discard the photo and let the user try again
                pendingPhoto?.delete()
                pendingPhoto = null
                setBusy(false)
            }
        }

    private var imageCapture: ImageCapture? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK

    // Asks for camera + location together. Camera is required, location is optional.
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasCameraPermission()) {
                startCamera()
            } else {
                Toast.makeText(this, "É preciso permissão para usar a câmara", Toast.LENGTH_LONG).show()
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
        loadingOverlay = findViewById(R.id.loadingOverlay)
        pendingPhoto = savedInstanceState?.getString(STATE_PENDING_PHOTO)?.let(::File)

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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingPhoto?.let { outState.putString(STATE_PENDING_PHOTO, it.path) }
    }

    /** Shows the "identifying" overlay and blocks the shutter while work is in progress. */
    private fun setBusy(busy: Boolean) {
        captureButton.isEnabled = !busy
        loadingOverlay.visibility = if (busy) View.VISIBLE else View.GONE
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
                Log.e(TAG, "Não foi possível abrir a câmara", e)
                Toast.makeText(this, "Não foi possível abrir a câmara", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        // Feedback right away: getting a GPS fix + saving the photo can take several seconds
        setBusy(true)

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
                                val place = location?.let { reverseGeocode(this@CameraActivity, it) }
                                if (place == null) {
                                    photoFile.delete()
                                    setBusy(false)
                                    Toast.makeText(this@CameraActivity, "Erro ao aceder a localização", Toast.LENGTH_SHORT).show()
                                    return@launch
                                }

                                val carWithPlace = car.copy(
                                    city = place.city,
                                    state = place.state,
                                    country = place.country,
                                )

                                // Nothing is saved yet: the user reviews/edits the details first.
                                // If the AI could not tell make/model, the user can type them in.
                                pendingPhoto = photoFile
                                reviewLauncher.launch(
                                    ReviewCarActivity.intent(this@CameraActivity, carWithPlace, place.latitude, place.longitude)
                                )
                            }
                        },
                        onError = { msg ->
                            photoFile.delete()
                            setBusy(false)
                            Toast.makeText(this@CameraActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    setBusy(false)
                    Log.e(TAG, "Photo capture failed", exception)
                    Toast.makeText(this@CameraActivity, "Falha a tirar a fotografia", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    companion object {
        private const val TAG = "CameraActivity"
        private const val STATE_PENDING_PHOTO = "pending_photo"
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }
}