# Sistema de Gestión de Bodega – Android (Java)

Aplicación Android nativa en **Java** para la gestión de inventario de una bodega (Ovalle, Chile), desarrollada durante el semestre en Programación Android.

## Módulos

| Módulo | Tecnología |
|---|---|
| Login con roles (Administrador, Bodeguero, Consulta) | SQLite + `SharedPreferences` |
| Productos, categorías, proveedores, entradas/salidas, informe de stock, auditoría | SQLite (`DBHelper`) |
| Escaneo de código de barras | ZXing |
| Mapa y ubicación | Google Maps + Location |
| **☁️ Movimientos en la Nube** (Unidad III) | **Firebase Realtime Database** |
| **📡 Mensajería MQTT** (Unidad III) | **Eclipse Paho MQTT** |

## Evaluación Unidad III: Firebase + MQTT

- **Firebase:** formulario que envía movimientos de bodega a Firebase (botón *Enviar a Firebase*) y lista que muestra los datos almacenados (botón *Cargar datos*). Archivos: `FirebaseActivity`, `FirebaseHelper`, `MovimientoNube`, `activity_firebase.xml`, `app/google-services.json`, `database.rules.json`.
- **MQTT:** conexión a un bróker (por defecto `tcp://broker.hivemq.com:1883`, tópico `appbodega/ovalle/bodega`), envío de mensajes, alerta de stock bajo y lista de mensajes recibidos. Archivos: `MqttActivity`, `MqttManager`, `activity_mqtt.xml`.

Documentación de hitos, pruebas y pasos para conectar un proyecto Firebase real: **[docs/DOCUMENTACION_HITOS.md](docs/DOCUMENTACION_HITOS.md)**.

## Ejecutar

1. Abrir la carpeta en Android Studio y sincronizar Gradle.
2. Firebase ya está configurado: proyecto `appbodega-98d04`, base `https://appbodega-98d04-default-rtdb.firebaseio.com` (ver documentación).
3. Run ▶ — usuario `admin` / contraseña `1234` (también `bodeguero` / `1234`).

Requisitos: Android Studio reciente (AGP 9.3), minSdk 30, compileSdk 37, conexión a Internet.
