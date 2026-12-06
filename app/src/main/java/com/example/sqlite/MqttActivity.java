package com.example.sqlite;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Formulario para enviar mensajes a un bróker MQTT y mostrar los mensajes recibidos
 * en el tópico suscrito (incluidos los enviados desde otros dispositivos/clientes).
 */
public class MqttActivity extends AppCompatActivity implements MqttManager.Listener {

    private TextInputEditText etBroker, etTopico, etMensaje;
    private MaterialButton btnConectar, btnEnviar, btnAlerta;
    private TextView tvEstado, tvTituloRecibidos;

    private final List<String[]> mensajes = new ArrayList<>(); // {hora, tópico, mensaje}
    private MensajeAdapter adapter;

    private MqttManager mqtt;
    private String usuario;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mqtt);

        etBroker = findViewById(R.id.etBrokerMqtt);
        etTopico = findViewById(R.id.etTopicoMqtt);
        etMensaje = findViewById(R.id.etMensajeMqtt);
        btnConectar = findViewById(R.id.btnConectarMqtt);
        btnEnviar = findViewById(R.id.btnEnviarMqtt);
        btnAlerta = findViewById(R.id.btnAlertaStockMqtt);
        tvEstado = findViewById(R.id.tvEstadoMqtt);
        tvTituloRecibidos = findViewById(R.id.tvTituloRecibidos);
        ListView lstMensajes = findViewById(R.id.lstMensajesMqtt);

        etBroker.setText(MqttManager.BROKER_POR_DEFECTO);
        etTopico.setText(MqttManager.TOPICO_POR_DEFECTO);
        usuario = new SessionManager(this).getUserDetails().get(SessionManager.KEY_USERNAME);

        adapter = new MensajeAdapter();
        lstMensajes.setAdapter(adapter);

        mqtt = new MqttManager(this);
        actualizarUi(false);

        findViewById(R.id.btnVolverMqtt).setOnClickListener(v -> finish());
        btnConectar.setOnClickListener(v -> alternarConexion());
        btnEnviar.setOnClickListener(v -> enviarMensaje());
        btnAlerta.setOnClickListener(v -> enviarAlertaStockBajo());
        findViewById(R.id.btnLimpiarMqtt).setOnClickListener(v -> {
            mensajes.clear();
            adapter.notifyDataSetChanged();
            actualizarContador();
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mqtt.desconectar();
    }

    private void alternarConexion() {
        if (mqtt.estaConectado()) {
            mqtt.desconectar();
            return;
        }
        String broker = texto(etBroker);
        String topico = texto(etTopico);
        if (TextUtils.isEmpty(broker)) {
            etBroker.setError("Ingrese el bróker (ej: tcp://broker.hivemq.com:1883)");
            return;
        }
        if (TextUtils.isEmpty(topico)) {
            etTopico.setError("Ingrese un tópico");
            return;
        }
        tvEstado.setText("○ Conectando a " + broker + "…");
        btnConectar.setEnabled(false);
        mqtt.conectar(broker, topico);
    }

    private void enviarMensaje() {
        String mensaje = texto(etMensaje);
        if (TextUtils.isEmpty(mensaje)) {
            etMensaje.setError("Escriba un mensaje");
            return;
        }
        mqtt.publicar("[" + usuario + "] " + mensaje);
    }

    /** Integra MQTT con el inventario SQLite: publica los productos bajo el stock mínimo. */
    private void enviarAlertaStockBajo() {
        List<String> bajos = new ArrayList<>();
        for (Producto p : new DBHelper(this).obtenerProductosActivos()) {
            if (p.getStockActual() <= p.getStockMinimo()) {
                bajos.add(p.getNombre() + " (" + p.getStockActual() + "/" + p.getStockMinimo() + ")");
            }
        }
        String alerta = bajos.isEmpty()
                ? "Inventario OK: ningún producto bajo el stock mínimo"
                : "ALERTA STOCK BAJO: " + TextUtils.join(", ", bajos);
        mqtt.publicar("[" + usuario + "] " + alerta);
    }

    // ----- Callbacks de MqttManager (llegan en hilo de Paho) -----

    @Override
    public void onConectado(String broker) {
        runOnUiThread(() -> {
            tvEstado.setText("● Conectado a " + broker + " | tópico: " + texto(etTopico));
            actualizarUi(true);
            Toast.makeText(this, "Conectado al bróker MQTT", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onDesconectado(String motivo) {
        if (isFinishing() || isDestroyed()) return;
        runOnUiThread(() -> {
            tvEstado.setText("○ Desconectado: " + motivo);
            actualizarUi(false);
        });
    }

    @Override
    public void onMensajeRecibido(String topico, String mensaje) {
        runOnUiThread(() -> {
            String hora = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
            mensajes.add(0, new String[]{hora, topico, mensaje});
            adapter.notifyDataSetChanged();
            actualizarContador();
        });
    }

    @Override
    public void onMensajeEnviado(String mensaje) {
        runOnUiThread(() -> {
            etMensaje.setText("");
            Toast.makeText(this, "Mensaje publicado en el bróker", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onError(String error) {
        runOnUiThread(() -> {
            Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            if (!mqtt.estaConectado()) {
                tvEstado.setText("○ " + error);
                actualizarUi(false);
            }
        });
    }

    private void actualizarUi(boolean conectado) {
        btnConectar.setEnabled(true);
        btnConectar.setText(conectado ? "Desconectar" : "Conectar");
        etBroker.setEnabled(!conectado);
        etTopico.setEnabled(!conectado);
        btnEnviar.setEnabled(conectado);
        btnAlerta.setEnabled(conectado);
    }

    private void actualizarContador() {
        tvTituloRecibidos.setText("Mensajes recibidos (" + mensajes.size() + ")");
    }

    private static String texto(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private class MensajeAdapter extends ArrayAdapter<String[]> {
        MensajeAdapter() {
            super(MqttActivity.this, 0, mensajes);
        }

        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(getContext()).inflate(R.layout.item_mensaje_mqtt, parent, false);
            String[] m = mensajes.get(position);
            ((TextView) v.findViewById(R.id.tvMqttMeta)).setText(m[0] + " · " + m[1]);
            ((TextView) v.findViewById(R.id.tvMqttPayload)).setText(m[2]);
            return v;
        }
    }
}
