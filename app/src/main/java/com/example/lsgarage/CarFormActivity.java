package com.example.lsgarage;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RatingBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.lsgarage.db.DBHelper;
import com.example.lsgarage.models.Car;
import com.example.lsgarage.util.Validator;

import java.util.Arrays;
import java.util.List;

/** Alta y edición de un auto en SQLite con validaciones completas. */
public class CarFormActivity extends AppCompatActivity {

    private DBHelper db;
    private long editingId = -1L;

    private EditText editPatente, editMarca, editModelo, editColor, editGasolina;
    private Spinner spinnerTipo, spinnerCombustible;
    private RadioGroup radioTransmision;
    private RadioButton rbManual, rbAutomatica;
    private CheckBox chkMotor;
    private RatingBar ratingCondicion;
    private Toolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_car_form);
        db = new DBHelper(this);

        toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        editPatente = findViewById(R.id.editPatente);
        editMarca = findViewById(R.id.editMarca);
        editModelo = findViewById(R.id.editModelo);
        editColor = findViewById(R.id.editColor);
        editGasolina = findViewById(R.id.editGasolina);
        spinnerTipo = findViewById(R.id.spinnerTipo);
        spinnerCombustible = findViewById(R.id.spinnerCombustible);
        radioTransmision = findViewById(R.id.radioTransmision);
        rbManual = findViewById(R.id.rbManual);
        rbAutomatica = findViewById(R.id.rbAutomatica);
        chkMotor = findViewById(R.id.chkMotor);
        ratingCondicion = findViewById(R.id.ratingCondicion);

        spinnerTipo.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                getResources().getStringArray(R.array.tipo_options)));
        spinnerCombustible.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                getResources().getStringArray(R.array.combustible_options)));

        editingId = getIntent().getLongExtra(CarListActivity.EXTRA_CAR_ID, -1L);
        if (editingId != -1L) {
            toolbar.setTitle(R.string.title_car_form_edit);
            loadCar(editingId);
        } else {
            toolbar.setTitle(R.string.title_car_form_new);
            chkMotor.setChecked(true);
            ratingCondicion.setRating(5f);
        }

        Button btnSave = findViewById(R.id.btnSave);
        btnSave.setOnClickListener(v -> save());
        findViewById(R.id.btnCancel).setOnClickListener(v -> finish());
    }

    private void loadCar(long id) {
        Car car = db.getById(id);
        if (car == null) {
            Toast.makeText(this, R.string.msg_db_error, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        editPatente.setText(car.getPatente());
        editMarca.setText(car.getMarca());
        editModelo.setText(car.getModelo());
        editColor.setText(car.getColor());
        editGasolina.setText(String.valueOf(car.getGasolina()));
        selectSpinner(spinnerTipo, car.getTipo(), R.array.tipo_options);
        selectSpinner(spinnerCombustible, car.getCombustible(), R.array.combustible_options);
        if ("Automática".equals(car.getTransmision())) {
            rbAutomatica.setChecked(true);
        } else {
            rbManual.setChecked(true);
        }
        chkMotor.setChecked(car.isMotorOk());
        ratingCondicion.setRating(car.getCondicion());
    }

    private void selectSpinner(Spinner spinner, String value, int arrayRes) {
        List<String> options = Arrays.asList(getResources().getStringArray(arrayRes));
        int idx = options.indexOf(value);
        if (idx >= 0) spinner.setSelection(idx);
    }

    /** Valida todos los campos y guarda (INSERT o UPDATE). */
    private void save() {
        clearErrors();

        // 1) Obligatorios y formato de patente
        String patente = Validator.normalizePlate(editPatente.getText().toString());
        if (patente == null) {
            editPatente.setError(getString(R.string.err_plate));
            editPatente.requestFocus();
            return;
        }
        String marca = editMarca.getText().toString().trim();
        if (Validator.isEmpty(marca)) {
            editMarca.setError(getString(R.string.err_required));
            return;
        }
        String modelo = editModelo.getText().toString().trim();
        if (Validator.isEmpty(modelo)) {
            editModelo.setError(getString(R.string.err_required));
            return;
        }

        // 2) Rango numérico (tipo de dato y límites)
        Integer gasolina = Validator.parsePercent(editGasolina.getText().toString());
        if (gasolina == null) {
            editGasolina.setError(getString(R.string.err_range));
            return;
        }

        // 3) Duplicados: se excluye el propio registro al editar
        if (db.plateExists(patente, editingId == -1L ? -2L : editingId)) {
            editPatente.setError(getString(R.string.msg_duplicate_plate));
            return;
        }

        Car car = new Car(
                patente,
                marca,
                modelo,
                editColor.getText().toString().trim(),
                spinnerTipo.getSelectedItem().toString(),
                spinnerCombustible.getSelectedItem().toString(),
                rbAutomatica.isChecked() ? "Automática" : "Manual",
                gasolina,
                chkMotor.isChecked(),
                Math.round(ratingCondicion.getRating()));

        boolean ok;
        if (editingId == -1L) {
            long newId = db.insert(car);
            ok = newId != -1L;
        } else {
            car.setId(editingId);
            ok = db.update(car) > 0;
        }

        if (ok) {
            Toast.makeText(this, R.string.msg_saved, Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Toast.makeText(this, R.string.msg_db_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void clearErrors() {
        editPatente.setError(null);
        editMarca.setError(null);
        editModelo.setError(null);
        editGasolina.setError(null);
    }

    @Override
    protected void onDestroy() {
        db.close();
        super.onDestroy();
    }
}
