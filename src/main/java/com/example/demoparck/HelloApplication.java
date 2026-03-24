package com.example.demoparck;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class HelloApplication extends Application {

    @Override
    public void start(Stage stage) {

        try {
            // 🔵 Guardar el Stage principal para toda la app
            App.setMainStage(stage);

            // 🔵 Cargar vista de login
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("login-view.fxml")
            );

            Scene scene = new Scene(loader.load());

            // 🔵 Aplicar CSS del login
            scene.getStylesheets().add(
                    HelloApplication.class.getResource("/styles/login.css").toExternalForm()
            );

            // 🔵 Configurar ventana
            stage.setTitle("Sistema de Parqueadero – Login");
            stage.setResizable(true);
            stage.setScene(scene);
            stage.show();

        } catch (Exception e) {
            System.out.println("❌ ERROR al iniciar la aplicación:");
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        launch();
    }
}
