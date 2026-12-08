# Evaluación Final Unidad III – Integración Firebase + MQTT

**Aplicación:** Sistema de Gestión de Bodega (AppBodega) – Java / Android
**Asignatura:** Programación Android (IEI-093)
**Repositorio base:** `mapa-incorporado-a-la-app` (aplicación desarrollada durante el semestre)

---

## 1. Resumen de lo implementado

| Requerimiento de la pauta | Implementación en la app |
|---|---|
| **Integración de la aplicación** | Se usó la misma app del semestre (login con roles, inventario SQLite, categorías, proveedores, entradas, informe, auditoría, mapa). Se añadieron 2 tarjetas nuevas al Dashboard: **☁️ Movimientos en la Nube** y **📡 Mensajería MQTT**. |
| **Formulario de envío de datos a Firebase** | `activity_firebase.xml` + `FirebaseActivity.java`. Formulario (producto, tipo Entrada/Salida, cantidad, responsable, observación) con botón **"Enviar a Firebase"** y botón **"Cargar datos"** que muestra la lista de registros almacenados. |
| **Conexión a Firebase** | Plugin `com.google.gms.google-services` + `app/google-services.json` + Firebase BoM + `firebase-database`. Indicador en vivo de conexión (`.info/connected`). |
| **Base de datos externa en Firebase** | Firebase **Realtime Database**, nodo `movimientos_nube`. Reglas de seguridad y validación en `database.rules.json` (índice por `timestamp`, cantidad > 0, tipo ENTRADA/SALIDA). |
| **Integración del protocolo MQTT** | Librería **Eclipse Paho** (`org.eclipse.paho.client.mqttv3:1.2.5`). Clase `MqttManager.java` encapsula conexión, suscripción, publicación y recepción. |
| **Formulario para enviar mensajes a un bróker MQTT** | `activity_mqtt.xml` + `MqttActivity.java`: bróker y tópico configurables, botón Conectar/Desconectar, campo de mensaje, botón **"Enviar mensaje"**, botón **"Alerta stock bajo"** (lee el inventario SQLite) y lista de **mensajes recibidos**. |
| **Documentación de hitos** | Este documento + capturas en `docs/capturas/`. |

---

## 2. Arquitectura de los nuevos componentes

```
MainActivity (Dashboard)
 ├── FirebaseActivity ──► FirebaseHelper ──► Firebase Realtime Database  (nodo /movimientos_nube)
 │        │                     ▲
 │        │                     └── google-services.json (configuración del proyecto Firebase)
 │        ├── MovimientoNube (modelo POJO que se guarda/lee en Firebase)
 │        └── DBHelper (SQLite) ─► lista de productos del Spinner
 │
 └── MqttActivity ──► MqttManager ──► Eclipse Paho MqttAsyncClient ──► Bróker MQTT (broker.hivemq.com:1883)
          │                                                              ▲   tópico: appbodega/ovalle/bodega
          └── DBHelper (SQLite) ─► "Alerta stock bajo"                   └── otros clientes (PC, otros teléfonos)
```

| Archivo | Rol |
|---|---|
| `FirebaseHelper.java` | Punto único de acceso a la base de datos. Si el `project_id` empieza con `demo-` usa el emulador local de Firebase; con un `google-services.json` real usa la nube. |
| `MovimientoNube.java` | Modelo con constructor vacío y getters/setters (requisito de serialización de Firebase). |
| `FirebaseActivity.java` | Valida el formulario, guarda con `push().setValue()` y lee con `orderByChild("timestamp").get()`. |
| `MqttManager.java` | Cliente Paho asíncrono: `connect`, `subscribe` (QoS 1), `publish`, callbacks `messageArrived` / `connectionLost`, reconexión automática. |
| `MqttActivity.java` | Interfaz: conectar/desconectar, enviar mensajes y mostrar mensajes recibidos (pasa de hilo Paho a hilo UI con `runOnUiThread`). |

### Dependencias agregadas (`gradle/libs.versions.toml` y `app/build.gradle.kts`)

```kotlin
// build.gradle.kts (raíz)
alias(libs.plugins.google.services) apply false          // com.google.gms.google-services 4.4.4

// app/build.gradle.kts
alias(libs.plugins.google.services)
implementation(platform(libs.firebase.bom))              // com.google.firebase:firebase-bom 34.6.0
implementation(libs.firebase.database)                   // com.google.firebase:firebase-database
implementation(libs.paho.mqtt)                           // org.eclipse.paho.client.mqttv3 1.2.5
```

Permiso usado: `android.permission.INTERNET` (ya existía en el `AndroidManifest.xml`).

---

## 3. Hitos de funcionamiento (pruebas realizadas)

Pruebas ejecutadas el **06/12/2026** en emulador Android **Pixel 5 (API 30)**, con la app compilada desde este proyecto (`./gradlew assembleDebug` → BUILD SUCCESSFUL, tests unitarios OK).

### Hito 1 – Dashboard con los nuevos módulos
Inicio de sesión con `admin / 1234`. Aparecen las tarjetas **Movimientos en la Nube** y **Mensajería MQTT** junto a los módulos existentes.

![Dashboard](capturas/02_dashboard_nuevas_opciones.png)

### Hito 2 – Proyecto Firebase creado y conectado
- Proyecto en Firebase Console: **AppBodega** (ID `appbodega-98d04`, plan Spark gratuito).
- App Android registrada con el paquete `com.example.sqlite`; su `google-services.json` está en `app/`.
- Realtime Database creada en `us-central1`: `https://appbodega-98d04-default-rtdb.firebaseio.com`, en modo bloqueado y con las reglas de `database.rules.json` publicadas.
- Al abrir el módulo, el encabezado muestra **"● Conectado a Firebase: appbodega-98d04"** y el Spinner se llena con los productos de la base SQLite local.

### Hito 3 – Validación del formulario
Al presionar "Enviar a Firebase" sin cantidad, se muestra el error *"Ingrese una cantidad mayor a 0"* y no se envía nada.

![Validación](capturas/04_firebase_validacion.png)

### Hito 4 – Envío de datos a Firebase (botón 1) y lista (botón 2)
Se enviaron 2 registros a la nube: una **ENTRADA** de 20 unidades y una **SALIDA** de 4 unidades. Al presionar **"Cargar datos"** la app lee el nodo `movimientos_nube` y los muestra en la lista (más recientes primero) con tipo, cantidad, responsable, fecha y observación.

![Envío y lista desde Firebase](capturas/05_firebase_enviado_y_lista.png)

### Hito 5 – Datos almacenados en la base de datos externa
Los registros se ven en Firebase Console → Realtime Database → `movimientos_nube`:

```json
"-P8AYCAh_3nK6fAP2XRd": { "cantidad":20, "tipo":"ENTRADA", "producto":"Laptop Lenovo 15\"", "sku":"PROD-001",
                          "responsable":"Administrador del Sistema", "observacion":"Prueba Firebase nube real", ... }
"-P8AYHUvRqZPYdlzzQux": { "cantidad":4,  "tipo":"SALIDA",  "observacion":"Despacho cliente Ovalle", ... }
```

![Datos en la consola de Firebase](capturas/06_firebase_consola_nube.jpg)

### Hito 6 – Reglas de la base de datos
Un intento de guardar un dato inválido en la nube (`cantidad: -5`, `tipo: "PRESTAMO"`) es rechazado por las reglas publicadas: `Permission denied`.

### Hito 7 – Conexión al bróker MQTT
Bróker `tcp://broker.hivemq.com:1883`, tópico `appbodega/ovalle/bodega`. Estado **"● Conectado"**; los campos de bróker/tópico se bloquean mientras hay conexión.

![MQTT desconectado](capturas/08_mqtt_desconectado.png) ![MQTT conectado](capturas/09_mqtt_conectado.png)

### Hito 8 – Envío y recepción de mensajes MQTT
1. Desde la app se publicó *"Camion de despacho llega a las 15:00"* y la **alerta de stock bajo** (generada desde SQLite: *"ALERTA STOCK BAJO: Laptop Lenovo 15" (5/10)"*). Como la app está suscrita al mismo tópico, ambos mensajes vuelven desde el bróker y aparecen en "Mensajes recibidos (2)":

   ![Mensajes enviados y recibidos por la app](capturas/10_mqtt_enviado_y_recibido.png)

2. Un cliente MQTT en el PC, suscrito al mismo tópico, **recibió ambos mensajes**:
   ```
   PC RECIBIO [appbodega/ovalle/bodega]: [admin] Camion de despacho llega a las 15:00
   PC RECIBIO [appbodega/ovalle/bodega]: [admin] ALERTA STOCK BAJO: Laptop Lenovo 15" (5/10)
   ```
3. Desde el PC se publicó *"[PC-Supervisor] Recibido, preparar anden 2"* y **la app lo recibió** y lo mostró en la lista.

![Mensajes MQTT](capturas/11_mqtt_recibido_desde_pc.png)

### Hito 9 – Desconexión y estabilidad
Desconectar deja la app en estado "○ Desconectado" con los botones de envío deshabilitados. Salir de la pantalla con conexión activa cierra el cliente sin errores (0 crashes en logcat).

---

## 4. Configuración de Firebase realizada (pasos)

1. <https://console.firebase.google.com> → **Crear un proyecto** `AppBodega` (sin Google Analytics ni Gemini).
2. **Realtime Database → Crear una base de datos** → ubicación `us-central1` → **modo bloqueado**.
3. Pestaña **Reglas**: se pegó el contenido de `database.rules.json` y se presionó **Publicar**.
4. **Configuración del proyecto → Agregar app → Android**, paquete **`com.example.sqlite`** → Registrar app.
5. Se descargó `google-services.json` y se copió en `app/` (incluye `firebase_url`, porque la base se creó antes de descargarlo).
6. Android Studio: **Sync Project with Gradle Files** → Run.

### (Opcional) Probar sin Internet con el emulador local de Firebase

`FirebaseHelper` detecta proyectos `demo-*` y se conecta al emulador local. Para usarlo, copiar `docs/emulador/google-services.demo.json` como `app/google-services.json` y ejecutar:

```powershell
npm install -g firebase-tools
firebase emulators:start --only database --project demo-appbodega   # desde la carpeta del proyecto
adb reverse tcp:9000 tcp:9000                                         # en otra terminal
```
Consola del emulador: <http://127.0.0.1:4000/database>.

---

## 5. Guion breve para la demostración al docente

1. Abrir la app → login `admin / 1234` → mostrar Dashboard con los 2 módulos nuevos.
2. **Firebase:** mostrar "● Conectado", completar formulario, *Enviar a Firebase* → *Cargar datos* → mostrar el registro en la lista y en la consola de Firebase.
3. **MQTT:** *Conectar* → *Enviar mensaje* → aparece en "Mensajes recibidos". Enviar desde otro cliente (ej. web <https://www.hivemq.com/demos/websocket-client/>, tópico `appbodega/ovalle/bodega`) y mostrar que la app lo recibe. Presionar *Alerta stock bajo*.
4. **Código:** `FirebaseHelper` (conexión), `FirebaseActivity.enviarAFirebase()` / `cargarDesdeFirebase()`, `MqttManager.conectar()` / `publicar()` / `messageArrived()`.
