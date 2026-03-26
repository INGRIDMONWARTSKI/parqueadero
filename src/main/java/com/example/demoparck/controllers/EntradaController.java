package com.example.demoparck.controllers;

import com.example.demoparck.AppControllerRegistry;
import com.example.demoparck.database.DatabaseConnection;
import com.example.demoparck.theme.AppTheme;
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
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.print.PrintService;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;

import org.controlsfx.control.ToggleSwitch;

public class EntradaController {
    // ============================================================
    // 🖨 CONSTANTES DE IMPRESIÓN DE TICKET
    // ============================================================
    private static final double POS80_WIDTH_MM_POINTS = 226.77;
    private static final double POS80_PAGE_HEIGHT_POINTS = 600;
    private static final int TICKET_MARGIN_X = 10;
    private static final int TICKET_INITIAL_Y = 25;
    private static final int TICKET_LINE_HEIGHT = 18;

    @FXML
    private ToggleSwitch toggleTema;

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

        AppTheme.bindToggleSwitch(toggleTema);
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
    // 🎟 IMPRESIÓN TICKET (REFACTOR CONSERVADOR)
    // ============================================================
    private void imprimirTicketEntrada(String placa, String tipoVehiculo, String fechaHora) {
        try {
            // 1) Generación de código de barras
            BufferedImage codigoBarras = generarCodigoBarrasPlaca(placa);

            // 2) Configuración de impresora
            PrinterJob job = PrinterJob.getPrinterJob();
            PrintService impresoraPos80 = buscarImpresoraPos80();

            if (impresoraPos80 == null) {
                System.out.println("❌ No se encontró la impresora POS-80.");
                return;
            }
            job.setPrintService(impresoraPos80);

            // 3) Configuración de papel/formato
            PageFormat pf = crearFormatoPaginaPos80(job);

            // 4) Flujo de impresión en una sola página (sin alterar orden original)
            job.setPrintable((graphics, pageFormat, pageIndex) -> {
                if (pageIndex > 0) return Printable.NO_SUCH_PAGE;

                Graphics2D g2d = (Graphics2D) graphics;
                int ticketWidth = (int) POS80_WIDTH_MM_POINTS - 20;
                int y = TICKET_INITIAL_Y;

                // 4.1) Impresión del logo
                y = imprimirLogoTicket(g2d, y, ticketWidth);
                // 4.2) Impresión de datos del ticket
                y = imprimirDatosTicket(g2d, placa, tipoVehiculo, fechaHora, y);
                // 4.3) Impresión de código de barras
                y = imprimirCodigoBarras(g2d, codigoBarras, y, ticketWidth);
                // 4.4) Impresión de placa
                imprimirPlacaCentrada(g2d, placa, y, ticketWidth);

                return Printable.PAGE_EXISTS;
            }, pf);

            job.print();
            System.out.println("✔ Ticket enviado a impresora");

        } catch (Exception e) {
            System.out.println("❌ Error al imprimir");
            e.printStackTrace();
        }
    }

    // ============================================================
    // 🖨 AUXILIARES DE IMPRESIÓN (MISMA LÓGICA, MÁS ORDEN)
    // ============================================================
    private PrintService buscarImpresoraPos80() {
        for (PrintService ps : PrinterJob.lookupPrintServices()) {
            String nombre = ps.getName();
            if (nombre.equalsIgnoreCase("POS-80")
                    || nombre.toLowerCase().contains("pos-80")) {
                return ps;
            }
        }
        return null;
    }

    private PageFormat crearFormatoPaginaPos80(PrinterJob job) {
        PageFormat pf = job.defaultPage();
        Paper paper = new Paper();
        paper.setSize(POS80_WIDTH_MM_POINTS, POS80_PAGE_HEIGHT_POINTS);
        paper.setImageableArea(0, 0, POS80_WIDTH_MM_POINTS, POS80_PAGE_HEIGHT_POINTS);
        pf.setPaper(paper);
        return pf;
    }

    private int imprimirLogoTicket(Graphics2D g2d, int y, int ticketWidth) {
        try {
            Image logo = cargarLogoTicket();
            if (logo == null) {
                System.out.println("⚠ No se pudo cargar el logo del ticket");
                return y;
            }

            int logoWidth = 120;
            int logoHeight = 60;
            int logoX = TICKET_MARGIN_X + (ticketWidth - logoWidth) / 2;

            g2d.drawImage(logo, logoX, y, logoWidth, logoHeight, null);
            y += logoHeight + 10;

        } catch (Exception ex) {
            System.out.println("⚠ No se pudo cargar el logo del ticket");
        }
        return y;
    }

    private Image cargarLogoTicket() {
        String[] rutasLogo = {
                "/com/example/demoparck/img/logo_ticket.png",
                "/com/img/logo_ticket.png",
                "/com/example/demoparck/img/logo_tiket.png",
                "/com/img/logo_tiket.png"
        };

        for (String ruta : rutasLogo) {
            try {
                java.net.URL recurso = getClass().getResource(ruta);
                if (recurso != null) {
                    BufferedImage original = javax.imageio.ImageIO.read(recurso);
                    if (original != null) {
                        return oscurecerParaImpresion(original);
                    }
                }
            } catch (Exception ignored) {
                // Intentar siguiente ruta sin interrumpir el flujo de impresión
            }
        }
        return null;
    }

    private BufferedImage oscurecerParaImpresion(BufferedImage original) {
        BufferedImage salida = new BufferedImage(
                original.getWidth(),
                original.getHeight(),
                BufferedImage.TYPE_INT_ARGB
        );

        for (int x = 0; x < original.getWidth(); x++) {
            for (int y = 0; y < original.getHeight(); y++) {
                int argb = original.getRGB(x, y);
                int alpha = (argb >> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;

                // Oscurece ~30% para que térmica marque mejor el logo
                r = (int) (r * 0.70);
                g = (int) (g * 0.70);
                b = (int) (b * 0.70);

                int nuevo = (alpha << 24) | (r << 16) | (g << 8) | b;
                salida.setRGB(x, y, nuevo);
            }
        }
        return salida;
    }

    private int imprimirDatosTicket(Graphics2D g2d, String placa, String tipoVehiculo, String fechaHora, int y) {
        // Texto más oscuro/nítido para impresora térmica
        g2d.setColor(Color.BLACK);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.drawString("--------------------------", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.drawString("Placa: " + placa, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.drawString("Tipo:  " + tipoVehiculo, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.drawString("Fecha/Hora:", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.drawString(fechaHora, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT + 4;

        g2d.drawString("--------------------------", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT + 10;
        return y;
    }

    private int imprimirCodigoBarras(Graphics2D g2d, BufferedImage codigoBarras, int y, int ticketWidth) {
        if (codigoBarras != null) {
            int barcodeX = TICKET_MARGIN_X + (ticketWidth - codigoBarras.getWidth()) / 2;
            g2d.drawImage(codigoBarras, barcodeX, y, null);
            y += codigoBarras.getHeight() + 8;
        }
        return y;
    }

    private void imprimirPlacaCentrada(Graphics2D g2d, String placa, int y, int ticketWidth) {
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        int placaWidth = g2d.getFontMetrics().stringWidth(placa);
        int placaX = TICKET_MARGIN_X + (ticketWidth - placaWidth) / 2;
        g2d.drawString(placa, placaX, y);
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
            com.example.demoparck.theme.AppTheme.applyTo(scene);

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(scene);
            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
