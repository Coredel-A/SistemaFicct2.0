package bo.edu.uagrm.ficct.api.documentos;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * Política de carga de adjuntos (DEC-T-002, ADR-012). <strong>Valores iniciales
 * revisables</strong>: 25 MiB por archivo y 100 MiB por registro.
 *
 * <p>{@code cargaHabilitada} es {@code false} por defecto: no se aceptan cargas mientras no estén
 * aprobadas la retención, los respaldos y la restauración (requisito para producción). En
 * desarrollo se habilita con {@code FICCT_ADJUNTOS_CARGA_HABILITADA=true}.
 *
 * @param cargaHabilitada si se aceptan nuevas cargas (la consulta de adjuntos existentes no cambia)
 * @param tamanoMaximo tamaño máximo por archivo
 * @param totalMaximoPorRegistro suma máxima de adjuntos de un mismo registro
 */
@ConfigurationProperties("ficct.adjuntos")
public record PoliticaAdjuntos(
    boolean cargaHabilitada, DataSize tamanoMaximo, DataSize totalMaximoPorRegistro) {

  public PoliticaAdjuntos {
    if (tamanoMaximo == null || tamanoMaximo.toBytes() <= 0) {
      throw new IllegalArgumentException("ficct.adjuntos.tamano-maximo debe ser positivo");
    }
    if (totalMaximoPorRegistro == null
        || totalMaximoPorRegistro.toBytes() < tamanoMaximo.toBytes()) {
      throw new IllegalArgumentException(
          "ficct.adjuntos.total-maximo-por-registro debe ser mayor o igual al tamaño máximo");
    }
  }
}
