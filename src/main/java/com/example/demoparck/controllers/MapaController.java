package com.example.demoparck.controllers;

import com.example.demoparck.database.DatabaseConnection;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** Mapa dinámico del parqueadero: cupos en código; estilo Tesla vía CSS (tesla-slot*). */
public class MapaController {

    private final GridPane gridCarros;
    private final GridPane gridMotos;

    private static final int CUPOS_CARROS = 24;
    private static final int CUPOS_MOTOS = 6;

    private static final int COLUMNAS_CARROS = 8;
    private static final int FILAS_CARROS = 3;

    private static final int COLUMNAS_MOTOS = 3;
    private static final int FILAS_MOTOS = 2;

    /** Puesto → id entrada activa */
    private final Map<String, Integer> mapaPuestos = new HashMap<>();

    public MapaController(GridPane gridCarros, GridPane gridMotos) {
        this.gridCarros = gridCarros;
        this.gridMotos = gridMotos;
    }

    public void cargarMapa() {
        mapaPuestos.clear();
        gridCarros.getChildren().clear();
        gridMotos.getChildren().clear();

        cargarEntradasActivas();
        configurarGrid();
        dibujarCarros();
        dibujarMotos();
    }

    private void cargarEntradasActivas() {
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
    }

    private void configurarGrid() {
        gridCarros.setAlignment(Pos.CENTER);
        gridMotos.setAlignment(Pos.CENTER);
        gridCarros.setHgap(16);
        gridCarros.setVgap(16);
        gridMotos.setHgap(16);
        gridMotos.setVgap(16);
        ensureStyleClass(gridCarros, "tesla-grid");
        ensureStyleClass(gridMotos, "tesla-grid");
    }

    private static void ensureStyleClass(GridPane grid, String styleClass) {
        if (!grid.getStyleClass().contains(styleClass)) {
            grid.getStyleClass().add(styleClass);
        }
    }

    private void dibujarCarros() {
        int n = 1;
        for (int fila = 0; fila < FILAS_CARROS; fila++) {
            for (int col = 0; col < COLUMNAS_CARROS; col++) {
                if (n > CUPOS_CARROS) {
                    return;
                }
                String puesto = "C" + String.format("%02d", n);
                boolean ocupado = mapaPuestos.containsKey(puesto);
                StackPane slot = crearSlot(puesto, "CARRO", ocupado);
                gridCarros.add(slot, col, fila);
                n++;
            }
        }
    }

    private void dibujarMotos() {
        int n = 1;
        for (int fila = 0; fila < FILAS_MOTOS; fila++) {
            for (int col = 0; col < COLUMNAS_MOTOS; col++) {
                if (n > CUPOS_MOTOS) {
                    return;
                }
                String puesto = "M" + String.format("%02d", n);
                boolean ocupado = mapaPuestos.containsKey(puesto);
                StackPane slot = crearSlot(puesto, "MOTO", ocupado);
                gridMotos.add(slot, col, fila);
                n++;
            }
        }
    }

    private StackPane crearSlot(String id, String tipo, boolean ocupado) {
        StackPane box = new StackPane();
        box.setAlignment(Pos.CENTER);
        box.setMinSize(86, 86);
        box.setPrefSize(86, 86);
        box.setMaxSize(86, 86);

        String tipoTxt = "CARRO".equals(tipo) ? "Carro" : "Moto";

        box.getStyleClass().addAll(
                "tesla-slot",
                "slot",
                ocupado ? "tesla-slot-occupied" : "tesla-slot-available"
        );

        Label lbl = new Label(tipoTxt + "\n" + id);
        lbl.setAlignment(Pos.CENTER);
        lbl.setWrapText(true);
        lbl.setTextAlignment(TextAlignment.CENTER);
        lbl.getStyleClass().add("tesla-slot-label");

        Tooltip.install(
                box,
                new Tooltip(
                        tipoTxt + "\n" + id + "\n" + (ocupado ? "Ocupado" : "Libre")
                )
        );

        ScaleTransition appear = new ScaleTransition(Duration.millis(280), box);
        appear.setFromX(0.92);
        appear.setFromY(0.92);
        appear.setToX(1.0);
        appear.setToY(1.0);
        appear.play();

        ScaleTransition hoverIn = new ScaleTransition(Duration.millis(120), box);
        double hoverScale = ocupado ? 1.03 : 1.06;
        hoverIn.setToX(hoverScale);
        hoverIn.setToY(hoverScale);

        ScaleTransition hoverOut = new ScaleTransition(Duration.millis(120), box);
        hoverOut.setToX(1.0);
        hoverOut.setToY(1.0);

        box.setOnMouseEntered(e -> hoverIn.playFromStart());
        box.setOnMouseExited(e -> hoverOut.playFromStart());
        box.setOnMouseClicked(e -> mostrarInfo(id));

        box.getChildren().add(lbl);
        return box;
    }

    private void mostrarInfo(String puestoId) {
        if (!mapaPuestos.containsKey(puestoId)) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setHeaderText("Puesto " + puestoId);
            alert.setContentText("Este puesto está disponible.");
            alert.show();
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

                if (minutos < 0) {
                    minutos = 0;
                }

                Alert info = new Alert(Alert.AlertType.INFORMATION);
                info.setHeaderText("Puesto " + puestoId + " · Ocupado");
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
