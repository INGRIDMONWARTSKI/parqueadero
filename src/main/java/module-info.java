module com.example.demoparck {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.controlsfx.controls;
    requires java.prefs;
    requires java.sql;
    requires java.desktop;
    requires com.google.zxing;
    requires com.fazecast.jSerialComm;
    requires com.github.librepdf.openpdf;
    requires org.apache.poi.poi;
    requires org.apache.poi.ooxml;

    // Abrir paquetes para carga dinámica de Controladores FXML
    opens com.example.demoparck to javafx.fxml;
    opens com.example.demoparck.controllers to javafx.fxml;

    // Exportar paquetes para que otros módulos los vean
    exports com.example.demoparck;
    exports com.example.demoparck.controllers;
    exports com.example.demoparck.models;
    opens com.example.demoparck.models to javafx.fxml;
}
