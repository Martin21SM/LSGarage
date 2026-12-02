package com.example.lsgarage.util;

/**
 * Convierte coordenadas GPS reales (lat/lon) a coordenadas del mapa estilo Los Santos.
 * El primer fix GPS se ancla en Downtown; los siguientes se desplazan en metros reales
 * escalados a unidades del mapa (1 unidad = METERS_PER_UNIT metros).
 */
public class GeoMapper {

    public static final float WORLD = 1000f;          // tamaño del mapa en unidades
    public static final float DOWNTOWN_X = 470f;      // ancla del origen en el mapa
    public static final float DOWNTOWN_Y = 460f;
    public static final double METERS_PER_UNIT = 2.5;
    private static final double METERS_PER_DEG_LAT = 110_540.0;
    private static final double METERS_PER_DEG_LON = 111_320.0;

    private double originLat, originLon, cosLat = 1.0;
    private boolean calibrated = false;

    /** Define el punto actual del usuario como Downtown. */
    public void calibrate(double lat, double lon) {
        originLat = lat;
        originLon = lon;
        cosLat = Math.cos(Math.toRadians(lat));
        calibrated = true;
    }

    public boolean isCalibrated() {
        return calibrated;
    }

    /** @return {x, y} en unidades del mapa (y crece hacia el sur, como en pantalla). */
    public float[] toMap(double lat, double lon) {
        double dxMeters = (lon - originLon) * METERS_PER_DEG_LON * cosLat;
        double dyMeters = (lat - originLat) * METERS_PER_DEG_LAT;
        float x = (float) (DOWNTOWN_X + dxMeters / METERS_PER_UNIT);
        float y = (float) (DOWNTOWN_Y - dyMeters / METERS_PER_UNIT);
        return new float[]{clamp(x), clamp(y)};
    }

    /** Distancia Haversine en metros entre dos puntos GPS. */
    public static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double r = 6_371_000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(WORLD, v));
    }
}
