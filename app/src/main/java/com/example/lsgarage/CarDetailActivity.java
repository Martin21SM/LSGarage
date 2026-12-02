package com.example.lsgarage;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.example.lsgarage.db.DBHelper;
import com.example.lsgarage.models.Car;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Estado completo del auto: gasolina, motor y condición.
 * Acciones con Intents implícitos (compartir, llamar, mapa) y explícitos (editar, rastreo).
 */
public class CarDetailActivity extends AppCompatActivity {

    private static final String MECHANIC_PHONE = "tel:+56223456789";

    private DBHelper db;
    private long carId = -1L;
    private Car car;
    private ToneGenerator alertTone;

    private TextView txtPatente, txtMarca, txtModelo, txtColor, txtTipo,
            txtCombustible, txtTransmision, txtMotor, txtGasolinaPct,
            txtStatus, txtReasons;
    private ProgressBar progressFuel;
    private RatingBar ratingDetail;
    private ImageView imgCar;
    private Button btnOpenLocation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_car_detail);
        db = new DBHelper(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(R.string.title_car_detail);
        toolbar.setNavigationOnClickListener(v -> finish());

        txtPatente = findViewById(R.id.dtPatente);
        txtMarca = findViewById(R.id.dtMarca);
        txtModelo = findViewById(R.id.dtModelo);
        txtColor = findViewById(R.id.dtColor);
        txtTipo = findViewById(R.id.dtTipo);
        txtCombustible = findViewById(R.id.dtCombustible);
        txtTransmision = findViewById(R.id.dtTransmision);
        txtMotor = findViewById(R.id.dtMotor);
        txtGasolinaPct = findViewById(R.id.dtGasolinaPct);
        txtStatus = findViewById(R.id.dtStatus);
        txtReasons = findViewById(R.id.dtReasons);
        progressFuel = findViewById(R.id.dtProgressFuel);
        ratingDetail = findViewById(R.id.dtRating);
        imgCar = findViewById(R.id.dtImage);
        btnOpenLocation = findViewById(R.id.btnOpenLocation);

        carId = getIntent().getLongExtra(CarListActivity.EXTRA_CAR_ID, -1L);

        // ----- Explícitos -----
        findViewById(R.id.btnEdit).setOnClickListener(v -> {
            Intent i = new Intent(this, CarFormActivity.class);
            i.putExtra(CarListActivity.EXTRA_CAR_ID, carId);
            startActivity(i);
        });
        findViewById(R.id.btnTracking).setOnClickListener(v -> {
            Intent i = new Intent(this, TrackingActivity.class);
            i.putExtra(CarListActivity.EXTRA_CAR_ID, carId);
            startActivity(i);
        });
        findViewById(R.id.btnDelete).setOnClickListener(v -> confirmDelete());

        // ----- Implícitos -----
        findViewById(R.id.btnShareDetail).setOnClickListener(v -> shareStatus());
        findViewById(R.id.btnCallDetail).setOnClickListener(v ->
                startImplicit(new Intent(Intent.ACTION_DIAL, Uri.parse(MECHANIC_PHONE))));
        btnOpenLocation = findViewById(R.id.btnOpenLocation);
        btnOpenLocation.setOnClickListener(v -> openLastLocation());

        alertTone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadCar();   // refresca datos: el rastreo puede haber cambiado gasolina y posición
    }

    private void loadCar() {
        car = db.getById(carId);
        if (car == null) {
            Toast.makeText(this, R.string.msg_db_error, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        bind(car);
    }

    private void bind(Car c) {
        txtPatente.setText(c.getPatente());
        txtMarca.setText(c.getMarca());
        txtModelo.setText(c.getModelo());
        txtColor.setText(c.getColor());
        txtTipo.setText(c.getTipo());
        txtCombustible.setText(c.getCombustible());
        txtTransmision.setText(c.getTransmision());
        txtMotor.setText(c.isMotorOk() ? getString(R.string.motor_ok) : getString(R.string.status_engine));
        txtGasolinaPct.setText(c.getGasolina() + "%");
        ratingDetail.setRating(c.getCondicion());

        // Animación de la barra de gasolina (ObjectAnimator)
        ObjectAnimator anim = ObjectAnimator.ofInt(progressFuel, "progress", 0, c.getGasolina());
        anim.setDuration(900);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.start();
        int color = c.getGasolina() < 20 ? R.color.ls_red : R.color.ls_orange;
        progressFuel.setProgressTintList(ContextCompat.getColorStateList(this, color));

        // Estado general según la regla de negocio
        boolean attention = c.needsAttention();
        txtStatus.setText(attention ? R.string.status_attention : R.string.status_ok);
        txtStatus.setTextColor(ContextCompat.getColor(this, attention ? R.color.ls_red : R.color.ls_green));

        StringBuilder reasons = new StringBuilder();
        if (c.getGasolina() < 20) reasons.append("• ").append(getString(R.string.status_low_fuel)).append('\n');
        if (!c.isMotorOk()) reasons.append("• ").append(getString(R.string.status_engine)).append('\n');
        if (c.getCondicion() <= 2) reasons.append("• ").append(getString(R.string.status_poor)).append('\n');
        txtReasons.setText(reasons.toString().trim());
        txtReasons.setVisibility(attention ? View.VISIBLE : View.GONE);

        // Alerta sonora (multimedia: audio) cuando el auto requiere atención
        if (attention && alertTone != null) {
            alertTone.startTone(ToneGenerator.TONE_PROP_BEEP2, 350);
        }

        btnOpenLocation.setEnabled(c.hasLocation());
    }

    private void openLastLocation() {
        if (car == null || !car.hasLocation()) {
            Toast.makeText(this, R.string.err_no_gps, Toast.LENGTH_SHORT).show();
            return;
        }
        String geo = "geo:" + car.getLat() + "," + car.getLon()
                + "?q=" + car.getLat() + "," + car.getLon() + "(" + car.getPatente() + ")";
        startImplicit(new Intent(Intent.ACTION_VIEW, Uri.parse(geo)));
    }

    private void shareStatus() {
        if (car == null) return;
        String text = "Estado de " + car + ": gasolina " + car.getGasolina() + "%, "
                + (car.isMotorOk() ? "motor OK" : "motor con falla") + ", condición "
                + car.getCondicion() + "/5 → "
                + (car.needsAttention() ? getString(R.string.status_attention) : getString(R.string.status_ok));
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(share, getString(R.string.btn_share)));
    }

    private void startImplicit(Intent intent) {
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
        } else {
            Toast.makeText(this, R.string.err_no_app, Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(getString(R.string.confirm_delete_msg))
                .setPositiveButton(R.string.btn_delete, (d, w) -> {
                    db.delete(carId);
                    Toast.makeText(this, R.string.msg_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (alertTone != null) alertTone.release();
        db.close();
        super.onDestroy();
    }
}
