package bo.edu.uagrm.ficct.api.solicitudes;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Contratos de la API de solicitudes estudiantiles y casos especiales (ADR-004: no se exponen
 * tablas). Los límites de longitud y rango son técnicos, no reglas institucionales.
 */
public final class SolicitudDtos {

  private SolicitudDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  // ---------- catálogo ----------

  public record TipoTramite(
      String codigo, String nombre, boolean casoEspecial, boolean habilitado, String nota) {}

  public enum OrigenRequisito {
    /** Requisito universitario base (instancia universitaria responsable). */
    BASE,
    /** Requisito local de la oficina. */
    LOCAL
  }

  public record Requisito(int orden, String descripcion, OrigenRequisito origen) {}

  public record VersionRequisitos(
      long id,
      String tipoTramite,
      int numero,
      String fuente,
      LocalDate vigenteDesde,
      String observacion,
      Instant registradoEn,
      Persona registradoPor,
      List<Requisito> requisitos) {}

  public record NuevoRequisito(
      @NotBlank @Size(max = 1000) String descripcion, @NotNull OrigenRequisito origen) {}

  /**
   * Versión nueva del catálogo de un tipo de trámite. No modifica versiones anteriores ni las
   * solicitudes que ya tienen una versión asignada.
   */
  public record NuevaVersionRequisitos(
      @NotBlank @Size(max = 500) String fuente,
      @NotNull LocalDate vigenteDesde,
      @Size(max = 1000) String observacion,
      @NotEmpty @Size(max = 100) List<@Valid @NotNull NuevoRequisito> requisitos) {}

  // ---------- solicitud ----------

  public record MateriaSolicitada(
      @NotBlank @Size(max = 100) String materia, @Size(max = 20) String grupo) {}

  /**
   * Alta de una solicitud recibida. {@code ppa} y {@code materias} solo se admiten en casos
   * especiales académicos; ninguno de los dos se usa para aceptar, rechazar ni priorizar.
   */
  public record SolicitudRegistro(
      @NotBlank @Size(max = 40) String tipoTramite,
      @NotBlank @Size(max = 300) String estudianteNombre,
      @Size(max = 30) String estudianteRegistro,
      @NotBlank @Size(max = 20) String periodo,
      @NotNull LocalDate fechaRecepcion,
      @Size(max = 4000) String descripcion,
      @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal ppa,
      @Size(max = 30) List<@Valid @NotNull MateriaSolicitada> materias) {}

  public enum TipoNota {
    OBSERVACION,
    ACTUACION
  }

  public record SolicitudActuacion(
      @NotNull TipoNota tipo,
      @NotBlank @Size(max = 4000) String descripcion,
      LocalDate fechaEvento) {}

  /** Derivación a una unidad externa; la evidencia (adjunto u oficio emitido) es opcional. */
  public record SolicitudDerivacion(
      @NotBlank @Size(max = 300) String unidadDestino,
      @NotNull LocalDate fechaDerivacion,
      @Size(max = 4000) String descripcion,
      Long adjuntoEvidenciaId,
      Long correspondenciaId) {}

  /**
   * Respuesta comunicada por una unidad externa. {@code resultadoComunicado} se guarda tal como lo
   * comunicó esa unidad; no se interpreta como estado ni como decisión interna.
   */
  public record SolicitudRespuestaExterna(
      @NotBlank @Size(max = 300) String unidadOrigen,
      @NotNull LocalDate fechaRespuesta,
      @Size(max = 1000) String resultadoComunicado,
      @Size(max = 4000) String descripcion,
      Long derivacionId,
      Long adjuntoEvidenciaId,
      Long correspondenciaId) {}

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
      TipoActuacionSolicitud tipo,
      String tipoEtiqueta,
      /**
       * {@code EXTERNO} para derivaciones y respuestas de otras unidades; {@code INTERNO} si no.
       */
      String ambito,
      LocalDate fechaEvento,
      String descripcion,
      String unidadExterna,
      String resultadoComunicado,
      Long derivacionId,
      Long adjuntoId,
      Long correspondenciaId,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Límite de materias vigente al registrar la solicitud (solo casos especiales). */
  public record LimiteAplicado(
      long parametroId,
      int valor,
      LocalDate vigenteDesde,
      int materiasSolicitadas,
      boolean supera) {}

  /** Hechos derivados del historial; no son estados ni decisiones. */
  public record Indicadores(
      int derivaciones, int derivacionesSinRespuesta, int respuestasExternas) {}

  public record Detalle(
      long id,
      TipoTramite tipoTramite,
      String estudianteNombre,
      String estudianteRegistro,
      String periodo,
      LocalDate fechaRecepcion,
      String descripcion,
      BigDecimal ppa,
      List<MateriaSolicitada> materias,
      LimiteAplicado limiteMaterias,
      /** Versión del catálogo aplicable a la fecha de recepción; nula si no había ninguna. */
      VersionRequisitos requisitos,
      Instant creadoEn,
      Persona creadoPor,
      Indicadores indicadores,
      List<Adjunto> adjuntos,
      List<Actuacion> historial) {}

  public record Resumen(
      long id,
      String tipoTramite,
      String tipoTramiteNombre,
      String estudianteNombre,
      String estudianteRegistro,
      String periodo,
      LocalDate fechaRecepcion,
      Instant creadoEn,
      int adjuntos,
      Indicadores indicadores) {}

  public record Pagina<T>(List<T> elementos, int pagina, int tamano, long total) {}

  // ---------- casos especiales ----------

  public record ValorLimite(
      long id,
      int valor,
      LocalDate vigenteDesde,
      String motivo,
      String fuente,
      Instant registradoEn,
      /** Nulo en el valor inicial cargado por la migración. */
      Persona registradoPor) {}

  public record LimiteMaterias(ValorLimite vigente, List<ValorLimite> historial) {}

  /**
   * Cambio del límite provisional de materias de casos especiales (DEC-F-003). No es retroactivo:
   * {@code vigenteDesde} no puede ser anterior a hoy. El máximo es un tope técnico de validación.
   */
  public record NuevoLimiteMaterias(
      @NotNull @Positive @Max(100) Integer valor,
      @NotNull LocalDate vigenteDesde,
      @NotBlank @Size(max = 1000) String motivo,
      @Size(max = 500) String fuente) {}

  public record CupoReferencia(
      long id,
      String periodo,
      String materia,
      String grupo,
      int cuposDisponibles,
      String origen,
      String observacion,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Cupos vigentes (último valor por materia y grupo) y su historial completo en el periodo. */
  public record CuposPeriodo(
      String periodo, List<CupoReferencia> vigentes, List<CupoReferencia> historial) {}

  public record NuevoCupoReferencia(
      @NotBlank @Size(max = 20) String periodo,
      @NotBlank @Size(max = 100) String materia,
      @Size(max = 20) String grupo,
      @NotNull @PositiveOrZero @Max(100000) Integer cuposDisponibles,
      @NotBlank @Size(max = 500) String origen,
      @Size(max = 1000) String observacion) {}

  public enum OrdenComparacion {
    PPA_DESCENDENTE,
    PPA_ASCENDENTE,
    FECHA_RECEPCION
  }

  public record FilaComparacion(
      int posicion,
      long solicitudId,
      String estudianteNombre,
      String estudianteRegistro,
      BigDecimal ppa,
      /** Hay otra solicitud con el mismo PPA: el orden entre ellas no es un criterio. */
      boolean empatePpa,
      LocalDate fechaRecepcion,
      List<MateriaSolicitada> materias,
      LimiteAplicado limiteMaterias,
      Indicadores indicadores) {}

  public record MateriaComparacion(
      String materia,
      String grupo,
      int solicitudes,
      /** Nulo si no hay cupos de referencia registrados para la materia y grupo. */
      Integer cuposDisponibles,
      String origenCupos,
      Instant cuposRegistradosEn) {}

  /**
   * Vista de apoyo para la deliberación de las autoridades (CU-15). Incluye todas las solicitudes
   * del periodo; no contiene ni sugiere una decisión.
   */
  public record Comparacion(
      String periodo,
      OrdenComparacion orden,
      String aviso,
      ValorLimite limiteVigente,
      int totalSolicitudes,
      int solicitudesSinPpa,
      List<FilaComparacion> solicitudes,
      List<MateriaComparacion> materias) {}
}
