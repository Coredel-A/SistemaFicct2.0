package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Contratos de la API de solicitudes estudiantiles y casos especiales (ADR-004: no se exponen
 * tablas). Los límites de longitud y rango son técnicos, no reglas institucionales.
 */
public final class SolicitudDtos {

  private SolicitudDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  // ---------- catálogo ----------

  public record TipoTramite(
      String codigo,
      String nombre,
      boolean casoEspecial,
      boolean habilitado,
      String nota,
      /** Se registra el lugar de procedencia. */
      boolean pideProcedencia,
      /** Unidad a la que suele derivarse (sugerencia). */
      String unidadSugerida) {}

  public enum OrigenRequisito {
    /** Requisito universitario base (instancia universitaria responsable). */
    BASE,
    /** Requisito local de la oficina. */
    LOCAL
  }

  public record Requisito(long id, int orden, String descripcion, OrigenRequisito origen) {}

  public record VersionRequisitos(
      long id,
      String tipoTramite,
      int numero,
      String fuente,
      LocalDate vigenteDesde,
      String observacion,
      Instant registradoEn,
      /** Nulo en las listas iniciales cargadas por la migración. */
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
   * Alta de una solicitud recibida en una temporada abierta. {@code materias} solo se admite en
   * casos especiales y {@code procedencia} en los trámites que la piden.
   */
  public record SolicitudRegistro(
      @NotBlank @Size(max = 40) String tipoTramite,
      @NotBlank @Size(max = 300) String estudianteNombre,
      @Size(max = 30) String estudianteRegistro,
      @NotBlank @Size(max = 20) String periodo,
      @NotNull LocalDate fechaRecepcion,
      @Size(max = 4000) String descripcion,
      @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal ppa,
      @Size(max = 200) String procedencia,
      @Size(max = 30) List<@Valid @NotNull MateriaSolicitada> materias) {}

  /**
   * Corrección: se envían todos los datos y se guardan los que cambian. El tipo de trámite no se
   * corrige. {@code version} evita sobrescribir un cambio ajeno.
   */
  public record SolicitudCorreccion(
      @NotNull Integer version,
      @NotBlank @Size(max = 1000) String motivo,
      @NotBlank @Size(max = 300) String estudianteNombre,
      @Size(max = 30) String estudianteRegistro,
      @NotBlank @Size(max = 20) String periodo,
      @NotNull LocalDate fechaRecepcion,
      @Size(max = 4000) String descripcion,
      @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal ppa,
      @Size(max = 200) String procedencia,
      @Size(max = 30) List<@Valid @NotNull MateriaSolicitada> materias) {}

  public record SolicitudAnulacion(
      @NotNull Integer version, @NotBlank @Size(max = 1000) String motivo) {}

  public record Anulacion(Instant anuladaEn, Persona anuladaPor, String motivo) {}

  // ---------- requisitos verificados ----------

  public enum SituacionRequisito {
    CUMPLE("Cumple"),
    FALTA("Falta"),
    NO_APLICA("No aplica");

    private final String etiqueta;

    SituacionRequisito(String etiqueta) {
      this.etiqueta = etiqueta;
    }

    public String etiqueta() {
      return etiqueta;
    }
  }

  public record VerificacionRequisito(
      @NotNull Long requisitoId, @NotNull SituacionRequisito situacion) {}

  public record RevisionRequisitos(
      @NotEmpty @Size(max = 100) List<@Valid @NotNull VerificacionRequisito> requisitos,
      @Size(max = 4000) String observacion) {}

  // ---------- determinación ----------

  public enum ResultadoDeterminacion {
    APROBADA,
    RECHAZADA,
    OBSERVADA
  }

  public enum Autoridad {
    DIRECTOR,
    DECANO,
    VICEDECANO
  }

  /** Lo que resolvieron las autoridades; el motivo es obligatorio si no se aprueba. */
  public record NuevaDeterminacion(
      @NotNull ResultadoDeterminacion resultado,
      @NotNull LocalDate fecha,
      @NotEmpty Set<@NotNull Autoridad> autoridades,
      @Size(max = 4000) String motivo,
      Long adjuntoEvidenciaId,
      Long correspondenciaId) {}

  public record Determinacion(
      long id,
      /** Entrada del historial que la registró. */
      long actuacionId,
      ResultadoDeterminacion resultado,
      LocalDate fecha,
      List<Autoridad> autoridades,
      String motivo,
      Instant registradoEn,
      Persona registradoPor) {}

  /**
   * Situación deducida del último hecho registrado. Se muestra y se filtra; no se edita ni autoriza
   * nada por sí sola (DEC-F-022).
   */
  public enum SituacionSolicitud {
    RECIBIDA,
    EN_REVISION,
    OBSERVADA,
    APROBADA,
    RECHAZADA,
    FINALIZADA,
    ANULADA
  }

  /** Comentario opcional al finalizar el trámite. */
  public record SolicitudFinalizacion(@Size(max = 4000) String descripcion) {}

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

  /** Un dato que cambió: campo corregido o requisito verificado. */
  public record Cambio(String etiqueta, String valorAnterior, String valorNuevo) {}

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
      Persona registradoPor,
      /** Datos corregidos o requisitos verificados; vacío en las demás actuaciones. */
      List<Cambio> cambios) {}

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
      String procedencia,
      List<MateriaSolicitada> materias,
      LimiteAplicado limiteMaterias,
      /** Versión del catálogo aplicable a la fecha de recepción; nula si no había ninguna. */
      VersionRequisitos requisitos,
      /** Última situación de cada requisito ya verificado. */
      List<VerificacionRequisito> verificaciones,
      Instant creadoEn,
      Persona creadoPor,
      int version,
      SituacionSolicitud situacion,
      /** De la más reciente a la más antigua; vale la primera. */
      List<Determinacion> determinaciones,
      /** Fechas de recepción que le corresponden; nulo si no hay registradas. */
      RecepcionAplicable recepcion,
      /** Temporada en que se recibió; nula si es anterior a las temporadas. */
      Long temporadaId,
      /** Nulo si está vigente. */
      Anulacion anulacion,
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
      SituacionSolicitud situacion,
      int requisitosFaltantes,
      Indicadores indicadores) {}

  public record Pagina<T>(List<T> elementos, int pagina, int tamano, long total) {}

  // ---------- temporadas de recepción ----------

  public enum ClaseVentana {
    APERTURA,
    AMPLIACION,
    CORRECCION
  }

  /** Se deduce de las fechas vigentes y del día de hoy. */
  public enum EstadoTemporada {
    ABIERTA,
    PROXIMA,
    CERRADA
  }

  /**
   * Fechas registradas de una temporada. {@code archivo} es el documento que las autoriza, si se
   * adjuntó; {@code documento}, {@code autoridad} y {@code observacion} ya no se piden y solo
   * figuran en registros anteriores.
   */
  public record FechasTemporada(
      long id,
      ClaseVentana clase,
      LocalDate desde,
      LocalDate hasta,
      String documento,
      String autoridad,
      String observacion,
      Documento archivo,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Solicitudes de la temporada por situación, sin las anuladas. */
  public record ConteoTemporada(
      int total,
      int recibidas,
      int enRevision,
      int observadas,
      int aprobadas,
      int rechazadas,
      int finalizadas) {}

  public record Temporada(
      long id,
      TipoTramite tipoTramite,
      String periodo,
      EstadoTemporada estado,
      LocalDate desde,
      LocalDate hasta,
      ConteoTemporada solicitudes) {}

  /** {@code fechas} va de la más reciente a la más antigua; vale la primera. */
  public record DetalleTemporada(Temporada temporada, List<FechasTemporada> fechas) {}

  public record NuevaTemporada(
      @NotBlank @Size(max = 40) String tipoTramite,
      @NotBlank @Size(max = 20) String periodo,
      @NotNull LocalDate desde,
      @NotNull LocalDate hasta) {}

  /** {@code desde} se ignora en una ampliación: conserva la fecha de apertura. */
  public record CambioFechas(
      @NotNull ClaseVentana clase, LocalDate desde, @NotNull LocalDate hasta) {}

  /** Fechas que le corresponden a una solicitud y si se recibió fuera de ellas. */
  public record RecepcionAplicable(LocalDate desde, LocalDate hasta, boolean fueraDeFecha) {}

  public enum OrdenSolicitudes {
    /** De mayor a menor; sin PPA, al final. */
    PPA_DESCENDENTE,
    PPA_ASCENDENTE,
    FECHA_RECEPCION
  }

  public enum FiltroRequisitos {
    /** Todos verificados y ninguno falta. */
    COMPLETOS,
    INCOMPLETOS
  }

  public record FilaTemporada(
      long solicitudId,
      String estudianteNombre,
      String estudianteRegistro,
      BigDecimal ppa,
      LocalDate fechaRecepcion,
      List<MateriaSolicitada> materias,
      /** Pide más materias que el límite aplicado; solo es un aviso. */
      boolean superaLimite,
      int documentos,
      int requisitosFaltantes,
      int requisitosSinVerificar,
      SituacionSolicitud situacion) {}

  // ---------- lectura de documentos ----------

  public enum DocumentoReconocido {
    CARTA,
    BOLETA,
    MALLA,
    HISTORICO,
    CARNET,
    OTRO
  }

  /**
   * Datos leídos de un documento con OCR. Son sugerencias para llenar el formulario: la persona las
   * revisa y la API no guarda nada hasta que se registra la solicitud.
   */
  public record LecturaDocumento(
      DocumentoReconocido documento,
      String estudianteNombre,
      String estudianteRegistro,
      BigDecimal ppa,
      String descripcion,
      List<MateriaSolicitada> materias) {}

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
}
