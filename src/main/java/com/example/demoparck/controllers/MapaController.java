package com.example.demoparck.controllers;

import com.example.demoparck.database.DatabaseConnection;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public class MapaController {

    private final GridPane gridCarros;
    private final GridPane gridMotos;

    private static final int CUPOS_CARROS = 20;
    private static final int CUPOS_MOTOS = 5;

    // Puesto → idEntrada
    private Map<String, Integer> mapaPuestos = new HashMap<>();

    public MapaController(GridPane gridCarros, GridPane gridMotos) {
        this.gridCarros = gridCarros;
        this.gridMotos  = gridMotos;
    }

    // =================================================
    // 🔄 CARGAR MAPA COMPLETO
    // =================================================
    public void cargarMapa() {

        mapaPuestos.clear();
        gridCarros.getChildren().clear();
        gridMotos.getChildren().clear();

        // Obtener entradas activas con puesto asignado
        String sql = """
            SELECT id, puesto
            FROM entradas
            WHERE puesto IS NOT NULL
            AND id NOT IN (SELECT entrada_id FROM salidas)
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                mapaPuestos.put(rs.getString("puesto"), rs.getInt("id"));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        // -------------------------
        // 🅿 Dibujar CARROS
        // -------------------------
        int columnasCarros = 4;

        for (int i = 1; i <= CUPOS_CARROS; i++) {

            String puesto = "C" + String.format("%02d", i);
            int row = (i - 1) / columnasCarros;
            int col = (i - 1) % columnasCarros;

            StackPane slot = crearSlot(
                    puesto,
                    "CARRO",
                    mapaPuestos.containsKey(puesto)
            );

            gridCarros.add(slot, col, row);
        }

        // -------------------------
        // 🏍 Dibujar MOTOS
        // -------------------------
        for (int i = 1; i <= CUPOS_MOTOS; i++) {

            String puesto = "M" + String.format("%02d", i);

            StackPane slot = crearSlot(
                    puesto,
                    "MOTO",
                    mapaPuestos.containsKey(puesto)
            );

            gridMotos.add(slot, 0, i - 1);
        }
    }

    // =================================================
    // 🎴 CREAR SLOT (con animación)
    // =================================================
    private StackPane crearSlot(String id, String tipo, boolean ocupado) {

        StackPane box = new StackPane();
        box.setAlignment(Pos.CENTER);
        box.setMinSize(60, 60);

        String icono = tipo.equals("CARRO") ? "🚙" : "🏍";
        String color = ocupado ? "#ff3b3b" : "#2061fa";

        Label lbl = new Label(icono + " " + id);
        lbl.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");

        box.setStyle(
                "-fx-background-color:" + color + ";" +
                        "-fx-background-radius: 12;" +
                        "-fx-effect: dropshadow(gaussian,rgba(0,0,0,0.35),10,0.3,0,4);"
        );

        // Tooltip
        Tooltip.install(box,
                new Tooltip(
                        tipo + "\n" + id + "\n" +
                                (ocupado ? "OCUPADO" : "LIBRE")
                )
        );

        // Animación al cargar
        ScaleTransition st = new ScaleTransition(Duration.millis(300), box);
        st.setFromX(0.8);
        st.setFromY(0.8);
        st.setToX(1);
        st.setToY(1);
        st.play();

        box.getChildren().add(lbl);

        // Click escucha para mostrar info
        box.setOnMouseClicked(e -> mostrarInfo(id));

        return box;
    }

    // =================================================
    // ℹ MOSTRAR INFO DEL VEHÍCULO
    // =================================================
    private void mostrarInfo(String puestoId) {

        if (!mapaPuestos.containsKey(puestoId)) {
            new Alert(Alert.AlertType.INFORMATION,
                    "Este puesto está disponible.")
                    .show();
            return;
        }

        int entradaId = mapaPuestos.get(puestoId);

        String sql = """
        SELECT placa, tipo, fecha_hora
        FROM entradas
        WHERE id = ?
    """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, entradaId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {

                String placa = rs.getString("placa");
                String tipo = rs.getString("tipo");
                Timestamp hora = rs.getTimestamp("fecha_hora");

                long minutos = java.time.Duration.between(
                        hora.toLocalDateTime(),
                        LocalDateTime.now()
                ).toMinutes() - 300;

// Evitar números negativos
                if (minutos < 0) minutos = 0;


                Alert info = new Alert(Alert.AlertType.INFORMATION);
                info.setHeaderText("Puesto " + puestoId + " – Ocupado");
                info.setContentText(
                        "Entrada ID: " + entradaId +
                                "\nTipo: " + tipo +
                                "\nPlaca: " + placa +
                                "\nHora entrada: " + hora.toLocalDateTime() +
                                "\nTiempo estacionado: " + minutos + " min"
                );
                info.show();
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
