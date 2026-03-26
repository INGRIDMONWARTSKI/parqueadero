package com.example.demoparck.controllers;

import com.example.demoparck.database.DatabaseConnection;
import com.example.demoparck.security.RBAC;
import com.example.demoparck.theme.AppTheme;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.controlsfx.control.ToggleSwitch;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;


import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ReportesController {

    // ============================================================
    // 🔹 FXML – FILTROS
    // ============================================================
    @FXML private DatePicker fechaInicio;
    @FXML private DatePicker fechaFin;
    @FXML private ToggleSwitch toggleTema;

    // ============================================================
    // 🔹 FXML – TABLA DE REPORTE
    // ============================================================
    @FXML private TableView<Reporte> tablaReportes;
    @FXML private TableColumn<Reporte, String> colPlaca;
    @FXML private TableColumn<Reporte, String> colEntrada;
    @FXML private TableColumn<Reporte, String> colSalida;
    @FXML private TableColumn<Reporte, String> colTotal;

    private final ObservableList<Reporte> listaReportes = FXCollections.observableArrayList();

    // ============================================================
    // 🔹 MINI RESUMEN BÁSICO
    // ============================================================
    @FXML private Label lblTotalRecaudo;
    @FXML private Label lblVehiculos;
    @FXML private Label lblPromedio;

    // ============================================================
    // 🔹 ESTADÍSTICAS (CARDS)
    // ============================================================
    @FXML private Label lblTotalGenerado;
    @FXML private Label lblTipoFrecuente;
    @FXML private Label lblPromedioTiempo;
    @FXML private Label lblPlacaFrecuente;

    // ============================================================
    // 🔹 GRÁFICOS
    // ============================================================
    @FXML private BarChart<String, Number> barChart;       // Dentro vs Salidos
    @FXML private LineChart<String, Number> lineChart;     // Vehículos por día
    @FXML private BarChart<String, Number> graficoGanancias; // Ingresos por día
    @FXML private PieChart pieVehiculos;

    // ============================================================
    // 🔹 FORMATEO DE FECHAS
    // ============================================================
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ============================================================
    // 🔹 INITIALIZE
    // ============================================================
    @FXML
    public void initialize() {

        // Configurar columnas
        colPlaca.setCellValueFactory(data -> data.getValue().placaProperty());
        colEntrada.setCellValueFactory(data -> data.getValue().entradaProperty());
        colSalida.setCellValueFactory(data -> data.getValue().salidaProperty());
        colTotal.setCellValueFactory(data -> data.getValue().totalProperty());

        tablaReportes.setItems(listaReportes);

        // Valores iniciales
        lblTotalRecaudo.setText("$ 0");
        lblVehiculos.setText("0");
        lblPromedio.setText("$ 0");

        lblTotalGenerado.setText("$ 0");
        lblTipoFrecuente.setText("--");
        lblPromedioTiempo.setText("0 min");
        lblPlacaFrecuente.setText("--");

        if (!RBAC.puedeVerReportes()) {
            // Bloqueo por lógica: aunque el botón no se muestre desde Dashboard,
            // también protegemos el acceso directo a esta vista.
            if (fechaInicio != null) fechaInicio.setDisable(true);
            if (fechaFin != null) fechaFin.setDisable(true);
            if (tablaReportes != null) tablaReportes.setDisable(true);
            if (barChart != null) barChart.setDisable(true);
            if (lineChart != null) lineChart.setDisable(true);
            if (graficoGanancias != null) graficoGanancias.setDisable(true);
            if (pieVehiculos != null) pieVehiculos.setDisable(true);
            mostrarAlerta("No tienes permisos para ver reportes.");
        }

        AppTheme.bindToggleSwitch(toggleTema);
    }

    // ============================================================
    // 🔍 BUSCAR REPORTE POR RANGO DE FECHAS
    // ============================================================
    @FXML
    private void buscarReportes() {

        if (!RBAC.puedeVerReportes()) {
            mostrarAlerta("No tienes permisos para ver reportes.");
            return;
        }

        listaReportes.clear();

        LocalDate fi = fechaInicio.getValue();
        LocalDate ff = fechaFin.getValue();

        if (fi == null || ff == null) {
            mostrarAlerta("Seleccione un rango de fechas.");
            return;
        }

        if (ff.isBefore(fi)) {
            mostrarAlerta("La fecha fin no puede ser menor que la fecha inicio.");
            return;
        }

        LocalDateTime inicio = fi.atStartOfDay();
        LocalDateTime fin = ff.atTime(23, 59, 59);

        String sql = """
                SELECT placa, hora_entrada, hora_salida, total
                FROM salidas
                WHERE hora_salida BETWEEN ? AND ?
                ORDER BY hora_salida
                """;

        BigDecimal totalRecaudo = BigDecimal.ZERO;
        int conteoVehiculos = 0;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setTimestamp(1, Timestamp.valueOf(inicio));
            stmt.setTimestamp(2, Timestamp.valueOf(fin));

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {

                Timestamp tsEntrada = rs.getTimestamp("hora_entrada");
                Timestamp tsSalida  = rs.getTimestamp("hora_salida");
                BigDecimal totalBD  = rs.getBigDecimal("total");

                String entradaStr = tsEntrada.toLocalDateTime().format(FORMATTER);
                String salidaStr  = tsSalida.toLocalDateTime().format(FORMATTER);
                String totalStr   = "$ " + totalBD.toPlainString();

                listaReportes.add(new Reporte(
                        rs.getString("placa"),
                        entradaStr,
                        salidaStr,
                        totalStr
                ));

                totalRecaudo = totalRecaudo.add(totalBD);
                conteoVehiculos++;
            }

            actualizarResumenBasico(totalRecaudo, conteoVehiculos);

            cargarEstadisticas(inicio, fin);
            cargarGraficoGanancias(inicio, fin);
            cargarPieVehiculos(inicio, fin);
            cargarGraficoDentroVsFuera(inicio, fin);
            cargarGraficoVehiculosPorDia(inicio, fin);

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error cargando datos desde MySQL.");
        }
    }

    // ============================================================
    // 📌 RESUMEN (TOTAL, CANTIDAD, PROMEDIO)
    // ============================================================
    private void actualizarResumenBasico(BigDecimal totalRecaudo, int vehiculos) {

        lblTotalRecaudo.setText("$ " + totalRecaudo);

        lblVehiculos.setText(String.valueOf(vehiculos));

        BigDecimal promedio = vehiculos == 0
                ? BigDecimal.ZERO
                : totalRecaudo.divide(BigDecimal.valueOf(vehiculos), 0, RoundingMode.HALF_UP);

        lblPromedio.setText("$ " + promedio);
    }

    // ============================================================
    // 📊 ESTADÍSTICAS – CARDS
    // ============================================================
    private void cargarEstadisticas(LocalDateTime inicio, LocalDateTime fin) {
        try (Connection conn = DatabaseConnection.getConnection()) {

            // Total generado en el rango
            try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT SUM(total) AS total
                FROM salidas
                WHERE hora_salida BETWEEN ? AND ?""")) {

                stmt.setTimestamp(1, Timestamp.valueOf(inicio));
                stmt.setTimestamp(2, Timestamp.valueOf(fin));

                ResultSet rs = stmt.executeQuery();

                BigDecimal total = BigDecimal.ZERO;
                if (rs.next() && rs.getBigDecimal("total") != null) {
                    total = rs.getBigDecimal("total");
                }

                lblTotalGenerado.setText("$ " + total);
            }

            // Tipo más frecuente
            try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT e.tipo, COUNT(*) AS cantidad
                FROM entradas e
                JOIN salidas s ON s.entrada_id = e.id
                WHERE s.hora_salida BETWEEN ? AND ?
                GROUP BY e.tipo
                ORDER BY cantidad DESC
                LIMIT 1""")) {

                stmt.setTimestamp(1, Timestamp.valueOf(inicio));
                stmt.setTimestamp(2, Timestamp.valueOf(fin));

                ResultSet rs = stmt.executeQuery();

                lblTipoFrecuente.setText(rs.next() ? rs.getString("tipo") : "--");
            }

            // Promedio de tiempo
            try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT AVG(minutos) AS promedio
                FROM salidas
                WHERE hora_salida BETWEEN ? AND ?""")) {

                stmt.setTimestamp(1, Timestamp.valueOf(inicio));
                stmt.setTimestamp(2, Timestamp.valueOf(fin));

                ResultSet rs = stmt.executeQuery();

                double prom = rs.next() ? rs.getDouble("promedio") : 0;
                lblPromedioTiempo.setText(String.format("%.0f min", prom));
            }

            // Placa más frecuente
            try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT placa, COUNT(*) AS veces
                FROM salidas
                WHERE hora_salida BETWEEN ? AND ?
                GROUP BY placa
                ORDER BY veces DESC
                LIMIT 1""")) {

                stmt.setTimestamp(1, Timestamp.valueOf(inicio));
                stmt.setTimestamp(2, Timestamp.valueOf(fin));

                ResultSet rs = stmt.executeQuery();

                lblPlacaFrecuente.setText(rs.next() ? rs.getString("placa") : "--");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ============================================================
    // 📊 GRAFICO – INGRESOS POR DÍA
    // ============================================================
    private void cargarGraficoGanancias(LocalDateTime inicio, LocalDateTime fin) {

        graficoGanancias.getData().clear();

        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        serie.setName("Ingresos diarios");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                SELECT DATE(hora_salida) AS fecha, SUM(total) AS totalDia
                FROM salidas
                WHERE hora_salida BETWEEN ? AND ?
                GROUP BY DATE(hora_salida)
                ORDER BY fecha""")) {

            stmt.setTimestamp(1, Timestamp.valueOf(inicio));
            stmt.setTimestamp(2, Timestamp.valueOf(fin));

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                serie.getData().add(new XYChart.Data<>(
                        rs.getString("fecha"),
                        rs.getDouble("totalDia")
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        graficoGanancias.getData().add(serie);
    }

    // ============================================================
    // 🥧 PIE CHART – CARRO VS MOTO
    // ============================================================
    private void cargarPieVehiculos(LocalDateTime inicio, LocalDateTime fin) {

        pieVehiculos.getData().clear();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                SELECT e.tipo, COUNT(*) AS cantidad
                FROM entradas e
                JOIN salidas s ON s.entrada_id = e.id
                WHERE s.hora_salida BETWEEN ? AND ?
                GROUP BY e.tipo""")) {

            stmt.setTimestamp(1, Timestamp.valueOf(inicio));
            stmt.setTimestamp(2, Timestamp.valueOf(fin));

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                pieVehiculos.getData().add(new PieChart.Data(
                        rs.getString("tipo"),
                        rs.getInt("cantidad")
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ============================================================
    // 📊 GRAFICO – DENTRO VS SALIDOS
    // ============================================================
    private void cargarGraficoDentroVsFuera(LocalDateTime inicio, LocalDateTime fin) {

        barChart.getData().clear();

        int carrosDentro = 0, motosDentro = 0;
        int carrosSalidos = 0, motosSalidos = 0;

        try (Connection conn = DatabaseConnection.getConnection()) {

            // Dentro actualmente
            try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT tipo, COUNT(*) AS c
                FROM entradas e
                LEFT JOIN salidas s ON e.id = s.entrada_id
                WHERE s.id IS NULL
                GROUP BY tipo""");
                 ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {
                    if ("CARRO".equalsIgnoreCase(rs.getString("tipo"))) carrosDentro = rs.getInt("c");
                    if ("MOTO".equalsIgnoreCase(rs.getString("tipo"))) motosDentro = rs.getInt("c");
                }
            }

            // Salidos en rango
            try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT e.tipo, COUNT(*) AS c
                FROM entradas e
                JOIN salidas s ON e.id = s.entrada_id
                WHERE s.hora_salida BETWEEN ? AND ?
                GROUP BY e.tipo""")) {

                stmt.setTimestamp(1, Timestamp.valueOf(inicio));
                stmt.setTimestamp(2, Timestamp.valueOf(fin));

                ResultSet rs = stmt.executeQuery();

                while (rs.next()) {
                    if ("CARRO".equalsIgnoreCase(rs.getString("tipo"))) carrosSalidos = rs.getInt("c");
                    if ("MOTO".equalsIgnoreCase(rs.getString("tipo"))) motosSalidos = rs.getInt("c");
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        XYChart.Series<String, Number> serieDentro = new XYChart.Series<>();
        serieDentro.setName("Dentro");
        serieDentro.getData().add(new XYChart.Data<>("Carros", carrosDentro));
        serieDentro.getData().add(new XYChart.Data<>("Motos", motosDentro));

        XYChart.Series<String, Number> serieSalidos = new XYChart.Series<>();
        serieSalidos.setName("Salidos");
        serieSalidos.getData().add(new XYChart.Data<>("Carros", carrosSalidos));
        serieSalidos.getData().add(new XYChart.Data<>("Motos", motosSalidos));

        barChart.getData().addAll(serieDentro, serieSalidos);
    }

    // ============================================================
    // 📈 GRAFICO – VEHÍCULOS POR DÍA
    // ============================================================
    private void cargarGraficoVehiculosPorDia(LocalDateTime inicio, LocalDateTime fin) {

        lineChart.getData().clear();

        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        serie.setName("Vehículos por día");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                SELECT DATE(hora_entrada) AS fecha, COUNT(*) AS c
                FROM entradas
                WHERE hora_entrada BETWEEN ? AND ?
                GROUP BY DATE(hora_entrada)
                ORDER BY fecha""")) {

            stmt.setTimestamp(1, Timestamp.valueOf(inicio));
            stmt.setTimestamp(2, Timestamp.valueOf(fin));

            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                serie.getData().add(new XYChart.Data<>(
                        rs.getString("fecha"),
                        rs.getInt("c")
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        lineChart.getData().add(serie);
    }

    // ============================================================
    // 📤 EXPORTAR – PDF
    // ============================================================
    // ============================================================
    // 📤 EXPORTAR – EXCEL
    // ============================================================
    @FXML
    public void exportarExcel() {

        if (!RBAC.puedeVerReportes()) {
            mostrarAlerta("No tienes permisos para exportar reportes.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Guardar Excel");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel", "*.xlsx"));
        File file = chooser.showSaveDialog(null);
        if (file == null) return;

        try (Workbook libro = new XSSFWorkbook()) {

            Sheet hoja = libro.createSheet("Reportes");

            // encabezados
            Row header = (Row) hoja.createRow(0);
            header.createCell(0).setCellValue("Placa");
            header.createCell(1).setCellValue("Entrada");
            header.createCell(2).setCellValue("Salida");
            header.createCell(3).setCellValue("Total");

            int fila = 1;

            for (Reporte r : tablaReportes.getItems()) {

                Row row = (Row) hoja.createRow(fila++);
                row.createCell(0).setCellValue(r.getPlaca());
                row.createCell(1).setCellValue(r.getEntrada());
                row.createCell(2).setCellValue(r.getSalida());
                row.createCell(3).setCellValue(r.getTotal());
            }

            FileOutputStream out = new FileOutputStream(file);
            libro.write(out);
            out.close();

            mostrarAlerta("Excel exportado ✔");

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error al exportar Excel.");
        }
    }

    // ============================================================
    // 🔔 ALERTA
    // ============================================================
    private void mostrarAlerta(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.show();
    }

    // ============================================================
    // ⬅ VOLVER AL DASHBOARD
    // ============================================================
    @FXML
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