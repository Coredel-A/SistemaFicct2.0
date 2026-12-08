package bo.edu.uagrm.ficct.api.correspondencia;

import static bo.edu.uagrm.ficct.api.correspondencia.CampoCorrespondencia.ASUNTO;
import static bo.edu.uagrm.ficct.api.correspondencia.CampoCorrespondencia.DESTINATARIO;
import static bo.edu.uagrm.ficct.api.correspondencia.CampoCorrespondencia.FECHA_EMISION;
import static bo.edu.uagrm.ficct.api.correspondencia.CampoCorrespondencia.FECHA_RECEPCION;
import static bo.edu.uagrm.ficct.api.correspondencia.CampoCorrespondencia.REMITENTE;

import java.util.List;
import java.util.Map;

/**
 * Campos mínimos por dirección del oficio.
 *
 * <p><strong>Criterio provisional</strong> (DEC-F-015 y FEAT-CORR-001, 2026-12-08), sujeto a
 * validación de Secretaría/Dirección; no es una regla institucional aprobada.
 *
 * <ul>
 *   <li>Recibido: asunto, fecha de recepción y origen/remitente.
 *   <li>Emitido: asunto, fecha de emisión y destino/destinatario.
 * </ul>
 *
 * <p>El tipo es obligatorio siempre y la fecha de registro la genera el sistema. El número oficial
 * y el adjunto son opcionales. Se exigen al registrar; los registros anteriores que no los cumplen
 * siguen consultables y se señalan con un indicador derivado.
 */
final class CamposMinimos {

  private static final Map<TipoCorrespondencia, List<CampoCorrespondencia>> POR_TIPO =
      Map.of(
          TipoCorrespondencia.RECIBIDA, List.of(ASUNTO, FECHA_RECEPCION, REMITENTE),
          TipoCorrespondencia.EMITIDA, List.of(ASUNTO, FECHA_EMISION, DESTINATARIO));

  private CamposMinimos() {}

  static List<CampoCorrespondencia> de(TipoCorrespondencia tipo) {
    return POR_TIPO.get(tipo);
  }

  /** Campos mínimos sin valor, según los valores actuales (texto o fecha ISO; nulo si vacío). */
  static List<CampoCorrespondencia> faltantes(
      TipoCorrespondencia tipo, Map<CampoCorrespondencia, String> valores) {
    return de(tipo).stream()
        .filter(c -> valores.get(c) == null || valores.get(c).isBlank())
        .toList();
  }

  static List<String> nombres(List<CampoCorrespondencia> campos) {
    return campos.stream().map(CampoCorrespondencia::nombre).toList();
  }
}
