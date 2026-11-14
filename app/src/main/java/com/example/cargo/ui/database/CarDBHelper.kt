package com.example.cargo.ui.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Tier
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CarDBHelper(context: Context) : DBHelper(context) {

    fun getAllCars(): List<Car> {
        val cars = mutableListOf<Car>()
        readableDatabase.query(
            TABLE_CARS, null, null, null, null, null, "$COLUMN_ID DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                cars.add(cursor.toCar())
            }
        }
        return cars
    }

    fun getCarById(carId: Int): Car? {
        readableDatabase.query(
            TABLE_CARS, null, "$COLUMN_ID = ?", arrayOf(carId.toString()), null, null, null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toCar() else null
        }
    }

    fun insertCar(car: Car): Long {
        return writableDatabase.insert(TABLE_CARS, null, car.toContentValues())
    }

    /** True if a car with this photo is already stored (photos are unique per sighting). */
    fun existsByImage(image: String): Boolean =
        readableDatabase.query(
            TABLE_CARS, arrayOf(COLUMN_ID), "$COLUMN_IMAGE = ?", arrayOf(image), null, null, null
        ).use { it.moveToFirst() }

    fun deleteAllCars(): Int = writableDatabase.delete(TABLE_CARS, null, null)

    fun deleteCar(id: Long): Int {
        return writableDatabase.delete(
            TABLE_CARS, "$COLUMN_ID = ?", arrayOf(id.toString())
        )
    }

    // Maps a Car to the column/value pairs used by insert and update
    private fun Car.toContentValues(): ContentValues = ContentValues().apply {
        put(COLUMN_BRAND, brand)
        put(COLUMN_MODEL, model)
        put(COLUMN_RANGE_YEAR, range_year ?: "N/A")
        put(COLUMN_COLOR, color ?: "N/A")
        put(COLUMN_MODIFICATIONS_VISIBLE, modifications_visible ?: "N/A")
        put(COLUMN_MODIFICATION_STATUS, modification_status ?: "N/A")
        put(COLUMN_ENGINE, engine ?: "N/A")
        put(COLUMN_POWER, power ?: 0)
        put(COLUMN_CONFIDANTE, confidante ?: 0f)
        put(COLUMN_IMAGE, image)
        put(COLUMN_FOUND_DATE, found_date ?: SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()))
        put(COLUMN_TIER, rarity.name)
        // Location (null values are stored as SQL NULL)
        // Columns are NOT NULL, so a failed geocode must not make the insert fail
        put(COLUMN_CITY, city ?: "N/A")
        put(COLUMN_STATE, state ?: "N/A")
        put(COLUMN_COUNTRY, country ?: "N/A")
    }

    // Maps the current cursor row to a Car
    private fun Cursor.toCar(): Car = Car(
        id = getInt(getColumnIndexOrThrow(COLUMN_ID)),
        brand = getString(getColumnIndexOrThrow(COLUMN_BRAND)),
        model = getString(getColumnIndexOrThrow(COLUMN_MODEL)),
        range_year = getString(getColumnIndexOrThrow(COLUMN_RANGE_YEAR)),
        color = getString(getColumnIndexOrThrow(COLUMN_COLOR)),
        modifications_visible = getString(getColumnIndexOrThrow(COLUMN_MODIFICATIONS_VISIBLE)),
        modification_status = getString(getColumnIndexOrThrow(COLUMN_MODIFICATION_STATUS)),
        engine = getString(getColumnIndexOrThrow(COLUMN_ENGINE)),
        power = getInt(getColumnIndexOrThrow(COLUMN_POWER)),
        confidante = getFloat(getColumnIndexOrThrow(COLUMN_CONFIDANTE)),
        image = getString(getColumnIndexOrThrow(COLUMN_IMAGE)),
        rarity = Tier.valueOf( getString(getColumnIndexOrThrow(COLUMN_TIER))),
        city = getString(getColumnIndexOrThrow(COLUMN_CITY)),
        state = getString(getColumnIndexOrThrow(COLUMN_STATE)),
        country = getString(getColumnIndexOrThrow(COLUMN_COUNTRY)),
        found_date = getString(getColumnIndexOrThrow(COLUMN_FOUND_DATE)),
    )

}