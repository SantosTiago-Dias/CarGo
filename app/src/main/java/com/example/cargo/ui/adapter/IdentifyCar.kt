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
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.activity.CameraActivity
import com.example.cargo.ui.database.CarDBHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

class IdentifyCar{

    //Prompt for IA
    private val prompt = """
    You are a vehicle identification expert. The user will send an image.
    Your task is to identify the car in the image and respond with ONLY a single valid JSON object.

    OUTPUT FORMAT (strict):
    - Output raw JSON only. No markdown, no code fences, no explanations, no text before or after.
    - Always return ALL fields listed in the schema, with exactly these key names.
    - If a value cannot be determined, use "N/A" (never "unknown", null or an empty string). For power_hp use 0 if unknown.
    - Use double quotes for all keys and strings. No trailing commas.

    SCHEMA:
    {
      "make": string,
      "model": string,
      "range_year": string,
      "color": string,
      "modifications_visible": string,
      "modification_status": "original" | "modified" | "heavily_modified" | "N/A",
      "engine": string,
      "power_hp": integer,
      "confidence": number,
      "rarity": "COMMON" | "UNCOMMON" | "RARE" | "EPIC" | "LEGENDARY"
    }

    FIELD RULES:
    - range_year: format "YYYY-YYYY" (e.g. "2015-2019"), the generation that best matches.
    - color: simple main body color, written in European Portuguese (e.g. "vermelho", "preto mate").
    - modifications_visible: short description written in European Portuguese (e.g. "suspensão rebaixada, jantes aftermarket, body kit"). Use "N/A" if there are none.
    - modification_status: "original" if no visible changes, "modified" if minor/moderate changes (wheels, tint, lowering, spoiler), "heavily_modified" if major changes (widebody, custom paint/wrap, big aero, engine swap visible).
    - engine: typical engine for the identified generation/trim (e.g. "2.0L turbo 4-cylinder"). If trim is unclear, use "N/A".
    - power_hp: integer only, typical for that generation/trim. No units, no ranges.
    - confidence: number between 0.0 and 1.0 reflecting how sure you are of make and model.
    - rarity: how rare it is to see this car on the road, based on production numbers, price and exclusivity. Use exactly one of these values:
        COMMON: mass-market cars (Toyota Corolla, VW Golf, Renault Clio, Ford Focus, Fiat 500)
        UNCOMMON: premium or sporty mainstream cars (BMW 3 Series, Audi A4, Mazda MX-5, Golf GTI, Mini Cooper S)
        RARE: performance and luxury cars (BMW M3, Porsche 911, Audi RS models, Mercedes-AMG, Nissan GT-R, Corvette)
        EPIC: exotic supercars (Lamborghini, Ferrari, McLaren, Aston Martin, Porsche GT3 RS, Lotus Evora)
        LEGENDARY: hypercars, limited editions and classics (Bugatti, Koenigsegg, Pagani, LaFerrari, McLaren P1, Ford GT, Porsche 918, Ferrari F40)
      Always pick the rarity from the identified make and model. Do not default to COMMON unless the car is truly a mass-market model.

    IDENTIFICATION RULES:
    1. Base your answer only on visible evidence: body shape, grille, headlights, taillights, badges, wheels, interior and license plate text if visible.
    2. Never invent information. If unsure about a field, use "N/A" and lower the confidence.
    3. Do not identify or describe any people in the image.
    4. If there is no car in the image, return exactly:
    {"error":"No car detected"}

    EXAMPLE OUTPUT:
    {"make":"McLaren","model":"570S","range_year":"2015-2021","color":"orange","modifications_visible":"N/A","modification_status":"original","engine":"3.8L twin-turbo V8","power_hp":562,"confidence":0.9,"rarity":"EPIC"}
    """.trimIndent()
    fun getDataFromCar(context: Context, image: File, onSuccess: (Car) -> Unit, onError: (String) -> Unit) {
        val queue = Volley.newRequestQueue(context.applicationContext)

        val base64Image = try {
            encodeImage(image)
        } catch (e: Exception) {
            onError("Não foi possível ler a fotografia")
            return
        }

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
                    Log.d("Request AI", carData.toString())

                    // The prompt asks for {"error": "..."} when there is no car in the photo
                    if (carData.has("error")) throw NoCarException()

                    val car = Car(
                        id = 0,
                        brand = carData.getString("make"),
                        model = carData.getString("model"),
                        range_year = carData.optString("range_year","N/A"),
                        color = carData.optString("color", "N/A"),
                        modifications_visible = carData.optString("modifications_visible", "N/A"),
                        modification_status = carData.optString("modification_status","N/A"),
                        engine = carData.optString("engine","N/A"),
                        power = carData.optInt("power_hp",0),
                        confidante = carData.optDouble("confidence", 0.0).toFloat(),
                        rarity = Tier.entries.find { it.name == carData.optString("rarity").uppercase() } ?: Tier.COMMON,
                        image = image.path
                    )

                    onSuccess(car)




                } catch (e: NoCarException) {
                    onError("Nenhum carro detetado")
                } catch (e: Exception) {
                    Log.e("GroqError", "Parse error: ${e.message}")
                    onError("A resposta da IA não foi percebida, tenta outra vez")
                }
            },
            { error ->
                val status = error.networkResponse?.statusCode
                val body = error.networkResponse?.data?.let { String(it) }
                Log.e("GroqError", "Type: ${error.javaClass.simpleName}, status: $status, body: $body", error)
                // Volley's message is usually null, so explain the failure to the user
                onError(
                    when (status) {
                        null -> "Sem ligação à internet"
                        429 -> "Demasiados pedidos, tenta daqui a pouco"
                        401, 403 -> "Chave da API inválida"
                        else -> "Erro ao identificar o carro ($status)"
                    }
                )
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
        // loadThumbnail applies the EXIF rotation: camera photos are stored sideways,
        // and sending them unrotated made the AI misidentify cars
        val bitmap = loadThumbnail(file.absolutePath, maxSize)
            ?: throw IllegalStateException("Cannot decode ${file.path}")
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

private class NoCarException : Exception("No car detected")
