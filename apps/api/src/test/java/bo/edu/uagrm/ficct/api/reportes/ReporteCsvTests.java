package bo.edu.uagrm.ficct.api.reportes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Celdas del CSV de reportes: separadores, comillas y textos que parecen fórmulas. */
class ReporteCsvTests {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "Semestre 1|Semestre 1",
        "a;b|`\"a;b\"`",
        "dijo \"sí\"|`\"dijo \"\"sí\"\"\"`",
        "=SUMA(A1)|'=SUMA(A1)",
        "-1;x|`\"'-1;x\"`"
      })
  void escapa_y_neutraliza(String valor, String esperado) {
    assertThat(ReporteCsv.celda(valor)).isEqualTo(esperado);
  }
}
