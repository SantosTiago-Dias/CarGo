package com.example.cargo.ui.database

import android.content.ContentValues
import android.content.Context
import com.example.cargo.ui.Model.Car

class CarDBHelper(context: Context) : DBHelper(context) {

    fun getAllCars(): List<Car> {
        val cars = mutableListOf<Car>()
        readableDatabase.query(
            TABLE_CARS, null, null, null, null, null, "$COLUMN_ID DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                cars.add(
                    Car(
                        id = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                        model = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MODEL)),
                        brand = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_BRAND))
                    )
                )
            }
        }
        return cars
    }
    fun insertCar(car: Car): Long {
        val values = ContentValues().apply {
            put(COLUMN_MODEL, car.model)
            put(COLUMN_BRAND, car.brand)
        }
        return writableDatabase.insert(TABLE_CARS, null, values)
    }



    fun updateCar(id: Long, car: Car): Int {
        val values = ContentValues().apply {
            put(COLUMN_MODEL, car.model)
            put(COLUMN_BRAND, car.brand)
        }
        return writableDatabase.update(
            TABLE_CARS, values, "$COLUMN_ID = ?", arrayOf(id.toString())
        )
    }

    fun deleteCar(id: Long): Int {
        return writableDatabase.delete(
            TABLE_CARS, "$COLUMN_ID = ?", arrayOf(id.toString())
        )
    }
}