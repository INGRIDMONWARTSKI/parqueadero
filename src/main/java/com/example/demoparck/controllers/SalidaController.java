package com.example.demoparck.controllers;

import com.example.demoparck.AppControllerRegistry;
import com.example.demoparck.database.DatabaseConnection;
import com.example.demoparck.theme.AppTheme;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.controlsfx.control.ToggleSwitch;

import javax.print.PrintService;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterJob;
import java.awt.image.BufferedImage;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class SalidaController {
    // ============================================================
    // 🖨 CONSTANTES DE IMPRESIÓN DE TICKET
    // ============================================================
    private static final double POS80_WIDTH_MM_POINTS = 226.77;
    private static final double POS80_PAGE_HEIGHT_POINTS = 700;
    private static final int TICKET_MARGIN_X = 10;
    private static final int TICKET_INITIAL_Y = 25;
    private static final int TICKET_LINE_HEIGHT = 18;

    // ============================================================
    // 🔹 CAMPOS FXML
    // ============================================================
    @FXML private TextField txtPlaca;
    @FXML private TextField txtHoraEntrada;
    @FXML private TextField txtHoraSalida;
    @FXML private TextField txtMinutos;
    @FXML private TextField txtTotal;
    @FXML private ToggleSwitch toggleTema;

    // Card 3D de resumen
    @FXML private Label lblResumen;   // ← nuevo label en la vista

    // ============================================================
    // 🔹 VARIABLES GLOBALES
    // ============================================================
    private Integer entradaIdActual = null;
    private LocalDateTime horaEntradaActual = null;
    private LocalDateTime horaSalidaActual = null;

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ============================================================
    // 🔹 INITIALIZE
    // ============================================================
    @FXML
    public void initialize() {

        // Convertir placa a mayúsculas automáticamente
        txtPlaca.textProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue != null) {
                String up = newValue.toUpperCase();
                if (!up.equals(newValue)) {
                    txtPlaca.setText(up);
                    txtPlaca.positionCaret(up.length());
                }
            }
        });

        // Buscar con ENTER
        txtPlaca.setOnAction(e -> buscarVehiculo());
        txtPlaca.requestFocus();

        if (lblResumen != null) {
            lblResumen.setText("Esperando búsqueda...");
        }

        AppTheme.bindToggleSwitch(toggleTema);
    }

    // ============================================================
    // 🔍 BUSCAR VEHÍCULO
    // ============================================================
    @FXML
    public void buscarVehiculo() {

        String placa = txtPlaca.getText().trim();

        if (placa.isEmpty()) {
            mostrarAlerta("Debe ingresar una placa.");
            return;
        }

        String sql = """
            SELECT e.id, e.fecha_hora, e.tipo
            FROM entradas e
            LEFT JOIN salidas s ON s.entrada_id = e.id
            WHERE e.placa = ? AND s.id IS NULL
            ORDER BY e.fecha_hora DESC
            LIMIT 1
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, placa);
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) {
                mostrarAlerta("No hay una entrada pendiente para esta placa.");
                limpiarCampos();
                return;
            }

            // ID
            entradaIdActual = rs.getInt("id");

            // Tipo de vehículo
            String tipoVehiculo = rs.getString("tipo");
            if (tipoVehiculo == null) tipoVehiculo = "Carro";

            // Hora entrada REAL desde BD (como String para evitar zonas horarias raras)
            String fechaEntradaStr = rs.getString("fecha_hora");
            horaEntradaActual = LocalDateTime.parse(fechaEntradaStr, FORMATTER);
            txtHoraEntrada.setText(fechaEntradaStr);

            // Hora salida REAL
            horaSalidaActual = LocalDateTime.now();
            txtHoraSalida.setText(horaSalidaActual.format(FORMATTER));

            // Cálculo del tiempo
            long minutos = Duration.between(horaEntradaActual, horaSalidaActual).toMinutes();
            if (minutos < 0) minutos = 0;

            // HORAS COBRADAS
            long horasCobradas = (long) Math.ceil(minutos / 60.0);
            if (horasCobradas < 1) horasCobradas = 1;

            // TARIFA SEGÚN TIPO
            long tarifa = tipoVehiculo.equals("Moto") ? 1800 : 3500;

            long total = horasCobradas * tarifa;

            txtMinutos.setText(minutos + " min (" + horasCobradas + "h)");
            txtTotal.setText("$ " + total);

            if (lblResumen != null) {
                lblResumen.setText(
                        "Placa " + placa +
                                " · " + tipoVehiculo +
                                " · " + minutos + " min (" + horasCobradas + "h)" +
                                " · $" + total
                );
            }

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error al buscar el vehículo.");
        }
    }

    // ============================================================
    // 💾 REGISTRAR SALIDA
    // ============================================================
    @FXML
    public void registrarSalida() {

        if (entradaIdActual == null || horaEntradaActual == null || horaSalidaActual == null) {
            mostrarAlerta("Debe buscar primero un vehículo.");
            return;
        }

        String placa = txtPlaca.getText().trim();

        // Diferencia en minutos
        long minutos = Duration.between(horaEntradaActual, horaSalidaActual).toMinutes();
        if (minutos < 0) minutos = 0;

        // Horas cobradas
        long horasCobradas = (long) Math.ceil(minutos / 60.0);
        if (horasCobradas < 1) horasCobradas = 1;

        // Obtener el tipo de vehículo desde entradas
        String tipoVehiculo = obtenerTipoVehiculo(entradaIdActual);
        long tarifa = tipoVehiculo.equals("Moto") ? 1800 : 3500;

        long total = horasCobradas * tarifa;

        String sql = """
            INSERT INTO salidas (entrada_id, placa, hora_entrada, hora_salida, minutos, total)
            VALUES (?, ?, ?, ?, ?, ?)
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, entradaIdActual);
            stmt.setString(2, placa);
            stmt.setTimestamp(3, Timestamp.valueOf(horaEntradaActual));
            stmt.setTimestamp(4, Timestamp.valueOf(horaSalidaActual));
            stmt.setLong(5, minutos);
            stmt.setBigDecimal(6, new java.math.BigDecimal(total));

            stmt.executeUpdate();

            // Imprimir ticket de salida (sin bloquear el flujo de guardado)
            imprimirTicketSalida(
                    placa,
                    tipoVehiculo,
                    horaEntradaActual.format(FORMATTER),
                    horaSalidaActual.format(FORMATTER),
                    minutos,
                    horasCobradas,
                    total
            );

            // Detener contador de EntradaController
            detenerContadorEnEntrada();

            mostrarAlerta("Salida registrada correctamente.");

            limpiarCampos();
            entradaIdActual = null;
            horaEntradaActual = null;
            horaSalidaActual = null;

            txtPlaca.requestFocus();

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error registrando la salida.");
        }
    }

    // Obtener tipo de vehículo desde la tabla entradas
    private String obtenerTipoVehiculo(int entradaId) {
        String sql = "SELECT tipo FROM entradas WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, entradaId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                String tipo = rs.getString("tipo");
                if (tipo != null) return tipo;
            }
        } catch (Exception ignored) {}
        return "Carro"; // default
    }

    // ============================================================
    // 🔴 DETENER CONTADOR DE ENTRADA
    // ============================================================
    private void detenerContadorEnEntrada() {
        try {
            EntradaController entradaController = AppControllerRegistry.getEntradaController();
            if (entradaController != null) entradaController.detenerContador();
        } catch (Exception e) {
            System.out.println("⚠ No se pudo detener el contador.");
        }
    }

    // ============================================================
    // 🧹 UTILIDADES
    // ============================================================
    private void limpiarCampos() {
        txtPlaca.clear();
        txtHoraEntrada.clear();
        txtHoraSalida.clear();
        txtMinutos.clear();
        txtTotal.clear();
        if (lblResumen != null) lblResumen.setText("Esperando búsqueda...");
    }

    private void mostrarAlerta(String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.show();
    }

    // ============================================================
    // 🎟 IMPRESIÓN TICKET DE SALIDA
    // ============================================================
    private void imprimirTicketSalida(
            String placa,
            String tipoVehiculo,
            String horaEntrada,
            String horaSalida,
            long minutos,
            long horasCobradas,
            long total
    ) {
        try {
            PrinterJob job = PrinterJob.getPrinterJob();
            PrintService impresoraPos80 = buscarImpresoraPos80();

            if (impresoraPos80 == null) {
                System.out.println("❌ No se encontró la impresora POS-80 para ticket de salida.");
                return;
            }
            job.setPrintService(impresoraPos80);

            PageFormat pf = crearFormatoPaginaPos80(job);

            job.setPrintable((graphics, pageFormat, pageIndex) -> {
                if (pageIndex > 0) return Printable.NO_SUCH_PAGE;

                Graphics2D g2d = (Graphics2D) graphics;
                int ticketWidth = (int) POS80_WIDTH_MM_POINTS - 20;
                int y = TICKET_INITIAL_Y;

                y = imprimirLogoTicket(g2d, y, ticketWidth);
                y = imprimirEncabezadoSalida(g2d, y);
                y = imprimirDatosSalida(g2d, placa, tipoVehiculo, horaEntrada, horaSalida, minutos, horasCobradas, total, y);
                imprimirPieSalida(g2d, y);

                return Printable.PAGE_EXISTS;
            }, pf);

            job.print();
            System.out.println("✔ Ticket de salida enviado a impresora");

        } catch (Exception e) {
            System.out.println("❌ Error al imprimir ticket de salida");
            e.printStackTrace();
        }
    }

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
                System.out.println("⚠ No se pudo cargar el logo del ticket de salida");
                return y;
            }

            int logoWidth = 120;
            int logoHeight = 60;
            int logoX = TICKET_MARGIN_X + (ticketWidth - logoWidth) / 2;

            g2d.drawImage(logo, logoX, y, logoWidth, logoHeight, null);
            y += logoHeight + 10;
        } catch (Exception ex) {
            System.out.println("⚠ No se pudo dibujar el logo del ticket de salida");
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
                    if (original != null) return oscurecerParaImpresion(original);
                }
            } catch (Exception ignored) {
                // Intentar siguiente ruta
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

                r = (int) (r * 0.70);
                g = (int) (g * 0.70);
                b = (int) (b * 0.70);

                int nuevo = (alpha << 24) | (r << 16) | (g << 8) | b;
                salida.setRGB(x, y, nuevo);
            }
        }
        return salida;
    }

    private int imprimirEncabezadoSalida(Graphics2D g2d, int y) {
        g2d.setColor(Color.BLACK);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.drawString("      TICKET DE SALIDA", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;
        g2d.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g2d.drawString("--------------------------", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;
        return y;
    }

    private int imprimirDatosSalida(
            Graphics2D g2d,
            String placa,
            String tipoVehiculo,
            String horaEntrada,
            String horaSalida,
            long minutos,
            long horasCobradas,
            long total,
            int y
    ) {
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.drawString("Placa: " + placa, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g2d.drawString("Tipo:  " + tipoVehiculo, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.drawString("Entrada:", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;
        g2d.drawString(horaEntrada, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.drawString("Salida:", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;
        g2d.drawString(horaSalida, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.drawString("Tiempo: " + minutos + " min (" + horasCobradas + "h)", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;

        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.drawString("TOTAL: $" + total, TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT + 6;

        g2d.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g2d.drawString("--------------------------", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;
        return y;
    }

    private void imprimirPieSalida(Graphics2D g2d, int y) {
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.drawString("   Gracias por su visita", TICKET_MARGIN_X, y);
        y += TICKET_LINE_HEIGHT;
        g2d.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g2d.drawString("        ¡Vuelva pronto!", TICKET_MARGIN_X, y);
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

            // ❌ ESTA LÍNEA YA NO EXISTE
            // DashboardController controller = loader.getController();
            // controller.cargarDatos();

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
