package com.example.lsgarage.models;

import java.util.HashMap;
import java.util.Map;

/** Auto registrado por el dueño. Se guarda en SQLite (local) y/o Firestore (nube). */
public class Car {

    private long id = -1;              // _id en SQLite
    private String cloudId;            // id del documento en Firestore
    private String patente;
    private String marca;
    private String modelo;
    private String color;
    private String tipo;               // Sedán, SUV, Deportivo, Camioneta, Moto
    private String combustible;        // Gasolina, Diésel, Eléctrico
    private String transmision;        // Manual, Automática
    private int gasolina;              // 0-100 (%)
    private boolean motorOk;
    private int condicion;             // 0-5 estrellas
    private double lat;
    private double lon;
    private boolean hasLocation;

    public Car() { }

    public Car(String patente, String marca, String modelo, String color, String tipo,
               String combustible, String transmision, int gasolina, boolean motorOk, int condicion) {
        this.patente = patente;
        this.marca = marca;
        this.modelo = modelo;
        this.color = color;
        this.tipo = tipo;
        this.combustible = combustible;
        this.transmision = transmision;
        this.gasolina = gasolina;
        this.motorOk = motorOk;
        this.condicion = condicion;
    }

    /** Regla de negocio: el auto está en óptimas condiciones si tiene combustible, motor sano y buena condición. */
    public boolean needsAttention() {
        return gasolina < 20 || !motorOk || condicion <= 2;
    }

    /** Conversión a Map para guardar en Firestore. */
    public Map<String, Object> toMap(String ownerUid) {
        Map<String, Object> m = new HashMap<>();
        m.put("ownerUid", ownerUid);
        m.put("patente", patente);
        m.put("marca", marca);
        m.put("modelo", modelo);
        m.put("color", color);
        m.put("tipo", tipo);
        m.put("combustible", combustible);
        m.put("transmision", transmision);
        m.put("gasolina", gasolina);
        m.put("motorOk", motorOk);
        m.put("condicion", condicion);
        return m;
    }

    // ---------- Getters y setters ----------
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getCloudId() { return cloudId; }
    public void setCloudId(String cloudId) { this.cloudId = cloudId; }

    public String getPatente() { return patente; }
    public void setPatente(String patente) { this.patente = patente; }

    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = marca; }

    public String getModelo() { return modelo; }
    public void setModelo(String modelo) { this.modelo = modelo; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getCombustible() { return combustible; }
    public void setCombustible(String combustible) { this.combustible = combustible; }

    public String getTransmision() { return transmision; }
    public void setTransmision(String transmision) { this.transmision = transmision; }

    public int getGasolina() { return gasolina; }
    public void setGasolina(int gasolina) { this.gasolina = gasolina; }

    public boolean isMotorOk() { return motorOk; }
    public void setMotorOk(boolean motorOk) { this.motorOk = motorOk; }

    public int getCondicion() { return condicion; }
    public void setCondicion(int condicion) { this.condicion = condicion; }

    public double getLat() { return lat; }
    public void setLat(double lat) { this.lat = lat; }

    public double getLon() { return lon; }
    public void setLon(double lon) { this.lon = lon; }

    public boolean hasLocation() { return hasLocation; }
    public void setHasLocation(boolean hasLocation) { this.hasLocation = hasLocation; }

    @Override
    public String toString() {
        return (marca == null ? "" : marca) + " " + (modelo == null ? "" : modelo) + " · " + patente;
    }
}
