package com.example.cargo.ui.activity

import com.example.cargo.ui.Model.Car
import kotlin.random.Random

private val carCatalog = mapOf(
    "Porsche" to listOf("911 GT3", "Cayman GT4", "Taycan", "918 Spyder"),
    "Nissan" to listOf("Skyline GT-R", "350Z", "Silvia S15", "GT-R R35"),
    "BMW" to listOf("M3", "M5", "Z4", "i8"),
    "Ferrari" to listOf("F40", "488 GTB", "Testarossa", "Enzo"),
    "Toyota" to listOf("Supra", "AE86", "GR Yaris", "Celica"),
    "Audi" to listOf("R8", "RS6", "TT RS", "Quattro"),
    "Mazda" to listOf("RX-7", "MX-5", "RX-8")
)

fun randomCar(): Car {
    val brand = carCatalog.keys.random()
    val model = carCatalog.getValue(brand).random()
    return Car(
        id = Random.nextInt(1, 100_000),
        brand = brand,
        model = model
    )
}