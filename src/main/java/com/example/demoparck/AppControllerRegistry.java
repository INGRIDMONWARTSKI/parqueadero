package com.example.demoparck;

import com.example.demoparck.controllers.EntradaController;

public class AppControllerRegistry {

    private static EntradaController entradaController;

    public static void registrarEntradaController(EntradaController controller) {
        entradaController = controller;
    }

    public static EntradaController getEntradaController() {
        return entradaController;
    }
}
