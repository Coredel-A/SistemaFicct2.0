package bo.edu.uagrm.ficct.api.reportes;

import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Cifra;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Columna;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Fila;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Reporte;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Tabla;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Unidad;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Reporte en CSV: una cifra por fila, cada una con su periodo, su fuente y sus fechas. Separado por
 * punto y coma y con coma decimal, para abrirlo en una hoja de cálculo en español.
 */
final class ReporteCsv {

  /** Marca de orden de bytes: sin ella, Excel no reconoce las tildes. */
  private static final char BOM = (char) 0xFEFF;

  private static final String SIN_DATOS = "sin datos";
  private static final DateTimeFormatter FECHA_HORA =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  private final StringBuilder csv = new StringBuilder().append(BOM);
  private final Reporte reporte;
  private final ZoneId zona;

  private ReporteCsv(Reporte reporte, ZoneId zona) {
    this.reporte = reporte;
    this.zona = zona;
  }

  static String de(Reporte reporte, ZoneId zona) {
    return new ReporteCsv(reporte, zona).escribir();
  }

  private String escribir() {
    fila(
        List.of(
            "Área",
            "Cuadro",
            "Categoría",
            "Indicador",
            "Valor",
            "Unidad",
            "Periodo",
            "Fuente",
            "Último registro",
            "Calculado",
            "Observación"));
    for (Cifra c : reporte.cifras()) {
      dato("Resumen", "", c.nombre(), c.valor(), c.unidad(), c.detalle());
    }
    for (Tabla t : reporte.tablas()) {
      for (Fila f : t.filas()) {
        for (int i = 0; i < t.columnas().size(); i++) {
          Columna c = t.columnas().get(i);
          dato(t.titulo(), f.nombre(), c.nombre(), f.valores().get(i), c.unidad(), null);
        }
      }
    }
    return csv.toString();
  }

  private void dato(
      String cuadro,
      String categoria,
      String indicador,
      BigDecimal valor,
      Unidad unidad,
      String detalle) {
    String avisos = String.join(" ", reporte.avisos());
    fila(
        List.of(
            reporte.titulo(),
            cuadro,
            categoria,
            indicador,
            valor == null
                ? SIN_DATOS
                : valor.stripTrailingZeros().toPlainString().replace('.', ','),
            switch (unidad) {
              case CANTIDAD -> "cantidad";
              case PORCENTAJE -> "%";
              case BOLIVIANOS -> "Bs";
            },
            reporte.periodo(),
            reporte.fuente(),
            fecha(reporte.actualizadoEn()),
            fecha(reporte.calculadoEn()),
            detalle == null ? avisos : (detalle + ". " + avisos).strip()));
  }

  private void fila(List<String> celdas) {
    csv.append(celdas.stream().map(ReporteCsv::celda).collect(Collectors.joining(";")))
        .append("\r\n");
  }

  /** Un texto que empiece como fórmula se neutraliza: la hoja de cálculo no debe ejecutarlo. */
  static String celda(String valor) {
    String v = !valor.isEmpty() && "=+-@\t\r".indexOf(valor.charAt(0)) >= 0 ? "'" + valor : valor;
    return v.chars().anyMatch(c -> c == ';' || c == '"' || c == '\n' || c == '\r')
        ? '"' + v.replace("\"", "\"\"") + '"'
        : v;
  }

  private String fecha(Instant instante) {
    return instante == null ? SIN_DATOS : FECHA_HORA.format(instante.atZone(zona));
  }
}
