package database;

import android.provider.BaseColumns;

public class CarsMaster {
    private CarsMaster () {}

    public static class Cars implements BaseColumns{
        public static final String TABLE_NAME = "cars";
        public static final String COLUMN_NAME_MODEL = "cars";
        public static final String COLUMN_NAME_BRAND = "brand";
    }
}
