package bo.edu.uagrm.ficct.api.oferta;

import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.CambioEstado;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

/**
 * Contratos HTTP de la oferta académica por periodo (Incremento 4, MOD-06; FEAT-ACAD-001 etapa C;
 * RF-17 y RF-18 parciales; CU-17 y CU-18 parciales).
 */
public final class OfertaDtos {

  private OfertaDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  // ---------- registro ----------

  /** Sesión semanal: día ISO (1 = lunes … 7 = domingo), hora de inicio y de fin. */
  public record NuevaSesion(
      @NotNull @Min(1) @Max(7) Integer dia,
      @NotNull LocalTime horaInicio,
      @NotNull LocalTime horaFin) {}

  /** Quién dicta un grupo compartido. */
  public enum QuienDicta {
    ESTA_CARRERA,
    OTRA_UNIDAD
  }

  /** Grupo compartido con otra carrera o facultad. */
  public record Compartido(@NotBlank @Size(max = 200) String unidad, @NotNull QuienDicta dicta) {}

  public enum TipoDocumentoOferta {
    CRONOGRAMA,
    AUTORIZACION,
    /** Aprobación del Vicedecano para capacidades mayores al freno (definición del 2026-12-11). */
    APROBACION_VICEDECANO
  }

  public record NuevoDocumento(@NotNull TipoDocumentoOferta tipo) {}

  public record DocumentoOferta(
      TipoDocumentoOferta tipo, Documento documento, Instant registradoEn, Persona registradoPor) {}

  /**
   * Grupo de una materia de la malla. El código se toma de la fuente (no se genera). La capacidad
   * es opcional y, si se indica, exige su origen (DEC-F-004: no hay tope universal). El docente es
   * opcional y debe estar activo en el directorio al registrar.
   */
  public record NuevoGrupo(
      @NotBlank @Size(max = 20) String materiaSigla,
      @NotBlank @Size(max = 20) String codigo,
      @NotBlank @Size(max = 20) String modalidad,
      @Positive Integer capacidad,
      @Size(max = 200) String capacidadOrigen,
      Long docenteId,
      @Valid Compartido compartido,
      @Size(max = 20) List<@Valid @NotNull NuevaSesion> sesiones) {}

  /**
   * Versión completa de la oferta de un periodo, construida sobre una versión de malla. Se registra
   * en una sola operación y no se modifica después; puede indicar la oferta en la que se basa.
   */
  public record NuevaOferta(
      @NotBlank @Size(max = 20) String periodo,
      @NotNull Long mallaVersionId,
      Long basadaEnId,
      @NotBlank @Size(max = 500) String fuente,
      @NotEmpty @Size(max = 600) List<@Valid @NotNull NuevoGrupo> grupos,
      /** Obligatorio solo al corregir una oferta cuyo periodo está en curso (solo Director). */
      @Size(max = 60) String oficioCorreccion) {}

  // ---------- consulta ----------

  public record Modalidad(String codigo, String nombre, boolean habilitada) {}

  public record ResumenOferta(
      long id,
      String carreraCodigo,
      String carreraNombre,
      String periodo,
      int numero,
      long mallaVersionId,
      int mallaNumero,
      Long basadaEnId,
      Integer basadaEnNumero,
      String basadaEnPeriodo,
      String fuente,
      int grupos,
      int sesiones,
      EstadoPlan estado,
      /** Código del oficio al CPD que autorizó esta corrección de una oferta en curso. */
      String oficioCorreccion,
      Instant registradoEn,
      Persona registradoPor) {}

  public record Sesion(long id, int dia, LocalTime horaInicio, LocalTime horaFin) {}

  public record DocenteAsignado(long id, String nombreCompleto) {}

  public record Grupo(
      long id,
      String materiaSigla,
      String materiaNombre,
      Integer semestre,
      boolean electiva,
      String codigo,
      String modalidad,
      Integer capacidad,
      String capacidadOrigen,
      DocenteAsignado docente,
      Compartido compartido,
      List<Sesion> sesiones) {}

  /** Advertencias consultivas: el sistema no corrige horarios, docentes ni grupos. */
  public enum TipoAdvertencia {
    DOCENTE_SOLAPADO,
    SESIONES_SOLAPADAS,
    GRUPO_SIN_DOCENTE,
    GRUPO_SIN_HORARIO,
    /** Capacidad mayor que el freno sin aprobación del Vicedecano adjunta. */
    CAPACIDAD_SOBRE_FRENO
  }

  public record Advertencia(TipoAdvertencia tipo, String mensaje, List<Long> grupos) {}

  public record DetalleOferta(
      ResumenOferta oferta,
      List<Grupo> grupos,
      List<Advertencia> advertencias,
      List<CambioEstado> cambios,
      List<DocumentoOferta> documentos,
      String aviso) {}
}
