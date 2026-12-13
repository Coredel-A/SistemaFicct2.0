package bo.edu.uagrm.ficct.api.ocr;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Contratos de /api/ocr (FEAT-DOC-001). No exponen claves de almacenamiento ni rutas. */
public final class OcrDtos {

  private OcrDtos() {}

  /**
   * Estados técnicos del procesamiento (no administrativos). EXTRAIDO es texto candidato pendiente
   * de revisión; solo VALIDADO es buscable.
   */
  public enum Estado {
    PENDIENTE,
    EN_PROCESO,
    EXTRAIDO,
    VALIDADO,
    FALLIDO
  }

  public enum OrigenTexto {
    MOTOR,
    CORRECCION
  }

  /** Máximo técnico de caracteres de una corrección. */
  public static final int TEXTO_MAXIMO = 1_000_000;

  public record Persona(long id, String nombreCompleto) {}

  public record Configuracion(boolean habilitado, List<String> formatos) {}

  public record Resumen(
      long id,
      Estado estado,
      long correspondenciaId,
      String correspondenciaAsunto,
      String correspondenciaReferencia,
      long adjuntoId,
      String documento,
      String formato,
      Instant solicitadoEn,
      Persona solicitadoPor,
      String codigoError) {}

  public record Version(
      int numero, OrigenTexto origen, Instant registradoEn, Persona registradoPor) {}

  public record Segmento(int pagina, int orden, String texto, BigDecimal confianza) {}

  /**
   * Detalle de un procesamiento. {@code texto} es la última versión; {@code segmentos} son los de
   * menor confianza informada por el motor (sin umbral), hasta {@code SEGMENTOS_MOSTRADOS}.
   */
  public record Detalle(
      Resumen resumen,
      String mensajeError,
      String motor,
      Integer paginas,
      Instant iniciadoEn,
      Instant finalizadoEn,
      Instant validadoEn,
      Persona validadoPor,
      Integer versionActual,
      String texto,
      List<Version> versiones,
      List<Segmento> segmentosMenorConfianza,
      int totalSegmentos,
      boolean puedeReprocesar) {}

  /** Adjunto de un oficio con su procesamiento vigente, para elegir qué procesar. */
  public record AdjuntoProcesable(
      long adjuntoId,
      String nombre,
      String formato,
      long tamanoBytes,
      boolean admitido,
      Long procesamientoId,
      Estado estado) {}

  public record SolicitudProcesamiento(@NotNull Long correspondenciaId, @NotNull Long adjuntoId) {}

  public record SolicitudCorreccion(
      @NotNull Integer versionBase, @NotNull @Size(max = TEXTO_MAXIMO) String texto) {}

  public record SolicitudValidacion(@NotNull Integer version) {}
}
