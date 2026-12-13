package bo.edu.uagrm.ficct.api.correspondencia;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Contratos de la API de correspondencia (ADR-004: no se exponen tablas ni entidades). */
public final class CorrespondenciaDtos {

  private CorrespondenciaDtos() {}

  /**
   * Alta de un oficio. Además del tipo, el servicio exige los campos mínimos provisionales de
   * {@link CamposMinimos} según la dirección del oficio. La fecha de registro la genera el sistema
   * (no se recibe). Los límites de longitud son técnicos.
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

  /**
   * Reiterativa: siempre emitida y relacionada con el original; no se envía automáticamente. Exige
   * los campos mínimos de un oficio emitido.
   */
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

  /**
   * Corrección de metadatos. {@code cambios} usa los nombres de {@link CampoCorrespondencia}; un
   * valor nulo o vacío deja el campo vacío. {@code version} es la del detalle consultado: si el
   * registro cambió después, la corrección se rechaza para no sobrescribir otro cambio.
   */
  public record SolicitudCorreccion(
      @NotNull Long version,
      @NotBlank @Size(max = 1000) String motivo,
      @NotNull Map<String, String> cambios) {}

  /** Anulación con motivo. Conserva el registro, su historial y sus adjuntos. */
  public record SolicitudAnulacion(
      @NotNull Long version, @NotBlank @Size(max = 1000) String motivo) {}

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
      int adjuntos,
      boolean anulada,
      Persona responsable,
      List<String> camposMinimosFaltantes,
      Coincidencia coincidencia) {

    Resumen con(Coincidencia hallada) {
      return new Resumen(
          id,
          tipo,
          referenciaExterna,
          asunto,
          remitente,
          destinatario,
          fechaDocumento,
          fechaSeguimiento,
          respuestaRegistrada,
          alertaSeguimiento,
          creadoEn,
          adjuntos,
          anulada,
          responsable,
          camposMinimosFaltantes,
          hallada);
    }
  }

  /**
   * Dónde aparece lo buscado dentro de un documento del oficio (CU-26). Solo texto OCR validado por
   * una persona. En el fragmento, las coincidencias van entre ⟦ y ⟧.
   */
  public record Coincidencia(long procesamientoId, String documento, String fragmento) {}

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
      Persona registradoPor,
      List<CambioCampo> cambios) {}

  /** Campo cambiado en una corrección: valor anterior y nuevo (texto o fecha ISO). */
  public record CambioCampo(
      String campo, String etiqueta, String valorAnterior, String valorNuevo) {}

  public record Anulacion(Instant anuladaEn, Persona anuladaPor, String motivo) {}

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
      List<Relacion> relaciones,
      long version,
      Persona responsable,
      Anulacion anulacion,
      List<String> camposMinimosFaltantes) {}

  public record Pagina<T>(List<T> elementos, int pagina, int tamano, long total) {}

  /** Configuración visible para el cliente (formatos y límites vigentes; valores revisables). */
  public record ConfiguracionAdjuntos(
      boolean cargaHabilitada,
      List<String> extensiones,
      long tamanoMaximoBytes,
      long totalMaximoPorRegistroBytes) {}
}
