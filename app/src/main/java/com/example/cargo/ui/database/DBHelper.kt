package com.example.cargo.ui.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

open class DBHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(SQL_CREATE_CARS)
        db.execSQL(SQL_CREATE_PLAYERS)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {

    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Only reached if the installed DB is newer than the app (dev/testing).
        // Dropping is acceptable here, but never in onUpgrade.
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CARS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PLAYERS")
        onCreate(db)
    }

    companion object {
        const val DATABASE_NAME = "cargo.db"
        const val DATABASE_VERSION = 4

        // Cars table
        const val TABLE_CARS = "cars"

        const val COLUMN_ID = "id"
        const val COLUMN_BRAND = "brand"
        const val COLUMN_MODEL = "model"
        const val COLUMN_RANGE_YEAR = "range_year"
        const val COLUMN_COLOR = "color"
        const val COLUMN_MODIFICATIONS_VISIBLE = "modifications_visible"
        const val COLUMN_MODIFICATION_STATUS = "modification_status"
        const val COLUMN_ENGINE = "engine"
        const val COLUMN_POWER = "power"
        const val COLUMN_CONFIDANTE = "confidante"
        const val COLUMN_IMAGE = "image"
        const val COLUMN_TIER = "tier"

        // Location columns
        //TODO: VER SE ISTO È PRECISO
        const val COLUMN_LATITUDE = "latitude"
        const val COLUMN_LONGITUDE = "longitude"
        const val COLUMN_FULL_ADDRESS = "full_address"
        const val COLUMN_CITY = "city"
        const val COLUMN_STATE = "state"
        const val COLUMN_COUNTRY = "country"

        const val COLUMN_FOUND_DATE = "date_found"

        private const val SQL_CREATE_CARS = """
    CREATE TABLE $TABLE_CARS (
        $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
        $COLUMN_BRAND TEXT NOT NULL,
        $COLUMN_MODEL TEXT NOT NULL,
        $COLUMN_RANGE_YEAR TEXT NOT NULL,
        $COLUMN_COLOR TEXT NOT NULL,
        $COLUMN_MODIFICATIONS_VISIBLE TEXT NOT NULL,
        $COLUMN_MODIFICATION_STATUS TEXT NOT NULL,
        $COLUMN_ENGINE TEXT NOT NULL,
        $COLUMN_POWER INTEGER NOT NULL,
        $COLUMN_CONFIDANTE REAL NOT NULL,
        $COLUMN_IMAGE TEXT NOT NULL,
        $COLUMN_TIER TEXT NOT NULL,
        $COLUMN_CITY TEXT NOT NULL,
        $COLUMN_STATE TEXT NOT NULL,
        $COLUMN_COUNTRY TEXT NOT NULL,
        $COLUMN_FOUND_DATE DATETIME NOT NULL
        )
        """

        // User table
        const val TABLE_PLAYERS = "players"
        const val COLUMN_EMAIL = "email"
        const val COLUMN_PASSWORD = "password"
        const val COLUMN_USERNAME = "username"
        const val COLUMN_PROGRESS = "PROGRESS"
        const val COLUMN_LEVEL = "LEVEL"

        private const val SQL_CREATE_PLAYERS = """
        CREATE TABLE $TABLE_PLAYERS (
            $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
            $COLUMN_EMAIL TEXT NOT NULL UNIQUE,
            $COLUMN_PASSWORD TEXT NOT NULL,
            $COLUMN_USERNAME TEXT NOT NULL,
            $COLUMN_PROGRESS INT NOT NULL DEFAULT 0,
            $COLUMN_LEVEL INT NOT NULL DEFAULT 1
        )
        """
    }
}