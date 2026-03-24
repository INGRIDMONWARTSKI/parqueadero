package com.example.demoparck.controllers;

import com.example.demoparck.AppControllerRegistry;
import com.example.demoparck.database.DatabaseConnection;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class SalidaController {

    // ============================================================
    // 🔹 CAMPOS FXML
    // ============================================================
    @FXML private TextField txtPlaca;
    @FXML private TextField txtHoraEntrada;
    @FXML private TextField txtHoraSalida;
    @FXML private TextField txtMinutos;
    @FXML private TextField txtTotal;

    // Card 3D de resumen
    @FXML private Label lblResumen;   // ← nuevo label en la vista

    // ============================================================
    // 🔹 VARIABLES GLOBALES
    // ============================================================
    private Integer entradaIdActual = null;
    private LocalDateTime horaEntradaActual = null;
    private LocalDateTime horaSalidaActual = null;

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ============================================================
    // 🔹 INITIALIZE
    // ============================================================
    @FXML
    public void initialize() {

        // Convertir placa a mayúsculas automáticamente
        txtPlaca.textProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue != null) {
                String up = newValue.toUpperCase();
                if (!up.equals(newValue)) {
                    txtPlaca.setText(up);
                    txtPlaca.positionCaret(up.length());
                }
            }
        });

        // Buscar con ENTER
        txtPlaca.setOnAction(e -> buscarVehiculo());
        txtPlaca.requestFocus();

        if (lblResumen != null) {
            lblResumen.setText("Esperando búsqueda...");
        }
    }

    // ============================================================
    // 🔍 BUSCAR VEHÍCULO
    // ============================================================
    @FXML
    public void buscarVehiculo() {

        String placa = txtPlaca.getText().trim();

        if (placa.isEmpty()) {
            mostrarAlerta("Debe ingresar una placa.");
            return;
        }

        String sql = """
            SELECT e.id, e.fecha_hora, e.tipo
            FROM entradas e
            LEFT JOIN salidas s ON s.entrada_id = e.id
            WHERE e.placa = ? AND s.id IS NULL
            ORDER BY e.fecha_hora DESC
            LIMIT 1
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, placa);
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) {
                mostrarAlerta("No hay una entrada pendiente para esta placa.");
                limpiarCampos();
                return;
            }

            // ID
            entradaIdActual = rs.getInt("id");

            // Tipo de vehículo
            String tipoVehiculo = rs.getString("tipo");
            if (tipoVehiculo == null) tipoVehiculo = "Carro";

            // Hora entrada REAL desde BD (como String para evitar zonas horarias raras)
            String fechaEntradaStr = rs.getString("fecha_hora");
            horaEntradaActual = LocalDateTime.parse(fechaEntradaStr, FORMATTER);
            txtHoraEntrada.setText(fechaEntradaStr);

            // Hora salida REAL
            horaSalidaActual = LocalDateTime.now();
            txtHoraSalida.setText(horaSalidaActual.format(FORMATTER));

            // Cálculo del tiempo
            long minutos = Duration.between(horaEntradaActual, horaSalidaActual).toMinutes();
            if (minutos < 0) minutos = 0;

            // HORAS COBRADAS
            long horasCobradas = (long) Math.ceil(minutos / 60.0);
            if (horasCobradas < 1) horasCobradas = 1;

            // TARIFA SEGÚN TIPO
            long tarifa = tipoVehiculo.equals("Moto") ? 1800 : 3500;

            long total = horasCobradas * tarifa;

            txtMinutos.setText(minutos + " min (" + horasCobradas + "h)");
            txtTotal.setText("$ " + total);

            if (lblResumen != null) {
                lblResumen.setText(
                        "Placa " + placa +
                                " · " + tipoVehiculo +
                                " · " + minutos + " min (" + horasCobradas + "h)" +
                                " · $" + total
                );
            }

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error al buscar el vehículo.");
        }
    }

    // ============================================================
    // 💾 REGISTRAR SALIDA
    // ============================================================
    @FXML
    public void registrarSalida() {

        if (entradaIdActual == null || horaEntradaActual == null || horaSalidaActual == null) {
            mostrarAlerta("Debe buscar primero un vehículo.");
            return;
        }

        String placa = txtPlaca.getText().trim();

        // Diferencia en minutos
        long minutos = Duration.between(horaEntradaActual, horaSalidaActual).toMinutes();
        if (minutos < 0) minutos = 0;

        // Horas cobradas
        long horasCobradas = (long) Math.ceil(minutos / 60.0);
        if (horasCobradas < 1) horasCobradas = 1;

        // Obtener el tipo de vehículo desde entradas
        String tipoVehiculo = obtenerTipoVehiculo(entradaIdActual);
        long tarifa = tipoVehiculo.equals("Moto") ? 1800 : 3500;

        long total = horasCobradas * tarifa;

        String sql = """
            INSERT INTO salidas (entrada_id, placa, hora_entrada, hora_salida, minutos, total)
            VALUES (?, ?, ?, ?, ?, ?)
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, entradaIdActual);
            stmt.setString(2, placa);
            stmt.setTimestamp(3, Timestamp.valueOf(horaEntradaActual));
            stmt.setTimestamp(4, Timestamp.valueOf(horaSalidaActual));
            stmt.setLong(5, minutos);
            stmt.setBigDecimal(6, new java.math.BigDecimal(total));

            stmt.executeUpdate();

            // Detener contador de EntradaController
            detenerContadorEnEntrada();

            mostrarAlerta("Salida registrada correctamente.");

            limpiarCampos();
            entradaIdActual = null;
            horaEntradaActual = null;
            horaSalidaActual = null;

            txtPlaca.requestFocus();

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error registrando la salida.");
        }
    }

    // Obtener tipo de vehículo desde la tabla entradas
    private String obtenerTipoVehiculo(int entradaId) {
        String sql = "SELECT tipo FROM entradas WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, entradaId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                String tipo = rs.getString("tipo");
                if (tipo != null) return tipo;
            }
        } catch (Exception ignored) {}
        return "Carro"; // default
    }

    // ============================================================
    // 🔴 DETENER CONTADOR DE ENTRADA
    // ============================================================
    private void detenerContadorEnEntrada() {
        try {
            EntradaController entradaController = AppControllerRegistry.getEntradaController();
            if (entradaController != null) entradaController.detenerContador();
        } catch (Exception e) {
            System.out.println("⚠ No se pudo detener el contador.");
        }
    }

    // ============================================================
    // 🧹 UTILIDADES
    // ============================================================
    private void limpiarCampos() {
        txtPlaca.clear();
        txtHoraEntrada.clear();
        txtHoraSalida.clear();
        txtMinutos.clear();
        txtTotal.clear();
        if (lblResumen != null) lblResumen.setText("Esperando búsqueda...");
    }

    private void mostrarAlerta(String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.show();
    }

    // ============================================================
    // ⬅ VOLVER AL DASHBOARD
    // ============================================================
    public void volverAlDashboard(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/demoparck/dashboard-view.fxml")
            );

            Parent root = loader.load();

            // ❌ ESTA LÍNEA YA NO EXISTE
            // DashboardController controller = loader.getController();
            // controller.cargarDatos();

            Scene scene = new Scene(root);
            scene.getStylesheets().add(
                    getClass().getResource("/styles/dashboard.css").toExternalForm()
            );

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(scene);
            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
