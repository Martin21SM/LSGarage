package com.example.lsgarage;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lsgarage.adapters.CarAdapter;
import com.example.lsgarage.db.DBHelper;
import com.example.lsgarage.models.Car;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

/** Lista de autos en SQLite: READ, acceso a CREATE/UPDATE y DELETE con confirmación. */
public class CarListActivity extends AppCompatActivity {

    public static final String EXTRA_CAR_ID = "car_id";

    private DBHelper db;
    private CarAdapter adapter;
    private TextView txtEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_car_list);

        db = new DBHelper(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(R.string.title_car_list);
        toolbar.setNavigationOnClickListener(v -> finish());

        txtEmpty = findViewById(R.id.txtEmpty);

        RecyclerView rv = findViewById(R.id.recyclerCars);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CarAdapter(new CarAdapter.Listener() {
            @Override
            public void onClick(Car car) {
                Intent i = new Intent(CarListActivity.this, CarDetailActivity.class);
                i.putExtra(EXTRA_CAR_ID, car.getId());
                startActivity(i);
            }

            @Override
            public void onLongClick(Car car) {
                confirmDelete(car);
            }
        });
        rv.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fabAdd);
        fab.setOnClickListener(v -> {
            Intent i = new Intent(this, CarFormActivity.class);
            i.putExtra(EXTRA_CAR_ID, -1L);   // -1 = alta nueva
            startActivity(i);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        List<Car> cars = db.getAll();
        adapter.setItems(cars);
        txtEmpty.setVisibility(cars.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmDelete(Car car) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(car.toString() + "\n\n" + getString(R.string.confirm_delete_msg))
                .setPositiveButton(R.string.btn_delete, (d, w) -> {
                    int rows = db.delete(car.getId());
                    if (rows > 0) {
                        Toast.makeText(this, R.string.msg_deleted, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, R.string.msg_db_error, Toast.LENGTH_SHORT).show();
                    }
                    reload();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        db.close();
        super.onDestroy();
    }
}
