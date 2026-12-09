package com.example.cargo.ui.Model

import java.util.Date


//Model Car
data class Car(
    val id: Int = 0,
    val brand: String = "",
    val model: String = "",
    val range_year: String? = "",
    val color: String? = "",
    val modifications_visible: String? = "",
    val modification_status: String? = "",
    val engine: String? = "",
    val power: Int? = 0,
    val confidante: Float? = 0f,
    val image: String = "",
    val foundBy: String = "",
    val rarity: Tier = Tier.COMMON, //default
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val found_date : String? = null,
    val photoBase64: String = ""

)

enum class Tier(val xp: Int) {
    COMMON(10),
    UNCOMMON(30),
    RARE(100),
    EPIC(300),
    LEGENDARY(1000)
}

/** Same make + model = same car, even if found in different places. */
val Car.groupKey: String
    get() = brand.trim().lowercase() + "|" + model.trim().lowercase()

/** One car of the collection with every time it was found. [sightings] is newest first. */
data class CarGroup(val sightings: List<Car>) {
    val latest: Car get() = sightings.first()
    val count: Int get() = sightings.size
    /** A set is a car found 2 or more times. */
    val isSet: Boolean get() = count >= 2
}

/** Groups cars (ordered newest first) by make + model, keeping that order. */
fun List<Car>.groupByCar(): List<CarGroup> =
    groupBy { it.groupKey }.values.map { CarGroup(it) }

/** Rarity tier used for the "Raras" counter: RARE or better. */
fun Tier.isRareOrBetter() = this >= Tier.RARE

/** Rarity name shown to the user (the enum name is what's stored). */
val Tier.label: String
    get() = when (this) {
        Tier.COMMON -> "Comum"
        Tier.UNCOMMON -> "Incomum"
        Tier.RARE -> "Raro"
        Tier.EPIC -> "Épico"
        Tier.LEGENDARY -> "Lendário"
    }

/** Stored modification_status values (same as the AI returns) and their labels. */
val MODIFICATION_STATUS_VALUES = listOf("original", "modified", "heavily_modified", "N/A")
val MODIFICATION_STATUS_LABELS = listOf("Original", "Modificado", "Muito modificado", "Desconhecido")

fun modificationStatusLabel(value: String?): String =
    MODIFICATION_STATUS_LABELS.getOrElse(MODIFICATION_STATUS_VALUES.indexOf(value)) { "Desconhecido" }
