package database;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DBHelper extends SQLiteOpenHelper {
    public static final String DATABASE_NAME = "CarsGO.db";

    public  DBHelper(Context context) {
        super(context,DATABASE_NAME,null,1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {

        String SQL_CREATE_ENTRIES = "Create Table "+ CarsMaster.Cars.TABLE_NAME +" ("
                +CarsMaster.Cars._ID + "INTEGER PRIMARY KEY,"+
                CarsMaster.Cars.COLUMN_NAME_MODEL+ " Text,"+
                CarsMaster.Cars.COLUMN_NAME_BRAND+ " Text )";

        db.execSQL(SQL_CREATE_ENTRIES);


    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {

    }


    public void addInfo()
    {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(CarsMaster.Cars.COLUMN_NAME_BRAND,"VW");
        values.put(CarsMaster.Cars.COLUMN_NAME_MODEL,"Golf");

        long newRowId = db.insert(CarsMaster.Cars.TABLE_NAME,null,values);
    }
}
