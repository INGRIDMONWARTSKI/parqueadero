package com.example.demoparck.controllers;

import com.example.demoparck.App;
import com.example.demoparck.services.ArduinoService;
import com.example.demoparck.theme.AppTheme;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.controlsfx.control.ToggleSwitch;

public class ParqueaderoController {

    // ================================
    // 🔹 REFERENCIAS A LA VISTA
    // ================================
    @FXML private Label labelEstado;
    @FXML private Pane A1;   // Slot monitoreado por Arduino
    @FXML private ToggleSwitch toggleTema;

    // ================================
    // 🔹 SERVICIO DEL ARDUINO
    // ================================
    private final ArduinoService arduino = new ArduinoService();

    private Boolean ultimoEstado = null; // true = ocupado, false = libre
    private String buffer = "";


    // ================================
    // 🔹 INICIALIZACIÓN
    // ================================
    @FXML
    public void initialize() {

        // Conectar al Arduino
        arduino.conectar("COM3", this::procesarMensajeDesdeArduino);

        // Slot inicia libre
        marcarLibre(A1);

        AppTheme.bindToggleSwitch(toggleTema);
    }


    // ================================
    // 🔹 PROCESAR DATOS DEL ARDUINO
    // ================================
    private void procesarMensajeDesdeArduino(String mensajeCrudo) {

        buffer += mensajeCrudo.replace("\r", "")
                .replace("\n", "")
                .toUpperCase();

        System.out.println("🔹 Buffer: " + buffer);

        Boolean nuevoEstado;

        if (buffer.contains("DESOCUPADO")) {
            nuevoEstado = false;
            buffer = "";
        }
        else if (buffer.contains("OCUPADO")) {
            nuevoEstado = true;
            buffer = "";
        }
        else {
            return; // mensaje incompleto
        }

        if (ultimoEstado != null && ultimoEstado.equals(nuevoEstado)) return;
        ultimoEstado = nuevoEstado;

        Platform.runLater(() -> {
            if (nuevoEstado) {
                mostrarOcupado();
                marcarOcupado(A1);
            } else {
                mostrarLibre();
                marcarLibre(A1);
            }
        });
    }


    // ================================
    // 🔹 ESTADOS GENERALES DEL PARQUEO
    // ================================
    private void mostrarOcupado() {
        labelEstado.setText("PARQUEADERO OCUPADO");
        labelEstado.setStyle("""
                -fx-font-size: 24px;
                -fx-background-color: #d00000;
                -fx-text-fill: white;
                -fx-padding: 20px;
                -fx-background-radius: 12px;
                """);
    }

    private void mostrarLibre() {
        labelEstado.setText("PARQUEADERO LIBRE");
        labelEstado.setStyle("""
                -fx-font-size: 24px;
                -fx-background-color: #1bc37a;
                -fx-text-fill: white;
                -fx-padding: 20px;
                -fx-background-radius: 12px;
                """);
    }


    // ================================
    // 🔹 ESTADO VISUAL DE CUPOS
    // ================================
    private void marcarOcupado(Pane slot) {
        if (slot != null) {
            slot.getStyleClass().remove("slot-libre");
            if (!slot.getStyleClass().contains("slot-ocupado"))
                slot.getStyleClass().add("slot-ocupado");
        }
    }

    private void marcarLibre(Pane slot) {
        if (slot != null) {
            slot.getStyleClass().remove("slot-ocupado");
            if (!slot.getStyleClass().contains("slot-libre"))
                slot.getStyleClass().add("slot-libre");
        }
    }


    // ================================
    // 🔹 BOTÓN "← ATRÁS"
    // ================================
    @FXML
    public void volverAlDashboard(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/demoparck/dashboard-view.fxml")
            );

            Parent root = loader.load();

            Scene scene = new Scene(root);
            com.example.demoparck.theme.AppTheme.applyTo(scene);

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(scene);
            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
