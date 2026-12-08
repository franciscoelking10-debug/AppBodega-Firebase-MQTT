package com.example.sqlite;

import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

/**
 * Punto único de acceso a Firebase Realtime Database (base de datos externa).
 *
 * La configuración del proyecto se lee desde app/google-services.json (plugin google-services).
 * Si el project_id empieza con "demo-", Firebase lo trata como proyecto de prueba local y
 * la app se conecta al Firebase Local Emulator Suite (10.0.2.2:9000 desde el emulador Android).
 * Con un google-services.json real descargado desde Firebase Console, se usa la nube directamente.
 */
public final class FirebaseHelper {

    /** Nodo raíz donde se guardan los registros del formulario. */
    public static final String NODO_MOVIMIENTOS = "movimientos_nube";

    private static final String EMULADOR_HOST = "10.0.2.2"; // localhost del PC visto desde el emulador
    private static final int EMULADOR_PUERTO = 9000;

    private static FirebaseDatabase instancia;

    private FirebaseHelper() {}

    public static synchronized FirebaseDatabase getDatabase() {
        if (instancia == null) {
            instancia = FirebaseDatabase.getInstance();
            if (usaEmulador()) {
                // Debe llamarse antes de cualquier lectura/escritura
                instancia.useEmulator(EMULADOR_HOST, EMULADOR_PUERTO);
            }
        }
        return instancia;
    }

    public static String getProjectId() {
        return FirebaseApp.getInstance().getOptions().getProjectId();
    }

    public static boolean usaEmulador() {
        String projectId = getProjectId();
        return projectId != null && projectId.startsWith("demo-");
    }

    public static DatabaseReference refMovimientos() {
        return getDatabase().getReference(NODO_MOVIMIENTOS);
    }

    /** Nodo especial de Firebase que indica si el cliente está conectado al servidor. */
    public static DatabaseReference refEstadoConexion() {
        return getDatabase().getReference(".info/connected");
    }
}
