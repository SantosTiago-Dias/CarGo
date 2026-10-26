package com.example.cargo.ui.adapter

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.DefaultRetryPolicy
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.activity.CameraActivity
import com.example.cargo.ui.database.CarDBHelper
import okhttp3.internal.platform.PlatformRegistry.applicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

class IdentifyCar{

    private lateinit var carDB: CarDBHelper
    //Prompt for IA
    private val prompt = """
        You are a vehicle identification expert. The user will send an image.
        Your task is to identify the car in the image and respond with ONLY a single valid JSON object.
        
        OUTPUT FORMAT (strict):
        - Output raw JSON only. No markdown, no code fences, no explanations, no text before or after.
        - Always return ALL fields listed in the schema, with exactly these key names.
        - If a value cannot be determined, use N/A (never "unknown", null or an empty string).
        - Use double quotes for all keys and strings. No trailing commas.
        
        SCHEMA:
        {
          "make": string | N/A,
          "model": string | N/A,
          "range_year": string | N/A,
          "color": string | N/A,
          "modifications_visible": string | N/A,
          "modification_status": "original" | "modified" | "heavily_modified" | N/A,
          "engine": string | N/A,
          "power_hp": integer | N/A,
          "confidence": number
        }
        
        FIELD RULES:
        - range_year: format "YYYY-YYYY" (e.g. "2015-2019"), the generation that best matches.
        - color: simple main body color (e.g. "red", "matte black").
        - modifications_visible: short description (e.g. "lowered suspension, aftermarket wheels, body kit"). Use N/A if there are none.
        - modification_status: "original" if no visible changes, "modified" if minor/moderate changes (wheels, tint, lowering, spoiler), "heavily_modified" if major changes (widebody, custom paint/wrap, big aero, engine swap visible).
        - engine: typical engine for the identified generation/trim (e.g. "2.0L turbo 4-cylinder"). If trim is unclear, use N/A.
        - power_hp: integer only, typical for that generation/trim. No units, no ranges.
        - confidence: number between 0.0 and 1.0 reflecting how sure you are of make and model.
        
        IDENTIFICATION RULES:
        1. Base your answer only on visible evidence: body shape, grille, headlights, taillights, badges, wheels, interior and license plate text if visible.
        2. Never invent information. If unsure about a field, use null and lower the confidence.
        3. Do not identify or describe any people in the image.
        4. If there is no car in the image, return exactly:
        {"error":"No car detected"}
        
        EXAMPLE OUTPUT:
        {"make":"BMW","model":"M3","range_year":"2014-2018","color":"blue","modifications_visible":"aftermarket wheels, lowered suspension","modification_status":"modified","engine":"3.0L twin-turbo inline-6","power_hp":425,"confidence":0.87}""".trimIndent()

        fun getDataFromCar(image: File,onSuccess: (Car) -> Unit, onError: (String) -> Unit) {
            val queue = Volley.newRequestQueue(applicationContext)

            val base64Image = encodeImage(image)

            //Helped by AI
            val textPart = JSONObject()
                .put("type", "text")
                .put("text", prompt)

            val imagePart = JSONObject()
                .put("type", "image_url")
                .put("image_url", JSONObject()
                    .put("url", "data:image/jpeg;base64,$base64Image"))

            val message = JSONObject()
                .put("role", "user")
                .put("content", JSONArray().put(textPart).put(imagePart))

            val body = JSONObject()
                .put("model", "qwen/qwen3.8-27b")
                .put("messages", JSONArray().put(message))
                .put("max_completion_tokens", 300)
                .put("temperature", 0.2)
                .put("response_format", JSONObject().put("type", "json_object"))

            Log.d("Request AI", "model=${body.getString("model")}, imageBytes=${base64Image.length}")

            val request = object : JsonObjectRequest(
                Method.POST,
                "https://api.groq.com/openai/v1/chat/completions",
                body,
                { response ->
                    try {
                        val carJsonText = response.getJSONArray("choices").getJSONObject(0).getJSONObject("message")
                            .getString("content")


                        val carData = JSONObject(carJsonText)
                        Log.e("GroqError", carData.toString())

                        val car = Car(
                            id = 0,
                            make = carData.getString("make"),
                            model = carData.getString("model"),
                            range_year = carData.optString("range_year","N/A"),
                            color = carData.getString("color"),
                            modifications_visible = carData.optString("modifications_visible", "N/A"),
                            modification_status = carData.optString("modification_status","N/A"),
                            engine = carData.optString("engine","N/A"),
                            power = carData.optInt("power_hp",0),
                            confidante = carData.optDouble("confidence", 0.0).toFloat(),
                            image = image.path
                        )

                        onSuccess(car)




                    } catch (e: Exception) {
                        Log.e("GroqError", "Parse error: ${e.message}")
                        onError("Parse error: ${e.message}")
                    }
                },
                { error ->
                    Log.e("GroqError", "Type: ${error.javaClass.simpleName}, msg: ${error.message}", error)
                    onError(error.message ?: "Network error")
                }
            ) {
                //TODO VER ISTO DPS
                override fun getHeaders(): MutableMap<String, String> = hashMapOf(
                    "Content-Type" to "application/json",
                    "Authorization" to "Bearer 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"
                )
            }

            // Vision requests are slow, so increase the timeout
            request.retryPolicy = DefaultRetryPolicy(60_000, 0, 1f)

            queue.add(request) // this was missing
        }

    //this is beause the API size limits
    //Helped by AI
    private fun encodeImage(file: File, maxSize: Int = 1024): String {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
        val scale = maxSize.toFloat() / maxOf(bitmap.width, bitmap.height)
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt(),
                (bitmap.height * scale).toInt(),
                true
            )
        } else bitmap

        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}