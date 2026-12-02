package com.example.lsgarage;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lsgarage.adapters.CarAdapter;
import com.example.lsgarage.models.Car;
import com.example.lsgarage.util.Validator;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * CRUD en Firebase Cloud Firestore.
 * READ: listener en tiempo real filtrado por ownerUid. CREATE / UPDATE: diálogo validado.
 * DELETE: con confirmación. Las reglas (firestore.rules) limitan cada dueño a sus autos.
 */
public class CloudCarsActivity extends AppCompatActivity {

    private static final String COLLECTION = "autos";

    private String uid;
    private CollectionReference carsRef;
    private ListenerRegistration registration;
    private CarAdapter adapter;
    private ProgressBar progress;
    private TextView txtEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cloud_cars);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {                      // seguridad: sin sesión no hay datos
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        uid = user.getUid();
        carsRef = FirebaseFirestore.getInstance().collection(COLLECTION);

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(R.string.title_cloud);
        toolbar.setNavigationOnClickListener(v -> finish());

        progress = findViewById(R.id.progressCloud);
        txtEmpty = findViewById(R.id.txtCloudEmpty);
        txtEmpty.setText(R.string.cloud_loading);

        RecyclerView rv = findViewById(R.id.recyclerCloud);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CarAdapter(new CarAdapter.Listener() {
            @Override
            public void onClick(Car car) {
                showCarDialog(car);
            }

            @Override
            public void onLongClick(Car car) {
                confirmDelete(car);
            }
        });
        rv.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fabCloudAdd);
        fab.setOnClickListener(v -> showCarDialog(null));
    }

    @Override
    protected void onStart() {
        super.onStart();
        progress.setVisibility(View.VISIBLE);
        // READ en tiempo real: se actualiza sola al crear, editar o eliminar
        registration = carsRef.whereEqualTo("ownerUid", uid).addSnapshotListener((snap, error) -> {
            progress.setVisibility(View.GONE);
            if (error != null) {
                showError(error);
                return;
            }
            if (snap == null) return;
            List<Car> list = new ArrayList<>();
            for (DocumentSnapshot doc : snap.getDocuments()) {
                list.add(fromDoc(doc));
            }
            adapter.setItems(list);
            txtEmpty.setText(R.string.cloud_empty);
            txtEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    protected void onStop() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
        super.onStop();
    }

    // =====================================================================
    // CREATE / UPDATE
    // =====================================================================
    private void showCarDialog(Car existing) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_cloud_car, null);
        EditText ePat = view.findViewById(R.id.dlgPatente);
        EditText eMarca = view.findViewById(R.id.dlgMarca);
        EditText eModelo = view.findViewById(R.id.dlgModelo);
        EditText eGas = view.findViewById(R.id.dlgGasolina);
        CheckBox chkMotor = view.findViewById(R.id.dlgMotor);

        if (existing != null) {
            ePat.setText(existing.getPatente());
            eMarca.setText(existing.getMarca());
            eModelo.setText(existing.getModelo());
            eGas.setText(String.valueOf(existing.getGasolina()));
            chkMotor.setChecked(existing.isMotorOk());
        } else {
            chkMotor.setChecked(true);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? R.string.cloud_add_title : R.string.cloud_edit_title)
                .setView(view)
                .setPositiveButton(R.string.btn_save, null)   // se asigna abajo para no cerrar con errores
                .setNegativeButton(R.string.btn_cancel, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(v -> {
                // Validaciones
                ePat.setError(null);
                eMarca.setError(null);
                eModelo.setError(null);
                eGas.setError(null);

                String patente = Validator.normalizePlate(ePat.getText().toString());
                if (patente == null) {
                    ePat.setError(getString(R.string.err_plate));
                    return;
                }
                String marca = eMarca.getText().toString().trim();
                if (Validator.isEmpty(marca)) {
                    eMarca.setError(getString(R.string.err_required));
                    return;
                }
                String modelo = eModelo.getText().toString().trim();
                if (Validator.isEmpty(modelo)) {
                    eModelo.setError(getString(R.string.err_required));
                    return;
                }
                Integer gasolina = Validator.parsePercent(eGas.getText().toString());
                if (gasolina == null) {
                    eGas.setError(getString(R.string.err_range));
                    return;
                }

                Car data = new Car(patente, marca, modelo,
                        existing != null ? existing.getColor() : "",
                        existing != null ? existing.getTipo() : "Sedán",
                        existing != null ? existing.getCombustible() : "Gasolina",
                        existing != null ? existing.getTransmision() : "Manual",
                        gasolina, chkMotor.isChecked(),
                        existing != null ? existing.getCondicion() : 5);

                save.setEnabled(false);
                progress.setVisibility(View.VISIBLE);

                // Duplicados dentro del garage del dueño (excluye el propio documento)
                carsRef.whereEqualTo("ownerUid", uid)
                        .whereEqualTo("patente", patente)
                        .get()
                        .addOnSuccessListener(snap -> {
                            boolean duplicated = false;
                            for (DocumentSnapshot doc : snap.getDocuments()) {
                                if (existing == null || !doc.getId().equals(existing.getCloudId())) {
                                    duplicated = true;
                                }
                            }
                            if (duplicated) {
                                ePat.setError(getString(R.string.msg_duplicate_plate));
                                save.setEnabled(true);
                                progress.setVisibility(View.GONE);
                            } else {
                                writeCar(data, existing, dialog, save);
                            }
                        })
                        .addOnFailureListener(e -> {
                            save.setEnabled(true);
                            progress.setVisibility(View.GONE);
                            showError(e);
                        });
            });
        });
        dialog.show();
    }

    private void writeCar(Car data, Car existing, AlertDialog dialog, Button save) {
        Map<String, Object> map = data.toMap(uid);
        if (existing == null) {
            carsRef.add(map)
                    .addOnSuccessListener(ref -> onWriteOk(dialog))
                    .addOnFailureListener(e -> onWriteFail(e, save));
        } else {
            carsRef.document(existing.getCloudId())
                    .set(map)
                    .addOnSuccessListener(v -> onWriteOk(dialog))
                    .addOnFailureListener(e -> onWriteFail(e, save));
        }
    }

    private void onWriteOk(AlertDialog dialog) {
        progress.setVisibility(View.GONE);
        dialog.dismiss();
        Toast.makeText(this, R.string.msg_saved, Toast.LENGTH_SHORT).show();
    }

    private void onWriteFail(Exception e, Button save) {
        progress.setVisibility(View.GONE);
        save.setEnabled(true);
        showError(e);
    }

    // =====================================================================
    // DELETE (con confirmación)
    // =====================================================================
    private void confirmDelete(Car car) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(car.toString() + "\n\n" + getString(R.string.confirm_delete_msg))
                .setPositiveButton(R.string.btn_delete, (d, w) -> {
                    progress.setVisibility(View.VISIBLE);
                    carsRef.document(car.getCloudId())
                            .delete()
                            .addOnSuccessListener(v -> {
                                progress.setVisibility(View.GONE);
                                Toast.makeText(this, R.string.msg_deleted, Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e -> {
                                progress.setVisibility(View.GONE);
                                showError(e);
                            });
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    // =====================================================================
    // Utilidades
    // =====================================================================
    private Car fromDoc(DocumentSnapshot d) {
        Car c = new Car();
        c.setCloudId(d.getId());
        c.setPatente(d.getString("patente"));
        c.setMarca(d.getString("marca"));
        c.setModelo(d.getString("modelo"));
        c.setColor(d.getString("color"));
        c.setTipo(d.getString("tipo"));
        c.setCombustible(d.getString("combustible"));
        c.setTransmision(d.getString("transmision"));
        Long g = d.getLong("gasolina");
        c.setGasolina(g == null ? 0 : g.intValue());
        Boolean m = d.getBoolean("motorOk");
        c.setMotorOk(m == null || m);
        Long cond = d.getLong("condicion");
        c.setCondicion(cond == null ? 5 : cond.intValue());
        return c;
    }

    /** Mensaje claro: sin conexión, permisos de reglas u otro error de Firestore. */
    private void showError(Exception e) {
        String msg = e.getMessage() == null ? "error" : e.getMessage();
        Toast.makeText(this, getString(R.string.err_firestore, msg), Toast.LENGTH_LONG).show();
    }
}
