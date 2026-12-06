package com.example.sqlite;

import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Encapsula el cliente Eclipse Paho MQTT: conexión al bróker, suscripción a un tópico,
 * publicación y recepción de mensajes. Los callbacks llegan en un hilo de Paho,
 * por lo que la Activity debe pasar a la UI con runOnUiThread().
 */
public class MqttManager {

    public static final String BROKER_POR_DEFECTO = "tcp://broker.hivemq.com:1883";
    public static final String TOPICO_POR_DEFECTO = "appbodega/ovalle/bodega";
    private static final int QOS = 1; // al menos una vez

    public interface Listener {
        void onConectado(String broker);
        void onDesconectado(String motivo);
        void onMensajeRecibido(String topico, String mensaje);
        void onMensajeEnviado(String mensaje);
        void onError(String error);
    }

    private final Listener listener;
    private MqttAsyncClient cliente;
    private String topico;

    public MqttManager(Listener listener) {
        this.listener = listener;
    }

    public boolean estaConectado() {
        return cliente != null && cliente.isConnected();
    }

    public void conectar(String broker, String topico) {
        this.topico = topico;
        try {
            String clientId = "AppBodega-" + UUID.randomUUID().toString().substring(0, 8);
            cliente = new MqttAsyncClient(broker, clientId, new MemoryPersistence());
            cliente.setCallback(new MqttCallbackExtended() {
                @Override
                public void connectComplete(boolean reconnect, String serverURI) {
                    // También se ejecuta al reconectar: se vuelve a suscribir
                    suscribir();
                    listener.onConectado(serverURI);
                }

                @Override
                public void connectionLost(Throwable cause) {
                    listener.onDesconectado(cause != null ? cause.getMessage() : "Conexión perdida");
                }

                @Override
                public void messageArrived(String topic, MqttMessage message) {
                    listener.onMensajeRecibido(topic, new String(message.getPayload(), StandardCharsets.UTF_8));
                }

                @Override
                public void deliveryComplete(IMqttDeliveryToken token) {
                    // Confirmación manejada en publicar()
                }
            });

            MqttConnectOptions opciones = new MqttConnectOptions();
            opciones.setCleanSession(true);
            opciones.setAutomaticReconnect(true);
            opciones.setConnectionTimeout(10);
            opciones.setKeepAliveInterval(30);

            cliente.connect(opciones, null, new IMqttActionListener() {
                @Override
                public void onSuccess(IMqttToken asyncActionToken) {
                    // connectComplete() notifica la conexión
                }

                @Override
                public void onFailure(IMqttToken asyncActionToken, Throwable exception) {
                    listener.onError("No se pudo conectar: " + mensajeDe(exception));
                    cerrarCliente();
                }
            });
        } catch (MqttException | IllegalArgumentException e) {
            listener.onError("Bróker inválido: " + mensajeDe(e));
            cerrarCliente();
        }
    }

    private void suscribir() {
        try {
            cliente.subscribe(topico, QOS);
        } catch (MqttException e) {
            listener.onError("Error al suscribirse: " + mensajeDe(e));
        }
    }

    public void publicar(String mensaje) {
        if (!estaConectado()) {
            listener.onError("Primero conéctese al bróker");
            return;
        }
        try {
            MqttMessage msg = new MqttMessage(mensaje.getBytes(StandardCharsets.UTF_8));
            msg.setQos(QOS);
            cliente.publish(topico, msg, null, new IMqttActionListener() {
                @Override
                public void onSuccess(IMqttToken asyncActionToken) {
                    listener.onMensajeEnviado(mensaje);
                }

                @Override
                public void onFailure(IMqttToken asyncActionToken, Throwable exception) {
                    listener.onError("Error al enviar: " + mensajeDe(exception));
                }
            });
        } catch (MqttException e) {
            listener.onError("Error al enviar: " + mensajeDe(e));
        }
    }

    public void desconectar() {
        if (cliente == null) return;
        try {
            if (cliente.isConnected()) {
                cliente.disconnect().waitForCompletion(2000);
            }
        } catch (MqttException ignored) {
        } finally {
            cerrarCliente();
            listener.onDesconectado("Desconectado por el usuario");
        }
    }

    private void cerrarCliente() {
        if (cliente == null) return;
        try {
            cliente.setCallback(null);
            cliente.close(true);
        } catch (MqttException ignored) {
        }
        cliente = null;
    }

    private static String mensajeDe(Throwable t) {
        if (t == null) return "desconocido";
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }
}
