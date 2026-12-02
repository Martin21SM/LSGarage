package com.example.lsgarage;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.lsgarage.db.DBHelper;
import com.example.lsgarage.models.Car;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;

/**
 * Panel principal del dueño.
 * - Intents EXPLÍCITOS (navegación interna): CarListActivity, CloudCarsActivity, TrackingActivity.
 * - Intents IMPLÍCITOS (apps del sistema): ACTION_DIAL, ACTION_VIEW geo,
 *   ACTION_SEND y ACTION_SENDTO (mailto).
 */
public class MainActivity extends AppCompatActivity {

    // Datos de ejemplo: reemplazar por el número y correo reales del taller.
    private static final String MECHANIC_PHONE = "tel:+56223456789";
    private static final String GARAGE_MAIL = "mailto:taller@lsgarage.cl";
    private static final String GEO_LOS_SANTOS = "geo:34.0522,-118.2437?q=Los+Santos+Downtown";

    private DBHelper db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new DBHelper(this);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        TextView greeting = findViewById(R.id.txtGreeting);
        String name = (user != null && user.getDisplayName() != null && !user.getDisplayName().isEmpty())
                ? user.getDisplayName()
                : (user != null ? user.getEmail() : "dueño");
        greeting.setText(getString(R.string.msg_welcome, name));

        // ---- Explícitos ----
        findViewById(R.id.cardSqlite).setOnClickListener(v ->
                startActivity(new Intent(this, CarListActivity.class)));
        findViewById(R.id.cardCloud).setOnClickListener(v ->
                startActivity(new Intent(this, CloudCarsActivity.class)));
        findViewById(R.id.cardTracking).setOnClickListener(v ->
                startActivity(new Intent(this, TrackingActivity.class)));

        // ---- Implícitos ----
        Button btnCall = findViewById(R.id.btnCall);
        Button btnMaps = findViewById(R.id.btnMaps);
        Button btnShare = findViewById(R.id.btnShare);
        Button btnMail = findViewById(R.id.btnMail);

        btnCall.setOnClickListener(v -> startImplicit(new Intent(Intent.ACTION_DIAL, Uri.parse(MECHANIC_PHONE))));
        btnMaps.setOnClickListener(v -> startImplicit(new Intent(Intent.ACTION_VIEW, Uri.parse(GEO_LOS_SANTOS))));
        btnShare.setOnClickListener(v -> shareSummary());
        btnMail.setOnClickListener(v -> {
            Intent mail = new Intent(Intent.ACTION_SENDTO, Uri.parse(GARAGE_MAIL));
            mail.putExtra(Intent.EXTRA_SUBJECT, "Consulta LS Garage");
            startImplicit(mail);
        });

        // ---- Cerrar sesión ----
        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent i = new Intent(this, LoginActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        });
    }

    /** Lanza un Intent implícito solo si existe una app que lo resuelva. */
    private void startImplicit(Intent intent) {
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
        } else {
            Toast.makeText(this, R.string.err_no_app, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareSummary() {
        List<Car> cars = db.getAll();
        int attention = 0;
        for (Car c : cars) if (c.needsAttention()) attention++;

        String text = "Garage LS: " + cars.size() + " auto(s) registrados, "
                + attention + " requieren atención.";
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_SUBJECT, "Estado del garage");
        share.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(share, getString(R.string.btn_share)));
    }

    @Override
    protected void onDestroy() {
        db.close();
        super.onDestroy();
    }
}