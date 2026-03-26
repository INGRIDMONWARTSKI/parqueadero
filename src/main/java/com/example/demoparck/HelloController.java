package com.example.demoparck;

import com.example.demoparck.App;
import javafx.fxml.FXML;

public class HelloController {

    @FXML
    public void goLogin() {
        try {
            App.setRoot("login-view.fxml");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void exitApp() {
        System.exit(0);
    }
}
