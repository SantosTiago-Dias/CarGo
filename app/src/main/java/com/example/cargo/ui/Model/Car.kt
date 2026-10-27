package com.example.cargo.ui.Model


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
    val foundBy: String = ""
)