package com.example.demoparck;

import com.example.demoparck.models.Usuario;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class App extends Application {

    // ============================================================
    // 🔹 VARIABLES GLOBALES
    // ============================================================
    public static Usuario usuarioActual;   // ← NECESARIO PARA ROLES
    private static Stage mainStage;        // ← NECESARIO PARA setRoot CSS
    private static Scene scene;

    public static void setMainStage(Stage mainStage) {
        App.mainStage = mainStage;
    }

    public static Stage getMainStage() {
        return mainStage;
    }

    // ============================================================
    // 🔹 START
    // ============================================================
    @Override
    public void start(Stage stage) throws Exception {
        mainStage = stage;

        FXMLLoader loader = new FXMLLoader(
                App.class.getResource("login-view.fxml")
        );
        Parent root = loader.load();

        scene = new Scene(root);
        stage.setScene(scene);
        stage.show();
    }

    // ============================================================
    // 🔹 CAMBIAR SOLO FXML (SIN CSS)
    // ============================================================
    public static void setRoot(String fxml) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    App.class.getResource(fxml)
            );
            Parent root = loader.load();
            scene.setRoot(root);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ============================================================
    // 🔹 CAMBIAR FXML + CSS (VERSIÓN USADA EN DASHBOARD)
    // ============================================================
    public static void setRoot(String fxml, String cssPath) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    App.class.getResource(fxml)
            );
            Parent root = loader.load();

            Scene newScene = new Scene(root);

            // Aplicar CSS si existe
            if (cssPath != null) {
                newScene.getStylesheets().add(
                        App.class.getResource(cssPath).toExternalForm()
                );
            }

            mainStage.setScene(newScene);
            mainStage.show();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ============================================================
    // 🔹 LOADER PARA OBTENER CONTROLLER ANTES DE MOSTRAR LA VISTA
    // ============================================================
    public static FXMLLoader loadFXMLLoader(String fxml) {
        return new FXMLLoader(App.class.getResource(fxml + ".fxml"));
    }

    public static Parent loadFXML(String fxml) throws Exception {
        FXMLLoader loader = new FXMLLoader(App.class.getResource(fxml + ".fxml"));
        return loader.load();
    }

    // ============================================================
    // 🔹 MAIN
    // ============================================================
    public static void main(String[] args) {
        launch();
    }
}
