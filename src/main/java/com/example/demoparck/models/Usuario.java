package com.example.demoparck.models;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Modelo de Usuario para el sistema NEOPARCK.
 *
 * Campos:
 * - usuario  → nombre de usuario (username en BD)
 * - clave    → contraseña del usuario
 * - rol      → SUPER_ADMIN, ADMIN, OPERADOR
 */
public class Usuario {

    // ============================================================
    // 🔹 PROPIEDADES
    // ============================================================
    private final StringProperty usuario;
    private final StringProperty clave;
    private final StringProperty rol;

    // ============================================================
    // 🔹 CONSTRUCTORES
    // ============================================================
    public Usuario(String usuario, String clave, String rol) {
        this.usuario = new SimpleStringProperty(usuario);
        this.clave = new SimpleStringProperty(clave);
        this.rol = new SimpleStringProperty(rol);
    }

    /** Constructor vacío opcional (útil para formularios o edición futura) */
    public Usuario() {
        this("", "", "");
    }

    // ============================================================
    // 🔹 GETTERS / SETTERS
    // ============================================================
    public String getUsuario() { return usuario.get(); }
    public void setUsuario(String usuario) { this.usuario.set(usuario); }
    public StringProperty usuarioProperty() { return usuario; }

    public String getClave() { return clave.get(); }
    public void setClave(String clave) { this.clave.set(clave); }
    public StringProperty claveProperty() { return clave; }

    public String getRol() { return rol.get(); }
    public void setRol(String rol) { this.rol.set(rol); }
    public StringProperty rolProperty() { return rol; }

    // ============================================================
    // 🔹 MÉTODOS DE VALIDACIÓN O PERMISOS
    // ============================================================
    public boolean esSuperAdmin() {
        return "SUPER_ADMIN".equalsIgnoreCase(getRol());
    }

    public boolean esAdmin() {
        return "ADMIN".equalsIgnoreCase(getRol());
    }

    public boolean esOperador() {
        return "OPERADOR".equalsIgnoreCase(getRol());
    }

    // ============================================================
    // 🔹 REPRESENTACIÓN LEGIBLE
    // ============================================================
    @Override
    public String toString() {
        return "Usuario{" +
                "usuario='" + getUsuario() + '\'' +
                ", rol='" + getRol() + '\'' +
                '}';
    }
}
