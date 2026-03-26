package com.example.demoparck.controllers;

import com.example.demoparck.App;
import com.example.demoparck.database.DatabaseConnection;
import com.example.demoparck.theme.AppTheme;
import com.example.demoparck.security.RBAC;
import com.example.demoparck.models.Usuario;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.controlsfx.control.ToggleSwitch;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class UsuariosController {

    // ============================================================
    // 🔹 CAMPOS FXML
    // ============================================================
    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtClave;
    @FXML private ComboBox<String> cmbRol;

    @FXML private TableView<Usuario> tablaUsuarios;
    @FXML private TableColumn<Usuario, String> colUsuario;
    @FXML private TableColumn<Usuario, String> colRol;
    @FXML private ToggleSwitch toggleTema;

    private final ObservableList<Usuario> listaUsuarios = FXCollections.observableArrayList();


    // ============================================================
    // 🔹 INITIALIZE
    // ============================================================
    @FXML
    public void initialize() {

        // Configurar columnas de la tabla
        colUsuario.setCellValueFactory(data -> data.getValue().usuarioProperty());
        colRol.setCellValueFactory(data -> data.getValue().rolProperty());
        tablaUsuarios.setItems(listaUsuarios);

        // Configurar roles permitidos según el que está logueado
        configurarRolesPermitidos();

        // Cargar usuarios existentes
        cargarUsuarios();

        // Al hacer clic → cargar datos en el formulario
        tablaUsuarios.setOnMouseClicked(e -> cargarDatosSeleccion());

        AppTheme.bindToggleSwitch(toggleTema);
    }


    // ============================================================
    // 🎯 CONFIGURAR ROLES PERMITIDOS
    // ============================================================
    private void configurarRolesPermitidos() {

        cmbRol.getItems().clear();

        if (App.usuarioActual == null) {
            deshabilitarFormulario("No hay usuario logueado.");
            return;
        }

        String rolActual = App.usuarioActual.getRol().toUpperCase();

        if ("OPERADOR".equals(rolActual)) {
            deshabilitarFormulario("Los OPERADOR no pueden administrar usuarios.");
            return;
        }

        if (!RBAC.puedeGestionarUsuarios()) {
            deshabilitarFormulario("Rol no reconocido.");
            return;
        }

        switch (rolActual) {
            case "SUPER_ADMIN" -> cmbRol.getItems().addAll("ADMIN", "OPERADOR");
            case "ADMIN" -> cmbRol.getItems().add("OPERADOR");
            default -> deshabilitarFormulario("Rol no reconocido.");
        }
    }


    private void deshabilitarFormulario(String mensaje) {
        txtUsuario.setDisable(true);
        txtClave.setDisable(true);
        cmbRol.setDisable(true);
        tablaUsuarios.setDisable(true);
        mostrar(mensaje);
    }


    // ============================================================
    // 🔄 CARGAR USUARIOS DE LA BD
    // ============================================================
    private void cargarUsuarios() {

        listaUsuarios.clear();

        String sql = "SELECT username, password, rol FROM usuarios";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                listaUsuarios.add(new Usuario(
                        rs.getString("username"),
                        rs.getString("password"),
                        rs.getString("rol")
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
            mostrar("Error cargando usuarios.");
        }
    }


    // ============================================================
    // ✏ AL SELECCIONAR UNA FILA, LLENAR EL FORMULARIO
    // ============================================================
    private void cargarDatosSeleccion() {

        Usuario u = tablaUsuarios.getSelectionModel().getSelectedItem();
        if (u == null) return;

        txtUsuario.setText(u.getUsuario());
        txtClave.setText(u.getClave());
        cmbRol.setValue(u.getRol());
    }


    // ============================================================
    // 💾 GUARDAR / ACTUALIZAR USUARIO
    // ============================================================
    @FXML
    private void guardarUsuario() {

        if (!RBAC.puedeGestionarUsuarios()) {
            mostrar("No tienes permisos para gestionar usuarios.");
            return;
        }

        String user = txtUsuario.getText().trim();
        String pass = txtClave.getText().trim();
        String rol = cmbRol.getValue();

        if (user.isEmpty() || pass.isEmpty() || rol == null) {
            mostrar("Complete todos los campos.");
            return;
        }

        if (user.contains(" ")) {
            mostrar("El usuario no puede contener espacios.");
            return;
        }

        if ("SUPER_ADMIN".equalsIgnoreCase(rol)) {
            mostrar("No puedes crear SUPER_ADMIN desde este módulo.");
            return;
        }

        String sql = """
            INSERT INTO usuarios (username, password, rol)
            VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE password = ?, rol = ?;
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, user);
            stmt.setString(2, pass);
            stmt.setString(3, rol);

            stmt.setString(4, pass);
            stmt.setString(5, rol);

            stmt.executeUpdate();

            mostrar("Usuario guardado correctamente.");
            cargarUsuarios();
            limpiar();

        } catch (Exception e) {
            e.printStackTrace();
            mostrar("Error guardando usuario.");
        }
    }


    // ============================================================
    // 🗑 ELIMINAR USUARIO
    // ============================================================
    @FXML
    private void eliminarUsuario() {

        if (!RBAC.puedeGestionarUsuarios()) {
            mostrar("No tienes permisos para eliminar usuarios.");
            return;
        }

        Usuario u = tablaUsuarios.getSelectionModel().getSelectedItem();

        if (u == null) {
            mostrar("Seleccione un usuario para eliminar.");
            return;
        }

        if (App.usuarioActual != null &&
                App.usuarioActual.getUsuario().equalsIgnoreCase(u.getUsuario())) {

            mostrar("No puedes eliminar el usuario con el que estás logueado.");
            return;
        }

        String sql = "DELETE FROM usuarios WHERE username = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, u.getUsuario());
            stmt.executeUpdate();

            mostrar("Usuario eliminado correctamente.");
            cargarUsuarios();
            limpiar();

        } catch (Exception e) {
            e.printStackTrace();
            mostrar("Error eliminando usuario.");
        }
    }


    // ============================================================
    // 🔙 VOLVER AL DASHBOARD
    // ============================================================
    @FXML
    private void volverAlDashboard(javafx.event.ActionEvent event) {

        try {
            FXMLLoader loader = new FXMLLoader(
                    App.class.getResource("dashboard-view.fxml")
            );

            Parent root = loader.load();
            Scene scene = new Scene(root);
            com.example.demoparck.theme.AppTheme.applyTo(scene);

            Stage stage = (Stage)((Node)event.getSource()).getScene().getWindow();
            stage.setScene(scene);
            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    // ============================================================
    // 🔧 UTILIDADES
    // ============================================================
    private void limpiar() {
        txtUsuario.clear();
        txtClave.clear();
        cmbRol.setValue(null);
    }

    private void mostrar(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.show();
    }
}