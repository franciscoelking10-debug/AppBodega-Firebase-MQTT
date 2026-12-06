package com.example.sqlite;

/**
 * Modelo (POJO) que se guarda en Firebase Realtime Database.
 * Firebase necesita un constructor vacío y getters/setters públicos para serializarlo.
 */
public class MovimientoNube {

    private String id;
    private String sku;
    private String producto;
    private String tipo;        // "ENTRADA" o "SALIDA"
    private int cantidad;
    private String responsable;
    private String observacion;
    private String fecha;       // fecha legible (dd/MM/yyyy HH:mm)
    private long timestamp;     // para ordenar los registros

    public MovimientoNube() {
        // Requerido por Firebase
    }

    public MovimientoNube(String sku, String producto, String tipo, int cantidad,
                          String responsable, String observacion, String fecha, long timestamp) {
        this.sku = sku;
        this.producto = producto;
        this.tipo = tipo;
        this.cantidad = cantidad;
        this.responsable = responsable;
        this.observacion = observacion;
        this.fecha = fecha;
        this.timestamp = timestamp;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }

    public String getProducto() { return producto; }
    public void setProducto(String producto) { this.producto = producto; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }

    public String getResponsable() { return responsable; }
    public void setResponsable(String responsable) { this.responsable = responsable; }

    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }

    public String getFecha() { return fecha; }
    public void setFecha(String fecha) { this.fecha = fecha; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
