package com.example.demoparck.controllers;

import com.example.demoparck.App;
import com.example.demoparck.database.DatabaseConnection;
import com.example.demoparck.theme.AppTheme;
import com.example.demoparck.models.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.controlsfx.control.ToggleSwitch;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class LoginController {

    // ============================================================
    // 🔹 CAMPOS FXML
    // ============================================================
    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtClave;
    @FXML private ToggleSwitch toggleTema;

    // ============================================================
    // 🔹 BOTÓN LOGIN
    // ============================================================
    @FXML
    protected void onLoginClick() {

        String user = txtUsuario.getText().trim();
        String pass = txtClave.getText().trim();

        if (user.isEmpty() || pass.isEmpty()) {
            mostrarAlerta("Debe ingresar usuario y contraseña.");
            return;
        }

        Usuario usuarioEncontrado = autenticarUsuario(user, pass);

        if (usuarioEncontrado == null) {
            mostrarAlerta("Usuario o contraseña incorrectos.");
            return;
        }

        // Guardar el usuario logueado GLOBALMENTE
        App.usuarioActual = usuarioEncontrado;

        System.out.println("✔ Login correcto como: " + usuarioEncontrado.getRol());

        // Cambiar a Dashboard
        App.setRoot("dashboard-view.fxml", null);
    }

    @FXML
    void initialize() {
        AppTheme.bindToggleSwitch(toggleTema);
    }

    // ============================================================
    // 🔹 AUTENTICACIÓN REAL
    // ============================================================
    private Usuario autenticarUsuario(String user, String pass) {

        String sql = "SELECT username, password, rol FROM usuarios WHERE username = ? AND password = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (conn == null) {
                mostrarAlerta("No hay conexión con la base de datos.");
                return null;
            }

            stmt.setString(1, user);
            stmt.setString(2, pass);

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {

                // Campos EXACTOS según la BD
                String usernameBD = rs.getString("username");
                String passwordBD = rs.getString("password");
                String rolBD      = rs.getString("rol");

                return new Usuario(usernameBD, passwordBD, rolBD);
            }

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error autenticando el usuario.");
        }

        return null;
    }

    // ============================================================
    // 🔹 UTILIDAD: ALERTAS
    // ============================================================
    private void mostrarAlerta(String mensaje) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.show();
    }

    // ============================================================
    // 🔹 BOTÓN SALIR
    // ============================================================
    @FXML
    protected void onExitClick() {
        System.exit(0);
    }
}
