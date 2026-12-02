package com.example.lsgarage.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.lsgarage.models.Car;

import java.util.ArrayList;
import java.util.List;

/**
 * Base de datos local SQLite con CRUD completo.
 * Los datos persisten al cerrar la app y funcionan sin Internet.
 */
public class DBHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "lsgarage.db";
    private static final int DB_VERSION = 1;

    public static final String TABLE = "autos";
    public static final String COL_ID = "_id";
    public static final String COL_PATENTE = "patente";
    public static final String COL_MARCA = "marca";
    public static final String COL_MODELO = "modelo";
    public static final String COL_COLOR = "color";
    public static final String COL_TIPO = "tipo";
    public static final String COL_COMBUSTIBLE = "combustible";
    public static final String COL_TRANSMISION = "transmision";
    public static final String COL_GASOLINA = "gasolina";
    public static final String COL_MOTOR_OK = "motor_ok";
    public static final String COL_CONDICION = "condicion";
    public static final String COL_LAT = "lat";
    public static final String COL_LON = "lon";
    public static final String COL_HAS_LOC = "has_loc";

    public DBHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_PATENTE + " TEXT NOT NULL UNIQUE, "
                + COL_MARCA + " TEXT NOT NULL, "
                + COL_MODELO + " TEXT, "
                + COL_COLOR + " TEXT, "
                + COL_TIPO + " TEXT, "
                + COL_COMBUSTIBLE + " TEXT, "
                + COL_TRANSMISION + " TEXT, "
                + COL_GASOLINA + " INTEGER NOT NULL DEFAULT 100, "
                + COL_MOTOR_OK + " INTEGER NOT NULL DEFAULT 1, "
                + COL_CONDICION + " INTEGER NOT NULL DEFAULT 5, "
                + COL_LAT + " REAL, "
                + COL_LON + " REAL, "
                + COL_HAS_LOC + " INTEGER NOT NULL DEFAULT 0)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    // ================= CREATE =================
    /** @return id insertado, o -1 si la patente ya existe / hay error. */
    public long insert(Car car) {
        return getWritableDatabase().insert(TABLE, null, toValues(car));
    }

    // ================= READ =================
    public List<Car> getAll() {
        List<Car> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE, null, null, null, null, null,
                COL_MARCA + " COLLATE NOCASE ASC")) {
            while (c.moveToNext()) {
                list.add(fromCursor(c));
            }
        }
        return list;
    }

    public Car getById(long id) {
        try (Cursor c = getReadableDatabase().query(TABLE, null,
                COL_ID + " = ?", new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    /** Verifica duplicados de patente, excluyendo el propio registro al editar. */
    public boolean plateExists(String patente, long excludeId) {
        try (Cursor c = getReadableDatabase().query(TABLE, new String[]{COL_ID},
                COL_PATENTE + " = ? AND " + COL_ID + " != ?",
                new String[]{patente, String.valueOf(excludeId)}, null, null, null)) {
            return c.moveToFirst();
        }
    }

    // ================= UPDATE =================
    public int update(Car car) {
        return getWritableDatabase().update(TABLE, toValues(car),
                COL_ID + " = ?", new String[]{String.valueOf(car.getId())});
    }

    /** Actualiza solo telemetría (GPS, gasolina, condición) desde el rastreo. */
    public void updateTelemetry(long id, int gasolina, int condicion, double lat, double lon) {
        ContentValues v = new ContentValues();
        v.put(COL_GASOLINA, gasolina);
        v.put(COL_CONDICION, condicion);
        v.put(COL_LAT, lat);
        v.put(COL_LON, lon);
        v.put(COL_HAS_LOC, 1);
        getWritableDatabase().update(TABLE, v, COL_ID + " = ?", new String[]{String.valueOf(id)});
    }

    /** Actualiza gasolina y condición (simulación o impactos), sin tocar la ubicación. */
    public void updateStatus(long id, int gasolina, int condicion) {
        ContentValues v = new ContentValues();
        v.put(COL_GASOLINA, gasolina);
        v.put(COL_CONDICION, condicion);
        getWritableDatabase().update(TABLE, v, COL_ID + " = ?", new String[]{String.valueOf(id)});
    }

    // ================= DELETE =================
    public int delete(long id) {
        return getWritableDatabase().delete(TABLE, COL_ID + " = ?", new String[]{String.valueOf(id)});
    }

    // ================= Mapeo =================
    private ContentValues toValues(Car car) {
        ContentValues v = new ContentValues();
        v.put(COL_PATENTE, car.getPatente());
        v.put(COL_MARCA, car.getMarca());
        v.put(COL_MODELO, car.getModelo());
        v.put(COL_COLOR, car.getColor());
        v.put(COL_TIPO, car.getTipo());
        v.put(COL_COMBUSTIBLE, car.getCombustible());
        v.put(COL_TRANSMISION, car.getTransmision());
        v.put(COL_GASOLINA, car.getGasolina());
        v.put(COL_MOTOR_OK, car.isMotorOk() ? 1 : 0);
        v.put(COL_CONDICION, car.getCondicion());
        return v;
    }

    private Car fromCursor(Cursor c) {
        Car car = new Car();
        car.setId(c.getLong(c.getColumnIndexOrThrow(COL_ID)));
        car.setPatente(c.getString(c.getColumnIndexOrThrow(COL_PATENTE)));
        car.setMarca(c.getString(c.getColumnIndexOrThrow(COL_MARCA)));
        car.setModelo(c.getString(c.getColumnIndexOrThrow(COL_MODELO)));
        car.setColor(c.getString(c.getColumnIndexOrThrow(COL_COLOR)));
        car.setTipo(c.getString(c.getColumnIndexOrThrow(COL_TIPO)));
        car.setCombustible(c.getString(c.getColumnIndexOrThrow(COL_COMBUSTIBLE)));
        car.setTransmision(c.getString(c.getColumnIndexOrThrow(COL_TRANSMISION)));
        car.setGasolina(c.getInt(c.getColumnIndexOrThrow(COL_GASOLINA)));
        car.setMotorOk(c.getInt(c.getColumnIndexOrThrow(COL_MOTOR_OK)) == 1);
        car.setCondicion(c.getInt(c.getColumnIndexOrThrow(COL_CONDICION)));
        car.setLat(c.getDouble(c.getColumnIndexOrThrow(COL_LAT)));
        car.setLon(c.getDouble(c.getColumnIndexOrThrow(COL_LON)));
        car.setHasLocation(c.getInt(c.getColumnIndexOrThrow(COL_HAS_LOC)) == 1);
        return car;
    }
}
