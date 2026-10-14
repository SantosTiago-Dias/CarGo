package com.example.cargo.ui.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

open class DBHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(SQL_CREATE_CARS)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CARS")
        onCreate(db)
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onUpgrade(db, oldVersion, newVersion)
    }

    companion object {
        const val DATABASE_NAME = "cargo.db"
        const val DATABASE_VERSION = 2

        // Cars table
        const val TABLE_CARS = "cars"

        const val COLUMN_ID = "id"
        const val COLUMN_MAKE = "make"
        const val COLUMN_MODEL = "model"
        const val COLUMN_RANGE_YEAR = "range_year"
        const val COLUMN_COLOR = "color"
        const val COLUMN_MODIFICATIONS_VISIBLE = "modifications_visible"
        const val COLUMN_MODIFICATION_STATUS = "modification_status"
        const val COLUMN_ENGINE = "engine"
        const val COLUMN_POWER = "power"
        const val COLUMN_CONFIDANTE = "confidante"
        const val COLUMN_IMAGE = "image"

        private const val SQL_CREATE_CARS = """
    CREATE TABLE $TABLE_CARS (
        $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
        $COLUMN_MAKE TEXT NOT NULL,
        $COLUMN_MODEL TEXT NOT NULL,
        $COLUMN_RANGE_YEAR TEXT NOT NULL,
        $COLUMN_COLOR TEXT NOT NULL,
        $COLUMN_MODIFICATIONS_VISIBLE TEXT NOT NULL,
        $COLUMN_MODIFICATION_STATUS TEXT NOT NULL,
        $COLUMN_ENGINE TEXT NOT NULL,
        $COLUMN_POWER INTEGER NOT NULL,
        $COLUMN_CONFIDANTE REAL NOT NULL,
        $COLUMN_IMAGE TEXT NOT NULL
    )
"""
    }
}