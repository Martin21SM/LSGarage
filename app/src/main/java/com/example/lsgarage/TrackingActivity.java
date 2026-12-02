package com.example.lsgarage;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.example.lsgarage.db.DBHelper;
import com.example.lsgarage.models.Car;
import com.example.lsgarage.util.GeoMapper;
import com.example.lsgarage.util.GtaMapView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Rastreo del auto sobre el mapa de Los Santos.
 *
 * - Modo GPS real: LocationManager (permisos en tiempo de ejecución). El primer fix ancla el auto en Downtown.
 * - Modo simulación: un hilo de fondo (Thread) recorre una ruta por la ciudad sin bloquear la UI.
 * - Sensor acelerómetro: detecta impactos, baja la condición del auto y suena una alerta.
 * - Gasolina: se consume según la distancia recorrida.
 * - Persistencia: un Executor guarda la telemetría en SQLite sin bloquear el hilo principal.
 */
public class TrackingActivity extends AppCompatActivity implements SensorEventListener {

    // Ruta de la simulación en unidades del mapa (vuelta por Downtown, Vinewood, Mirror Park, LSIA, Del Perro)
    private static final float[][] ROUTE = {
            {470, 460}, {440, 300}, {450, 180}, {520, 70}, {700, 380},
            {690, 520}, {640, 740}, {420, 640}, {230, 570}, {380, 470}, {470, 460}
    };
    private static final int STEPS_PER_SEGMENT = 30;
    private static final double IMPACT_THRESHOLD = 18.0;   // m/s² por encima de la gravedad
    private static final long IMPACT_COOLDOWN_MS = 3000L;
    private static final float FUEL_METERS_PER_PERCENT = 400f;
    private static final double MIN_GPS_MOVE_M = 2.0;      // filtro de ruido GPS

    private enum Mode { GPS, SIMULATION }

    private DBHelper db;
    private long carId = -1L;
    private GtaMapView map;
    private final GeoMapper geo = new GeoMapper();
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private Mode mode = Mode.SIMULATION;
    private LocationManager locationManager;
    private LocationListener gpsListener;

    private Thread simThread;
    private volatile boolean simRunning = false;
    private volatile int stepDelayMs = 80;
    private int simTick = 0;

    private volatile float fuelPct;
    private int condition;
    private double distanceMeters = 0;
    private double lastLat = Double.NaN, lastLon = Double.NaN;
    private float carX = GeoMapper.DOWNTOWN_X, carY = GeoMapper.DOWNTOWN_Y, heading = 0f;
    private int gpsTick = 0;

    private SensorManager sensorManager;
    private Sensor accelerometer;
    private long lastImpactMs = 0L;
    private boolean soundOn = true;
    private ToneGenerator tone;

    private Toolbar toolbar;
    private TextView txtMode, txtCoords, txtDistance, txtFuel, txtImpact;
    private ProgressBar progressFuel;
    private CheckBox chkSound;
    private RadioGroup radioSpeed;
    private Button btnToggleMode, btnRecalibrate;

    /** Pide permisos de ubicación en tiempo de ejecución. */
    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(),
            result -> {
                boolean granted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                        || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                if (granted) {
                    setMode(Mode.GPS);
                } else {
                    Toast.makeText(this, R.string.err_no_gps, Toast.LENGTH_LONG).show();
                    setMode(Mode.SIMULATION);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tracking);
        db = new DBHelper(this);

        // Auto seleccionado (extra explícito) o el primero registrado
        carId = getIntent().getLongExtra(CarListActivity.EXTRA_CAR_ID, -1L);
        if (carId == -1L) {
            List<Car> all = db.getAll();
            if (all.isEmpty()) {
                Toast.makeText(this, R.string.err_no_cars, Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            carId = all.get(0).getId();
        }
        Car car = db.getById(carId);
        if (car == null) {
            Toast.makeText(this, R.string.msg_db_error, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        fuelPct = car.getGasolina();
        condition = car.getCondicion();

        toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(getString(R.string.title_tracking) + " · " + car.getPatente());
        toolbar.setNavigationOnClickListener(v -> finish());

        map = findViewById(R.id.mapView);
        txtMode = findViewById(R.id.txtMode);
        txtCoords = findViewById(R.id.txtCoords);
        txtDistance = findViewById(R.id.txtDistance);
        txtFuel = findViewById(R.id.txtTrackFuel);
        txtImpact = findViewById(R.id.txtImpact);
        progressFuel = findViewById(R.id.progressTrackFuel);
        chkSound = findViewById(R.id.chkSound);
        radioSpeed = findViewById(R.id.radioSpeed);
        btnToggleMode = findViewById(R.id.btnToggleMode);
        btnRecalibrate = findViewById(R.id.btnRecalibrate);

        // Sensores y audio
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80);

        chkSound.setChecked(true);
        chkSound.setOnCheckedChangeListener((b, checked) -> soundOn = checked);

        radioSpeed.setOnCheckedChangeListener((g, id) -> {
            if (id == R.id.rbFast) stepDelayMs = 40;
            else if (id == R.id.rbSlow) stepDelayMs = 160;
            else stepDelayMs = 80;
        });

        btnToggleMode.setOnClickListener(v -> setMode(mode == Mode.GPS ? Mode.SIMULATION : Mode.GPS));
        btnRecalibrate.setOnClickListener(v -> recalibrate());

        map.setCarPosition(carX, carY, heading);
        updateUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager == null || isFinishing()) return;   // onCreate pudo terminar la Activity
        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        if (mode == Mode.GPS) startGps();
        else startSimulation();
    }

    @Override
    protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        stopGps();
        stopSimulation();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tone != null) tone.release();
        bg.shutdown();
        db.close();
        super.onDestroy();
    }

    // =====================================================================
    // Modos
    // =====================================================================
    private void setMode(Mode newMode) {
        stopGps();
        stopSimulation();
        mode = newMode;
        if (newMode == Mode.GPS) startGps();
        else startSimulation();
        updateUi();
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // =====================================================================
    // GPS real
    // =====================================================================
    @SuppressLint("MissingPermission")
    private void startGps() {
        if (!hasLocationPermission()) {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, R.string.err_no_gps, Toast.LENGTH_LONG).show();
            mode = Mode.SIMULATION;
            startSimulation();
            updateUi();
            return;
        }
        gpsListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                handleFix(location);
            }
        };
        try {
            // cada 2 s o cada 2 m: lo que ocurra primero
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 2f, gpsListener);
        } catch (SecurityException e) {
            Toast.makeText(this, R.string.err_no_gps, Toast.LENGTH_LONG).show();
            mode = Mode.SIMULATION;
            startSimulation();
            updateUi();
        }
    }

    private void stopGps() {
        if (gpsListener != null) {
            locationManager.removeUpdates(gpsListener);
            gpsListener = null;
        }
    }

    /** Procesa un fix GPS: calcula distancia real, mueve el auto y guarda la posición. */
    private void handleFix(Location loc) {
        double lat = loc.getLatitude();
        double lon = loc.getLongitude();

        if (!geo.isCalibrated()) {
            geo.calibrate(lat, lon);    // el punto inicial del usuario es Downtown
        }

        float[] p = geo.toMap(lat, lon);
        float newHeading = heading;

        if (!Double.isNaN(lastLat)) {
            double d = GeoMapper.distanceMeters(lastLat, lastLon, lat, lon);
            if (d < MIN_GPS_MOVE_M) return;            // ruido: no se mueve
            distanceMeters += d;
            consumeFuel(d);
            newHeading = loc.hasBearing() ? loc.getBearing() : headingBetween(carX, carY, p[0], p[1]);
        }
        lastLat = lat;
        lastLon = lon;

        moveCar(p[0], p[1], newHeading);

        // Persistencia en segundo plano (Executor), con la posición real
        final int g = Math.round(fuelPct);
        final int c = condition;
        bg.execute(() -> db.updateTelemetry(carId, g, c, lat, lon));
        gpsTick++;
    }

    /** Recalibra: el punto actual pasa a ser Downtown y se limpia el rastro. */
    private void recalibrate() {
        if (mode == Mode.GPS && !Double.isNaN(lastLat)) {
            geo.calibrate(lastLat, lastLon);
            map.clearTrail();
            carX = GeoMapper.DOWNTOWN_X;
            carY = GeoMapper.DOWNTOWN_Y;
            map.setCarPosition(carX, carY, heading);
            Toast.makeText(this, R.string.msg_recalibrated, Toast.LENGTH_SHORT).show();
        } else if (mode == Mode.SIMULATION) {
            map.clearTrail();
        }
        updateUi();
    }

    // =====================================================================
    // Simulación en hilo de fondo
    // =====================================================================
    private void startSimulation() {
        if (simRunning) return;
        simRunning = true;
        simThread = new Thread(() -> {
            int seg = 0;
            while (simRunning) {
                float[] a = ROUTE[seg];
                float[] b = ROUTE[seg + 1];
                float h = headingBetween(a[0], a[1], b[0], b[1]);
                for (int s = 1; s <= STEPS_PER_SEGMENT && simRunning; s++) {
                    float t = s / (float) STEPS_PER_SEGMENT;
                    final float x = a[0] + (b[0] - a[0]) * t;
                    final float y = a[1] + (b[1] - a[1]) * t;
                    final float hh = h;
                    ui.post(() -> onSimStep(x, y, hh));   // el hilo no toca la UI directamente
                    try {
                        Thread.sleep(stepDelayMs);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
                seg = (seg + 1) % (ROUTE.length - 1);
            }
        }, "sim-route-thread");
        simThread.start();
        updateUi();
    }

    private void stopSimulation() {
        simRunning = false;
        if (simThread != null) {
            simThread.interrupt();
            simThread = null;
        }
    }

    private void onSimStep(float x, float y, float h) {
        if (!simRunning) return;
        double meters = Math.hypot(x - carX, y - carY) * GeoMapper.METERS_PER_UNIT;
        distanceMeters += meters;
        consumeFuel(meters);
        moveCar(x, y, h);

        simTick++;
        if (simTick % 10 == 0) {
            final int g = Math.round(fuelPct);
            final int c = condition;
            bg.execute(() -> db.updateStatus(carId, g, c));
        }
    }

    // =====================================================================
    // Movimiento, gasolina y sensores
    // =====================================================================
    private void moveCar(float x, float y, float h) {
        carX = x;
        carY = y;
        heading = h;
        map.setCarPosition(x, y, h);
        map.addTrailPoint(x, y);
        updateUi();
    }

    private void consumeFuel(double meters) {
        fuelPct = Math.max(0f, fuelPct - (float) (meters / FUEL_METERS_PER_PERCENT));
        if (fuelPct <= 0f && mode == Mode.SIMULATION && simRunning) {
            stopSimulation();
            Toast.makeText(this, R.string.no_fuel, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float ax = event.values[0], ay = event.values[1], az = event.values[2];
        double g = Math.sqrt(ax * ax + ay * ay + az * az);
        double delta = Math.abs(g - SensorManager.GRAVITY_EARTH);
        long now = SystemClock.elapsedRealtime();
        if (delta > IMPACT_THRESHOLD && now - lastImpactMs > IMPACT_COOLDOWN_MS) {
            lastImpactMs = now;
            onImpact(delta);
        }
    }

    private void onImpact(double delta) {
        condition = Math.max(0, condition - 1);
        txtImpact.setText(getString(R.string.tracking_impact, delta));
        txtImpact.setVisibility(View.VISIBLE);
        if (soundOn && tone != null) {
            tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600);   // alerta de audio
        }
        final int g = Math.round(fuelPct);
        final int c = condition;
        bg.execute(() -> db.updateStatus(carId, g, c));
        updateUi();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    // =====================================================================
    // UI
    // =====================================================================
    private void updateUi() {
        txtMode.setText(mode == Mode.GPS ? R.string.tracking_mode_gps : R.string.tracking_mode_sim);
        btnToggleMode.setText(R.string.btn_toggle_mode);

        int pct = Math.round(fuelPct);
        progressFuel.setProgress(pct);
        txtFuel.setText(pct + "%");
        txtDistance.setText(getString(R.string.tracking_distance, distanceMeters / 1000.0));

        if (mode == Mode.GPS && !Double.isNaN(lastLat)) {
            txtCoords.setText(getString(R.string.tracking_coords, lastLat, lastLon));
        } else {
            txtCoords.setText(R.string.sim_coords);
        }
    }

    /** Direction 0° = norte, sentido horario (la pantalla tiene el eje Y hacia abajo). */
    private static float headingBetween(float x1, float y1, float x2, float y2) {
        return (float) Math.toDegrees(Math.atan2(x2 - x1, -(y2 - y1)));
    }
}
