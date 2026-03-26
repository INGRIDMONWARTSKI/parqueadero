package com.example.demoparck.theme;

import com.example.demoparck.App;
import javafx.scene.Scene;
import org.controlsfx.control.ToggleSwitch;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.prefs.Preferences;

/**
 * Tema global claro/oscuro. Persistencia con {@link Preferences} del usuario.
 */
public final class AppTheme {

    private static final String PREF_NODE = "com.example.demoparck.theme";
    private static final String KEY = "appearance";
    private static final String LIGHT = "light";
    private static final String DARK = "dark";

    private static final Preferences PREFS = Preferences.userRoot().node(PREF_NODE);

    /** Evita que el listener del interruptor dispare al sincronizar con la preferencia guardada. */
    private static final AtomicBoolean THEME_TOGGLE_SYNC = new AtomicBoolean(false);

    private AppTheme() {
    }

    /**
     * Enlaza un {@link ToggleSwitch} al tema global: posición según preferencia y cambio inmediato de hoja CSS.
     * Úsalo desde el {@code initialize()} de cada pantalla que tenga interruptor.
     */
    public static void bindToggleSwitch(ToggleSwitch toggle) {
        if (toggle == null) {
            return;
        }
        THEME_TOGGLE_SYNC.set(true);
        try {
            toggle.setSelected(isDark());
        } finally {
            THEME_TOGGLE_SYNC.set(false);
        }
        toggle.selectedProperty().addListener((obs, was, now) -> {
            if (THEME_TOGGLE_SYNC.get()) {
                return;
            }
            setDark(Boolean.TRUE.equals(now));
            Scene sc = toggle.getScene();
            if (sc != null) {
                applyTo(sc);
            }
        });
    }

    public static boolean isDark() {
        return DARK.equalsIgnoreCase(PREFS.get(KEY, LIGHT));
    }

    public static void toggle() {
        PREFS.put(KEY, isDark() ? LIGHT : DARK);
    }

    public static void setDark(boolean dark) {
        PREFS.put(KEY, dark ? DARK : LIGHT);
    }

    /**
     * Reemplaza las hojas de estilo de la escena por el tema activo (sin reiniciar la app).
     */
    public static void applyTo(Scene scene) {
        if (scene == null) {
            return;
        }
        String path = isDark() ? "/styles/dark-theme.css" : "/styles/light-theme.css";
        String url = Objects.requireNonNull(
                App.class.getResource(path),
                "Recurso de tema no encontrado: " + path
        ).toExternalForm();
        var sheets = scene.getStylesheets();
        sheets.removeIf(s ->
                s.contains("/light-theme.css") || s.contains("/dark-theme.css"));
        sheets.add(url);
    }
}
