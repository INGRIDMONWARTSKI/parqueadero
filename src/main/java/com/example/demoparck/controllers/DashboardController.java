package com.example.demoparck.controllers;

import com.example.demoparck.App;
import com.example.demoparck.database.DatabaseConnection;
import com.example.demoparck.security.RBAC;
import com.example.demoparck.theme.AppTheme;
import com.example.demoparck.models.Usuario;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.fxml.FXMLLoader;
import javafx.fxml.FXML;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.controlsfx.control.ToggleSwitch;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class DashboardController {

    // =======================
    // FXML – MÉTRICAS
    // =======================
    @FXML private Label lblCuposTotales;
    @FXML private Label lblOcupados;
    @FXML private Label lblDisponibles;

    @FXML private Label lblPromedioEstadia;
    @FXML private ComboBox<String> cbRangoPromedio;

    @FXML private Label lblActualizado;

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
    @FXML private ToggleSwitch toggleTema;

    @FXML private ToggleButton tabBtnCarros;
    @FXML private ToggleButton tabBtnMotos;
    @FXML private VBox layerMapCarros;
    @FXML private VBox layerMapMotos;

    // =======================
    // CONSTANTES
    // =======================
    /** Alineado con MapaController: 8×3 carros + 3×2 motos (30 cupos). */
    private static final int CUPOS_CARROS  = 24;
    private static final int CUPOS_MOTOS   = 6;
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
        configurarPestanasMapa();
        cargarDatos();
        iniciarRefrescoAutomatico();
        AppTheme.bindToggleSwitch(toggleTema);
    }

    /** Solo UI: alternar vista Carros / Motos en el mapa (mismos GridPane y datos). */
    private void configurarPestanasMapa() {
        ToggleGroup g = new ToggleGroup();
        tabBtnCarros.setToggleGroup(g);
        tabBtnMotos.setToggleGroup(g);
        tabBtnCarros.setSelected(true);
        aplicarCapaMapa(true);

        g.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == null) {
                tabBtnCarros.setSelected(true);
                return;
            }
            aplicarCapaMapa(newT == tabBtnCarros);
        });
    }

    private void aplicarCapaMapa(boolean carros) {
        layerMapCarros.setVisible(carros);
        layerMapCarros.setManaged(carros);
        layerMapMotos.setVisible(!carros);
        layerMapMotos.setManaged(!carros);
    }

    // =======================
    // PERMISOS POR ROL
    // =======================
    private void aplicarPermisos() {

        Usuario u = App.usuarioActual;
        if (u == null) return;
        btnUsuarios.setVisible(RBAC.puedeGestionarUsuarios());
        btnReportes.setVisible(RBAC.puedeVerReportes());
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

        if (lblActualizado != null) {
            lblActualizado.setText(
                    "Actualizado: " +
                            LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
            );
        }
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

        // Semáforo (solo clases CSS; respeta tema claro/oscuro)
        cardDisponibles.getStyleClass().removeAll(
                "card-disponibles-state-critical",
                "card-disponibles-state-warning",
                "card-disponibles-state-ok");
        if (disponibles < 5)
            cardDisponibles.getStyleClass().add("card-disponibles-state-critical");
        else if (disponibles < 10)
            cardDisponibles.getStyleClass().add("card-disponibles-state-warning");
        else
            cardDisponibles.getStyleClass().add("card-disponibles-state-ok");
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
    @FXML public void irEntrada()     { App.setRoot("entrada-view.fxml", null); }
    @FXML public void irSalida()      { App.setRoot("salida-view.fxml", null); }
    @FXML public void irUsuarios()    { App.setRoot("usuarios-view.fxml", null); }
    @FXML public void irReportes()    { App.setRoot("reportes-view.fxml", null); }
    @FXML public void irParqueadero() { App.setRoot("parqueadero-view.fxml", null); }
    @FXML
    public void salirDelSistema() {
        javafx.application.Platform.exit();
    }

    // ============================================================
    // 🔐 CERRAR SESIÓN (volver a login)
    // ============================================================
    @FXML
    public void cerrarSesion(ActionEvent event) {
        App.usuarioActual = null;

        try {
            FXMLLoader loader = new FXMLLoader(App.class.getResource("login-view.fxml"));
            Parent root = loader.load();

            Scene scene = new Scene(root);
            AppTheme.applyTo(scene);

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(scene);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

}
