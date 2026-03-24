package com.example.demoparck.controllers;

import com.example.demoparck.App;
import com.example.demoparck.database.DatabaseConnection;
import com.example.demoparck.models.Usuario;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;

public class DashboardController {

    // =======================
    // FXML – MÉTRICAS
    // =======================
    @FXML private Label lblCuposTotales;
    @FXML private Label lblOcupados;
    @FXML private Label lblDisponibles;

    @FXML private Label lblPromedioEstadia;
    @FXML private ComboBox<String> cbRangoPromedio;

    @FXML private VBox cardTotales;
    @FXML private VBox cardOcupados;
    @FXML private VBox cardDisponibles;

    // =======================
    // FXML – MAPA
    // =======================
    @FXML private GridPane gridCarros;
    @FXML private GridPane gridMotos;

    // =======================
    // FXML – BOTONES
    // =======================
    @FXML private Button btnEntrada;
    @FXML private Button btnSalida;
    @FXML private Button btnUsuarios;
    @FXML private Button btnReportes;
    @FXML private Button btnParqueadero;

    // =======================
    // CONSTANTES
    // =======================
    private static final int CUPOS_CARROS  = 20;
    private static final int CUPOS_MOTOS   = 5;
    private static final int CUPOS_TOTALES = CUPOS_CARROS + CUPOS_MOTOS;

    private Timeline refrescoTimeline;

    // =======================
    // INITIALIZE
    // =======================
    @FXML
    public void initialize() {

        // Rango del promedio
        cbRangoPromedio.setItems(FXCollections.observableArrayList(
                "Hoy", "Esta semana", "Este mes", "Todo el tiempo"
        ));
        cbRangoPromedio.setValue("Hoy");
        cbRangoPromedio.setOnAction(e -> actualizarPromedioPorRango());

        aplicarPermisos();
        cargarDatos();
        iniciarRefrescoAutomatico();
    }

    // =======================
    // PERMISOS POR ROL
    // =======================
    private void aplicarPermisos() {

        Usuario u = App.usuarioActual;
        if (u == null) return;

        switch (u.getRol().toUpperCase()) {
            case "OPERADOR" -> {
                btnUsuarios.setVisible(false);
                btnReportes.setVisible(false);
            }
            case "ADMIN", "SUPER_ADMIN" -> {
                btnUsuarios.setVisible(true);
                btnReportes.setVisible(true);
            }
        }
    }

    // =======================
    // REFRESCO AUTOMÁTICO
    // =======================
    private void iniciarRefrescoAutomatico() {
        refrescoTimeline = new Timeline(
                new KeyFrame(Duration.seconds(15), e -> cargarDatos())
        );
        refrescoTimeline.setCycleCount(Timeline.INDEFINITE);
        refrescoTimeline.play();
    }

    // =======================
    // CARGAR DATOS
    // =======================
    public void cargarDatos() {
        cargarMetricas();
        actualizarPromedioPorRango();
        cargarMapaParqueadero();
    }

    // =======================
    // MÉTRICAS PRINCIPALES
    // =======================
    private void cargarMetricas() {

        int ocupados = 0;

        String sql = """
                SELECT COUNT(*) AS c
                FROM entradas e
                LEFT JOIN salidas s ON s.entrada_id = e.id
                WHERE s.id IS NULL
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            if (rs.next()) ocupados = rs.getInt("c");

        } catch (Exception e) {
            e.printStackTrace();
        }

        int disponibles = CUPOS_TOTALES - ocupados;
        if (disponibles < 0) disponibles = 0;

        lblCuposTotales.setText(String.valueOf(CUPOS_TOTALES));
        lblOcupados.setText(String.valueOf(ocupados));
        lblDisponibles.setText(String.valueOf(disponibles));

        // Semáforo
        if (disponibles < 5)
            cardDisponibles.setStyle("-fx-background-color: #ff3b3b;");
        else if (disponibles < 10)
            cardDisponibles.setStyle("-fx-background-color: #ffd000;");
        else
            cardDisponibles.setStyle("-fx-background-color: #81e9f6;");
    }

    // =======================
    // PROMEDIO GENERAL
    // =======================
    private void cargarPromedioEstadia() {

        String sql = "SELECT AVG(minutos) AS prom FROM salidas";
        double promedio = 0;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            if (rs.next()) promedio = rs.getDouble("prom");

        } catch (Exception e) { e.printStackTrace(); }

        lblPromedioEstadia.setText(String.format("%.1f min", promedio));
    }

    // =======================
    // PROMEDIO SEGÚN RANGO
    // =======================
    private void actualizarPromedioPorRango() {

        String opcion = cbRangoPromedio.getValue();
        LocalDate hoy = LocalDate.now();

        LocalDate inicio;
        LocalDate fin = hoy;

        switch (opcion) {
            case "Hoy"          -> inicio = hoy;
            case "Esta semana"  -> inicio = hoy.minusDays(6);
            case "Este mes"     -> inicio = hoy.withDayOfMonth(1);
            default -> { cargarPromedioEstadia(); return; }
        }

        cargarPromedioEstadiaPorRango(inicio, fin);
    }

    private void cargarPromedioEstadiaPorRango(LocalDate inicio, LocalDate fin) {

        String sql = """
                SELECT AVG(minutos) AS promedio
                FROM salidas
                WHERE hora_salida BETWEEN ? AND ?
                """;

        double promedio = 0;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setTimestamp(1, java.sql.Timestamp.valueOf(inicio.atStartOfDay()));
            stmt.setTimestamp(2, java.sql.Timestamp.valueOf(fin.atTime(23,59,59)));

            ResultSet rs = stmt.executeQuery();
            if (rs.next()) promedio = rs.getDouble("promedio");

        } catch (Exception e) { e.printStackTrace(); }

        lblPromedioEstadia.setText(String.format("%.1f min", promedio));
    }

    // =======================
    // MAPA PARQUEADERO
    // =======================
    private void cargarMapaParqueadero() {
        try {
            MapaController mapa = new MapaController(gridCarros, gridMotos);
            mapa.cargarMapa();
        } catch (Exception e) {
            e.printStackTrace();
        }

    }

    // =======================
    // NAVEGACIÓN
    // =======================
    @FXML public void irEntrada()     { App.setRoot("entrada-view.fxml", "/styles/dashboard.css"); }
    @FXML public void irSalida()      { App.setRoot("salida-view.fxml", "/styles/dashboard.css"); }
    @FXML public void irUsuarios()    { App.setRoot("usuarios-view.fxml", "/styles/dashboard.css"); }
    @FXML public void irReportes()    { App.setRoot("reportes-view.fxml", "/styles/dashboard.css"); }
    @FXML public void irParqueadero() { App.setRoot("parqueadero-view.fxml", "/styles/dashboard.css"); }
    @FXML
    public void salirDelSistema() {
        javafx.application.Platform.exit();
    }

}
