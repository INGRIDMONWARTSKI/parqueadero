package com.example.demoparck.security;

import com.example.demoparck.App;

/**
 * RBAC centralizado: define qué puede hacer cada rol.
 * Nota: este proyecto maneja permisos a nivel UI y lógica de controladores (JavaFX).
 */
public final class RBAC {

    private RBAC() {}

    private static String rolActual() {
        if (App.usuarioActual == null || App.usuarioActual.getRol() == null) {
            return "";
        }
        return App.usuarioActual.getRol().toUpperCase();
    }

    public static boolean puedeGestionarUsuarios() {
        String rol = rolActual();
        return "ADMIN".equals(rol) || "SUPER_ADMIN".equals(rol);
    }

    public static boolean puedeVerReportes() {
        String rol = rolActual();
        return "ADMIN".equals(rol) || "SUPER_ADMIN".equals(rol);
    }
}

