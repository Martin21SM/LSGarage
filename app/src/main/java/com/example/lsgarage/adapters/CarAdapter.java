package com.example.lsgarage.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lsgarage.R;
import com.example.lsgarage.models.Car;

import java.util.ArrayList;
import java.util.List;

/** Adaptador de RecyclerView con CardView. Muestra patente, modelo, gasolina y estado. */
public class CarAdapter extends RecyclerView.Adapter<CarAdapter.VH> {

    public interface Listener {
        void onClick(Car car);
        void onLongClick(Car car);
    }

    private final List<Car> items = new ArrayList<>();
    private final Listener listener;

    public CarAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Car> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_car, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Car car = items.get(position);
        h.title.setText(car.getMarca() + " " + car.getModelo());
        h.plate.setText(car.getPatente());
        h.fuel.setProgress(car.getGasolina());
        h.fuelText.setText(car.getGasolina() + "%");

        boolean ok = !car.needsAttention();
        h.status.setText(ok ? R.string.status_ok : R.string.status_attention);
        h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(),
                ok ? R.color.ls_green : R.color.ls_red));

        h.itemView.setOnClickListener(v -> listener.onClick(car));
        h.itemView.setOnLongClickListener(v -> {
            listener.onLongClick(car);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView title, plate, status, fuelText;
        final ProgressBar fuel;

        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.itemTitle);
            plate = itemView.findViewById(R.id.itemPlate);
            status = itemView.findViewById(R.id.itemStatus);
            fuel = itemView.findViewById(R.id.itemFuel);
            fuelText = itemView.findViewById(R.id.itemFuelText);
        }
    }
}
