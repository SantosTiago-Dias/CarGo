package com.example.cargo.ui.activity

import android.Manifest
import android.content.Intent
import com.example.cargo.R
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Base64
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
import androidx.lifecycle.lifecycleScope
import com.android.volley.DefaultRetryPolicy
import com.android.volley.RequestQueue
import com.android.volley.Response
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.cargo.MainActivity
import com.example.cargo.ui.adapter.IdentifyCar
import com.example.cargo.ui.cloud.CloudRepository
import com.example.cargo.ui.database.CarDBHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

class CameraActivity : AppCompatActivity() {
    private var carDB = CarDBHelper(this)
    private var cloudRepository = CloudRepository()
    private lateinit var previewView: PreviewView
    private lateinit var captureButton: ImageButton
    private lateinit var closeButton: ImageButton

    private var imageCapture: ImageCapture? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK

    private val identifyCar = IdentifyCar()

    //to ask for premissons
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCamera()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_photo)

        previewView = findViewById(R.id.previewView)
        captureButton = findViewById(R.id.captureButton)
        closeButton = findViewById(R.id.closeButton)

        closeButton.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }

        captureButton.setOnClickListener { takePhoto() }

        if (hasCameraPermission()) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED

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
                Toast.makeText(this, "Could not start camera", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return

        // Saved in the app's own Pictures folder (no storage permission needed)
        val dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: filesDir
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(System.currentTimeMillis())
        val photoFile = File(dir, "IMG_$timestamp.jpg")

        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {

                    identifyCar.getDataFromCar(
                        photoFile,
                        onSuccess = { car ->
                            carDB.insertCar(car)
                            lifecycleScope.launch {
                                cloudRepository.saveCar(
                                    FirebaseAuth.getInstance().currentUser?.uid,
                                    car
                                )
                            }
                            Toast.makeText(this@CameraActivity, "Carro adicionado com sucesso", Toast.LENGTH_SHORT).show()
                            finish()
                        },
                        onError = { msg ->
                            Toast.makeText(this@CameraActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed", exception)
                    Toast.makeText(
                        this@CameraActivity, "Capture failed", Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    companion object {
        private const val TAG = "CameraActivity"
    }
}