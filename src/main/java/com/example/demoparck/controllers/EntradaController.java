package com.example.demoparck.controllers;

import com.example.demoparck.AppControllerRegistry;
import com.example.demoparck.database.DatabaseConnection;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.print.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// ---- IMPORTS PARA IMPRESIÓN Y CÓDIGO DE BARRAS ----
import java.awt.Graphics2D;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.print.PrintService;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;

public class EntradaController {

    @FXML
    private TextField txtPlaca;

    @FXML
    private TextField txtFechaHora;

    @FXML
    private ComboBox<String> cmbTipoVehiculo;

    @FXML
    private Label lblContador;

    private Timeline timer;
    private long minutosTranscurridos = 0;

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @FXML
    public void initialize() {

        AppControllerRegistry.registrarEntradaController(this);

        // Convertir placa a mayúsculas automáticamente
        txtPlaca.textProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue != null) {
                String upper = newValue.toUpperCase();
                if (!upper.equals(newValue)) {
                    txtPlaca.setText(upper);
                    txtPlaca.positionCaret(upper.length());
                }
            }
        });

        txtFechaHora.setText(LocalDateTime.now().format(FORMATTER));

        if (cmbTipoVehiculo != null && cmbTipoVehiculo.getItems().isEmpty()) {
            cmbTipoVehiculo.getItems().addAll("Carro", "Moto");
        }

        lblContador.setText("0 min - $0");
    }

    // ============================================================
    // ✅ VALIDACIÓN DE PLACAS SEGÚN TIPO
    // Carro → AAA123
    // Moto → AAA12B
    // ============================================================
    private boolean validarPlaca(String placa, String tipoVehiculo) {
        placa = placa.toUpperCase();

        if (tipoVehiculo.equalsIgnoreCase("Carro")) {
            return placa.matches("^[A-Z]{3}[0-9]{3}$");
        }

        if (tipoVehiculo.equalsIgnoreCase("Moto")) {
            return placa.matches("^[A-Z]{3}[0-9]{2}[A-Z]{1}$");
        }

        return false;
    }

    // ============================================================
    // 💾 REGISTRAR ENTRADA (CON VALIDACIÓN)
    // ============================================================
    @FXML
    public void registrarEntrada() {

        String placa = txtPlaca.getText().trim().toUpperCase();
        String tipoVehiculo = cmbTipoVehiculo.getValue();

        // Falta seleccionar tipo
        if (tipoVehiculo == null) {
            javafx.scene.control.Alert alert =
                    new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING);
            alert.setHeaderText("Seleccione el tipo de vehículo");
            alert.setContentText("Debe elegir Carro o Moto.");
            alert.showAndWait();
            return;
        }

        // Validación del formato de placa
        if (!validarPlaca(placa, tipoVehiculo)) {
            javafx.scene.control.Alert alert =
                    new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING);
            alert.setHeaderText("Placa inválida");

            if (tipoVehiculo.equals("Carro")) {
                alert.setContentText("Formato correcto: 3 letras + 3 números (Ejemplo: ABC123)");
            } else {
                alert.setContentText("Formato correcto: 3 letras + 2 números + 1 letra (Ejemplo: ABC12D)");
            }

            alert.showAndWait();
            return;
        }

        // HORA REAL DEL SISTEMA
        String fechaHora = LocalDateTime.now().format(FORMATTER);
        txtFechaHora.setText(fechaHora);

        // Buscar primer puesto libre
        String puestoLibre = obtenerPrimerPuestoLibre(tipoVehiculo);

        if (puestoLibre == null) {
            System.out.println("❌ No hay puestos disponibles para " + tipoVehiculo);
            return;
        }

        String sql = """
        INSERT INTO entradas (placa, tipo, fecha_hora, puesto)
        VALUES (?, ?, ?, ?)
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, placa);
            stmt.setString(2, tipoVehiculo);
            stmt.setString(3, fechaHora);
            stmt.setString(4, puestoLibre);

            stmt.executeUpdate();
            System.out.println("✔ Entrada registrada con éxito");
            System.out.println("🚗 Puesto asignado: " + puestoLibre);

            imprimirTicketEntrada(placa, tipoVehiculo, fechaHora);

            iniciarContador();

            txtPlaca.clear();
            cmbTipoVehiculo.setValue(null);

        } catch (Exception e) {
            System.out.println("❌ Error registrando entrada");
            e.printStackTrace();
        }
    }

    private String obtenerPrimerPuestoLibre(String tipoVehiculo) {

        String prefijo = tipoVehiculo.equalsIgnoreCase("Moto") ? "M" : "C";
        int limite = tipoVehiculo.equalsIgnoreCase("Moto") ? 5 : 20;

        List<String> ocupados = new ArrayList<>();

        String sql = """
        SELECT puesto 
        FROM entradas
        WHERE puesto IS NOT NULL
        AND id NOT IN (SELECT entrada_id FROM salidas)
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) ocupados.add(rs.getString("puesto"));

        } catch (Exception e) {
            e.printStackTrace();
        }

        for (int i = 1; i <= limite; i++) {
            String p = prefijo + String.format("%02d", i);
            if (!ocupados.contains(p)) {
                return p;
            }
        }

        return null;
    }

    private void iniciarContador() {

        System.out.println("🔥 CONTADOR INICIADO");

        minutosTranscurridos = 0;

        if (timer != null) timer.stop();

        long tarifa = obtenerTarifa();

        lblContador.setText("0 min (1h) - $" + tarifa);

        timer = new Timeline(
                new KeyFrame(Duration.seconds(60), e -> {

                    minutosTranscurridos++;

                    long horasCobradas = (long) Math.ceil(minutosTranscurridos / 60.0);
                    if (horasCobradas < 1) horasCobradas = 1;

                    long total = horasCobradas * tarifa;

                    lblContador.setText(minutosTranscurridos + " min (" +
                            horasCobradas + "h) - $" + total);
                })
        );

        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();
    }

    private long obtenerTarifa() {
        String tipo = cmbTipoVehiculo.getValue();
        if (tipo == null) return 3500;

        return tipo.equals("Carro") ? 3500 : 1800;
    }

    public void detenerContador() {
        if (timer != null) {
            timer.stop();
            System.out.println("🛑 Contador detenido desde SalidaController");
        }
    }

    // ============================================================
    // 🎟 IMPRESIÓN TICKET (SIN CAMBIOS)
    // ============================================================
    private void imprimirTicketEntrada(String placa, String tipoVehiculo, String fechaHora) {
        try {
            BufferedImage codigoBarras = generarCodigoBarrasPlaca(placa);

            PrinterJob job = PrinterJob.getPrinterJob();

            PrintService impresoraPos80 = null;
            for (PrintService ps : PrinterJob.lookupPrintServices()) {
                String nombre = ps.getName();

                if (nombre.equalsIgnoreCase("POS-80")
                        || nombre.toLowerCase().contains("pos-80")) {
                    impresoraPos80 = ps;
                    break;
                }
            }

            if (impresoraPos80 == null) {
                System.out.println("❌ No se encontró la impresora POS-80.");
                return;
            }

            job.setPrintService(impresoraPos80);

            PageFormat pf = job.defaultPage();
            Paper paper = new Paper();

            double width80mm = 226.77;
            double height = 600;
            paper.setSize(width80mm, height);
            paper.setImageableArea(0, 0, width80mm, height);

            pf.setPaper(paper);

            job.setPrintable((graphics, pageFormat, pageIndex) -> {
                if (pageIndex > 0) return Printable.NO_SUCH_PAGE;

                Graphics2D g2d = (Graphics2D) graphics;

                int x = 10;
                int y = 25;
                int line = 18;
                int ticketWidth = (int) width80mm - 20;

                // ====== Insertar LOGO en el ticket ======
                try {
                    java.awt.Image logo = javax.imageio.ImageIO.read(
                            getClass().getResource("/img/logo_ticket.png")
                    );

                    // Tamaño ideal para impresoras POS-80
                    int logoWidth = 120;
                    int logoHeight = 60;

                    // Centrado del logo
                    int logoX = x + (ticketWidth - logoWidth) / 2;

                    g2d.drawImage(logo, logoX, y, logoWidth, logoHeight, null);
                    y += logoHeight + 10;

                } catch (Exception ex) {
                    System.out.println("⚠ No se pudo cargar el logo del ticket");
                }


                g2d.setFont(new Font("Monospaced", Font.PLAIN, 11));
                g2d.drawString("--------------------------", x, y);
                y += line;

                g2d.drawString("Placa: " + placa, x, y);
                y += line;

                g2d.drawString("Tipo:  " + tipoVehiculo, x, y);
                y += line;

                g2d.drawString("Fecha/Hora:", x, y);
                y += line;

                g2d.drawString(fechaHora, x, y);
                y += line + 4;

                g2d.drawString("--------------------------", x, y);
                y += line + 10;

                if (codigoBarras != null) {
                    int barcodeX = x + (ticketWidth - codigoBarras.getWidth()) / 2;
                    g2d.drawImage(codigoBarras, barcodeX, y, null);
                    y += codigoBarras.getHeight() + 8;
                }

                g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
                String placaTexto = placa;
                int placaWidth = g2d.getFontMetrics().stringWidth(placaTexto);
                int placaX = x + (ticketWidth - placaWidth) / 2;
                g2d.drawString(placaTexto, placaX, y);
                y += line + 4;

                return Printable.PAGE_EXISTS;
            }, pf);

            job.print();
            System.out.println("✔ Ticket enviado a impresora");

        } catch (Exception e) {
            System.out.println("❌ Error al imprimir");
            e.printStackTrace();
        }
    }

    private BufferedImage generarCodigoBarrasPlaca(String placa) throws WriterException {
        int width = 180;
        int height = 60;

        Code128Writer barcodeWriter = new Code128Writer();
        BitMatrix bitMatrix = barcodeWriter.encode(placa, BarcodeFormat.CODE_128, width, height);

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int color = bitMatrix.get(x, y) ? 0x000000 : 0xFFFFFF;
                image.setRGB(x, y, color);
            }
        }

        return image;
    }

    // ============================================================
    // ⬅ VOLVER AL DASHBOARD
    // ============================================================
    public void volverAlDashboard(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/demoparck/dashboard-view.fxml")
            );
            Parent root = loader.load();

            Scene scene = new Scene(root);
            scene.getStylesheets().add(
                    getClass().getResource("/styles/dashboard.css").toExternalForm()
            );

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(scene);
            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
