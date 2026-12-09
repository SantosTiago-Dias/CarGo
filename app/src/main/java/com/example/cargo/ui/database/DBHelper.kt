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

    /**
     * Runs each step from the installed version up to DATABASE_VERSION, keeping the user's data.
     * Already inside a transaction (SQLiteOpenHelper opens one), so a failed step rolls back.
     * When you change the schema: bump DATABASE_VERSION, update the CREATE statement for fresh
     * installs and add a step here, e.g. `if (oldVersion < 5) db.execSQL("ALTER TABLE ... ADD COLUMN ...")`.
     */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 4) migrateToV4(db)
    }

    /**
     * Versions 1-3 had varying car tables (v1: only brand/model, v2: "make" instead of "brand",
     * then no tier/location/date), so rebuild the table and copy whatever columns the old one has.
     */
    private fun migrateToV4(db: SQLiteDatabase) {
        if (!tableExists(db, TABLE_PLAYERS)) db.execSQL(SQL_CREATE_PLAYERS)

        if (!tableExists(db, TABLE_CARS)) {
            db.execSQL(SQL_CREATE_CARS)
            return
        }

        val oldColumns = columnsOf(db, TABLE_CARS)
        // Missing columns get the same defaults CarDBHelper uses for null values (except the date: never invent one)
        val defaults = linkedMapOf(
            COLUMN_ID to "NULL",
            COLUMN_BRAND to "'N/A'",
            COLUMN_MODEL to "'N/A'",
            COLUMN_RANGE_YEAR to "'N/A'",
            COLUMN_COLOR to "'N/A'",
            COLUMN_MODIFICATIONS_VISIBLE to "'N/A'",
            COLUMN_MODIFICATION_STATUS to "'N/A'",
            COLUMN_ENGINE to "'N/A'",
            COLUMN_POWER to "0",
            COLUMN_CONFIDANTE to "0",
            COLUMN_IMAGE to "''",
            COLUMN_TIER to "'COMMON'",
            COLUMN_CITY to "'N/A'",
            COLUMN_STATE to "'N/A'",
            COLUMN_COUNTRY to "'N/A'",
            COLUMN_FOUND_DATE to "''", // unknown, shown as "Data desconhecida"
        )
        val selected = defaults.map { (column, default) ->
            val source = when {
                column in oldColumns -> column
                column == COLUMN_BRAND && "make" in oldColumns -> "make" // v2 name
                else -> null
            }
            if (source == null) default else "COALESCE($source, $default)"
        }

        db.execSQL("ALTER TABLE $TABLE_CARS RENAME TO ${TABLE_CARS}_old")
        db.execSQL(SQL_CREATE_CARS)
        db.execSQL(
            "INSERT INTO $TABLE_CARS (${defaults.keys.joinToString()}) " +
                "SELECT ${selected.joinToString()} FROM ${TABLE_CARS}_old"
        )
        db.execSQL("DROP TABLE ${TABLE_CARS}_old")
    }

    private fun tableExists(db: SQLiteDatabase, table: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table))
            .use { it.moveToFirst() }

    private fun columnsOf(db: SQLiteDatabase, table: String): Set<String> =
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            buildSet { while (cursor.moveToNext()) add(cursor.getString(nameIndex)) }
        }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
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