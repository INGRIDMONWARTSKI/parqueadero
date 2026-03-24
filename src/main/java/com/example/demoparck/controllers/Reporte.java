package com.example.demoparck.controllers;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Modelo para representar un reporte de salida del parqueadero.
 *
 * Campos:
 * - placa       → Placa del vehículo
 * - entrada     → Fecha y hora de entrada
 * - salida      → Fecha y hora de salida
 * - total       → Valor total cobrado (formateado)
 *
 * NOTA:
 * Se usa StringProperty para compatibilidad con TableView de JavaFX.
 */
public class Reporte {

    private final StringProperty placa;
    private final StringProperty entrada;
    private final StringProperty salida;
    private final StringProperty total;

    public Reporte(String placa, String entrada, String salida, String total) {
        this.placa = new SimpleStringProperty(placa);
        this.entrada = new SimpleStringProperty(entrada);
        this.salida = new SimpleStringProperty(salida);
        this.total = new SimpleStringProperty(total);
    }

    // ============================
    // 🔵 GETTERS (recomendados)
    // ============================
    public String getPlaca() { return placa.get(); }
    public String getEntrada() { return entrada.get(); }
    public String getSalida() { return salida.get(); }
    public String getTotal() { return total.get(); }

    // ============================
    // 🔵 PROPERTIES (para JavaFX)
    // ============================
    public StringProperty placaProperty() { return placa; }
    public StringProperty entradaProperty() { return entrada; }
    public StringProperty salidaProperty() { return salida; }
    public StringProperty totalProperty() { return total; }

    // ============================
    // 🔵 SETTERS (opcional: útil para edición en tabla a futuro)
    // ============================
    public void setPlaca(String value) { placa.set(value); }
    public void setEntrada(String value) { entrada.set(value); }
    public void setSalida(String value) { salida.set(value); }
    public void setTotal(String value) { total.set(value); }

    // ============================
    // 🟢 Para debugging y exportación
    // ============================
    @Override
    public String toString() {
        return "Reporte{" +
                "placa='" + getPlaca() + '\'' +
                ", entrada='" + getEntrada() + '\'' +
                ", salida='" + getSalida() + '\'' +
                ", total='" + getTotal() + '\'' +
                '}';
    }
}
