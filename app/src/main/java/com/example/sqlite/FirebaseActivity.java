package com.example.sqlite;

import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Formulario que envía movimientos de bodega a Firebase Realtime Database (botón "Enviar a Firebase")
 * y lista los datos almacenados en la nube (botón "Cargar datos").
 * Los productos del Spinner vienen de la base de datos local SQLite de la app.
 */
public class FirebaseActivity extends AppCompatActivity {

    private Spinner spProducto;
    private MaterialButtonToggleGroup toggleTipo;
    private TextInputEditText etCantidad, etResponsable, etObservacion;
    private MaterialButton btnEnviar, btnCargar;
    private TextView tvEstado, tvTituloLista, tvVacio;
    private ListView lstFirebase;

    private final List<Producto> productos = new ArrayList<>();
    private final List<MovimientoNube> registros = new ArrayList<>();
    private MovimientoAdapter adapter;

    private DatabaseReference refMovimientos;
    private DatabaseReference refConexion;
    private ValueEventListener listenerConexion;
    private boolean conectado = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_firebase);

        spProducto = findViewById(R.id.spProductoFirebase);
        toggleTipo = findViewById(R.id.toggleTipoFirebase);
        etCantidad = findViewById(R.id.etCantidadFirebase);
        etResponsable = findViewById(R.id.etResponsableFirebase);
        etObservacion = findViewById(R.id.etObservacionFirebase);
        btnEnviar = findViewById(R.id.btnEnviarFirebase);
        btnCargar = findViewById(R.id.btnCargarFirebase);
        tvEstado = findViewById(R.id.tvEstadoFirebase);
        tvTituloLista = findViewById(R.id.tvTituloListaFirebase);
        tvVacio = findViewById(R.id.tvVacioFirebase);
        lstFirebase = findViewById(R.id.lstFirebase);

        findViewById(R.id.btnVolverFirebase).setOnClickListener(v -> finish());

        // Responsable por defecto: usuario con sesión iniciada
        SessionManager session = new SessionManager(this);
        etResponsable.setText(session.getUserDetails().get(SessionManager.KEY_FULL_NAME));

        cargarProductosLocales();

        adapter = new MovimientoAdapter();
        lstFirebase.setAdapter(adapter);
        mostrarLista(false);

        // Referencias a la base de datos externa
        refMovimientos = FirebaseHelper.refMovimientos();
        refConexion = FirebaseHelper.refEstadoConexion();

        btnEnviar.setOnClickListener(v -> enviarAFirebase());
        btnCargar.setOnClickListener(v -> cargarDesdeFirebase());
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Indicador en vivo del estado de conexión con Firebase
        final String destino = FirebaseHelper.usaEmulador()
                ? "Emulador local (" + FirebaseHelper.getProjectId() + ")"
                : FirebaseHelper.getProjectId();
        listenerConexion = refConexion.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                conectado = Boolean.TRUE.equals(snapshot.getValue(Boolean.class));
                tvEstado.setText(conectado
                        ? "● Conectado a Firebase: " + destino
                        : "○ Sin conexión con Firebase (" + destino + ")");
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvEstado.setText("○ Error de conexión: " + error.getMessage());
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listenerConexion != null) {
            refConexion.removeEventListener(listenerConexion);
        }
    }

    private void cargarProductosLocales() {
        productos.clear();
        productos.addAll(new DBHelper(this).obtenerProductosActivos());

        List<String> nombres = new ArrayList<>();
        for (Producto p : productos) {
            nombres.add(p.getSkuCodigo() + " - " + p.getNombre());
        }
        if (nombres.isEmpty()) {
            nombres.add("No hay productos registrados");
        }
        ArrayAdapter<String> spAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, nombres);
        spAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spProducto.setAdapter(spAdapter);
    }

    /** Valida el formulario y guarda un nuevo nodo en Firebase con push(). */
    private void enviarAFirebase() {
        if (productos.isEmpty()) {
            Toast.makeText(this, "Primero registre productos en el inventario", Toast.LENGTH_SHORT).show();
            return;
        }

        String cantidadTxt = texto(etCantidad);
        String responsable = texto(etResponsable);
        String observacion = texto(etObservacion);

        int cantidad;
        try {
            cantidad = Integer.parseInt(cantidadTxt);
        } catch (NumberFormatException e) {
            cantidad = 0;
        }
        if (cantidad <= 0) {
            etCantidad.setError("Ingrese una cantidad mayor a 0");
            etCantidad.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(responsable)) {
            etResponsable.setError("Ingrese el responsable");
            etResponsable.requestFocus();
            return;
        }

        Producto producto = productos.get(spProducto.getSelectedItemPosition());
        String tipo = toggleTipo.getCheckedButtonId() == R.id.btnTipoSalida ? "SALIDA" : "ENTRADA";
        long ahora = System.currentTimeMillis();
        String fecha = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(ahora));

        MovimientoNube movimiento = new MovimientoNube(producto.getSkuCodigo(), producto.getNombre(),
                tipo, cantidad, responsable, observacion, fecha, ahora);

        // push() genera una clave única ordenada cronológicamente
        DatabaseReference nuevo = refMovimientos.push();
        movimiento.setId(nuevo.getKey());

        final boolean enLinea = conectado;
        if (!enLinea) {
            // Firebase guarda la escritura en cola y la sincroniza automáticamente al reconectar
            Toast.makeText(this, "Sin conexión: el registro se enviará al recuperar la conexión",
                    Toast.LENGTH_LONG).show();
            etCantidad.setText("");
            etObservacion.setText("");
        } else {
            btnEnviar.setEnabled(false);
            btnEnviar.setText("Enviando…");
        }
        nuevo.setValue(movimiento)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Datos enviados a Firebase correctamente", Toast.LENGTH_SHORT).show();
                    if (enLinea) {
                        etCantidad.setText("");
                        etObservacion.setText("");
                    }
                    restaurarBotonEnviar();
                    // Si la lista ya estaba visible, se refresca automáticamente
                    if (lstFirebase.getVisibility() == View.VISIBLE) {
                        cargarDesdeFirebase();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error al enviar: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    restaurarBotonEnviar();
                });
    }

    /** Lee una vez todos los registros del nodo y los muestra en la lista (más recientes primero). */
    private void cargarDesdeFirebase() {
        btnCargar.setEnabled(false);
        refMovimientos.orderByChild("timestamp").get()
                .addOnSuccessListener(snapshot -> {
                    registros.clear();
                    for (DataSnapshot hijo : snapshot.getChildren()) {
                        MovimientoNube m = hijo.getValue(MovimientoNube.class);
                        if (m != null) {
                            m.setId(hijo.getKey());
                            registros.add(m);
                        }
                    }
                    Collections.reverse(registros);
                    adapter.notifyDataSetChanged();
                    tvTituloLista.setText("Datos en Firebase (" + registros.size() + ")");
                    if (registros.isEmpty()) {
                        tvVacio.setText("Aún no hay registros en Firebase");
                    }
                    mostrarLista(!registros.isEmpty());
                    btnCargar.setEnabled(true);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error al leer Firebase: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    btnCargar.setEnabled(true);
                });
    }

    private void mostrarLista(boolean hayDatos) {
        lstFirebase.setVisibility(hayDatos ? View.VISIBLE : View.GONE);
        tvVacio.setVisibility(hayDatos ? View.GONE : View.VISIBLE);
    }

    private void restaurarBotonEnviar() {
        btnEnviar.setEnabled(true);
        btnEnviar.setText("Enviar a Firebase");
    }

    private static String texto(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    /** Adaptador de la lista de registros obtenidos desde Firebase. */
    private class MovimientoAdapter extends ArrayAdapter<MovimientoNube> {
        MovimientoAdapter() {
            super(FirebaseActivity.this, 0, registros);
        }

        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(getContext()).inflate(R.layout.item_movimiento_nube, parent, false);
            MovimientoNube m = registros.get(position);

            TextView tvTipo = v.findViewById(R.id.tvItemTipo);
            tvTipo.setText(m.getTipo());
            tvTipo.setBackgroundColor("SALIDA".equals(m.getTipo())
                    ? Color.parseColor("#E65100") : Color.parseColor("#2E7D32"));

            ((TextView) v.findViewById(R.id.tvItemProducto)).setText(m.getProducto());
            ((TextView) v.findViewById(R.id.tvItemCantidad)).setText("x " + m.getCantidad());
            ((TextView) v.findViewById(R.id.tvItemDetalle)).setText(
                    m.getSku() + " · " + m.getResponsable() + " · " + m.getFecha());

            TextView tvObs = v.findViewById(R.id.tvItemObservacion);
            boolean tieneObs = !TextUtils.isEmpty(m.getObservacion());
            tvObs.setVisibility(tieneObs ? View.VISIBLE : View.GONE);
            tvObs.setText(tieneObs ? m.getObservacion() : "");
            return v;
        }
    }
}
