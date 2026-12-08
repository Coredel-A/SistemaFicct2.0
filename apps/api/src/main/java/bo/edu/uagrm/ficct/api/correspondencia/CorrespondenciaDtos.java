package bo.edu.uagrm.ficct.api.correspondencia;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contratos de la API de correspondencia (ADR-004: no se exponen tablas ni entidades). */
public final class CorrespondenciaDtos {

  private CorrespondenciaDtos() {}

  /**
   * Alta de un oficio. Solo {@code tipo} es obligatorio: los campos obligatorios por tipo siguen
   * pendientes (FEAT-CORR-001). Los límites de longitud son técnicos.
   */
  public record SolicitudRegistro(
      @NotNull TipoCorrespondencia tipo,
      @Size(max = 200) String referenciaExterna,
      @Size(max = 500) String asunto,
      @Size(max = 4000) String resumen,
      @Size(max = 300) String remitente,
      @Size(max = 300) String destinatario,
      @Size(max = 300) String unidadRelacionada,
      LocalDate fechaDocumento,
      LocalDate fechaRecepcion,
      LocalDate fechaEmision,
      LocalDate fechaSeguimiento) {}

  /** Reiterativa: siempre emitida y relacionada con el original; no se envía automáticamente. */
  public record SolicitudReiterativa(
      @Size(max = 200) String referenciaExterna,
      @Size(max = 500) String asunto,
      @Size(max = 4000) String resumen,
      @Size(max = 300) String destinatario,
      @Size(max = 300) String unidadRelacionada,
      LocalDate fechaDocumento,
      LocalDate fechaEmision,
      LocalDate fechaSeguimiento) {}

  public record SolicitudActuacion(
      @NotBlank @Size(max = 4000) String descripcion, LocalDate fechaActuacion) {}

  /**
   * Respuesta de otra unidad. Se identifica su origen externo (obligatorio) y, si existe, la
   * evidencia: un adjunto de este oficio o un registro de correspondencia recibida.
   */
  public record SolicitudRespuesta(
      @NotBlank @Size(max = 300) String origenExterno,
      @Size(max = 4000) String descripcion,
      LocalDate fechaRespuesta,
      Long adjuntoEvidenciaId,
      Long correspondenciaRespuestaId) {}

  /** Fecha de seguimiento individual; {@code null} la quita. No hay plazo por defecto. */
  public record SolicitudSeguimiento(LocalDate fechaSeguimiento) {}

  public record SolicitudRelacion(@NotNull Long correspondenciaId) {}

  public record Persona(long id, String nombreCompleto) {}

  public record Resumen(
      long id,
      TipoCorrespondencia tipo,
      String referenciaExterna,
      String asunto,
      String remitente,
      String destinatario,
      LocalDate fechaDocumento,
      LocalDate fechaSeguimiento,
      boolean respuestaRegistrada,
      boolean alertaSeguimiento,
      Instant creadoEn,
      int adjuntos) {}

  public record Adjunto(
      long id,
      String nombreOriginal,
      String formato,
      String tipoContenido,
      long tamanoBytes,
      String sha256,
      Instant cargadoEn,
      Persona cargadoPor) {}

  public record Actuacion(
      long id,
      String tipo,
      String tipoEtiqueta,
      LocalDate fechaActuacion,
      String descripcion,
      String origenExterno,
      Long adjuntoId,
      Long correspondenciaRelacionadaId,
      String valorAnterior,
      String valorNuevo,
      Instant registradoEn,
      Persona registradoPor) {}

  /**
   * Relación vista desde un registro: {@code sentido} indica si este registro es el origen
   * ("SALIENTE") o el destino ("ENTRANTE") del vínculo.
   */
  public record Relacion(
      long id,
      TipoRelacion tipo,
      String sentido,
      long correspondenciaId,
      TipoCorrespondencia correspondenciaTipo,
      String correspondenciaAsunto,
      String correspondenciaReferencia,
      Instant registradoEn) {}

  public record Detalle(
      long id,
      TipoCorrespondencia tipo,
      String referenciaExterna,
      String asunto,
      String resumen,
      String remitente,
      String destinatario,
      String unidadRelacionada,
      LocalDate fechaDocumento,
      LocalDate fechaRecepcion,
      LocalDate fechaEmision,
      LocalDate fechaSeguimiento,
      Instant respuestaRegistradaEn,
      boolean alertaSeguimiento,
      Instant creadoEn,
      Persona creadoPor,
      List<Adjunto> adjuntos,
      List<Actuacion> historial,
      List<Relacion> relaciones) {}

  public record Pagina<T>(List<T> elementos, int pagina, int tamano, long total) {}

  /** Configuración visible para el cliente (formatos y límites vigentes; valores revisables). */
  public record ConfiguracionAdjuntos(
      boolean cargaHabilitada,
      List<String> extensiones,
      long tamanoMaximoBytes,
      long totalMaximoPorRegistroBytes) {}
}
