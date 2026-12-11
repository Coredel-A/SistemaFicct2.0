package bo.edu.uagrm.ficct.api.mesas;

import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.CambioEstado;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Contratos HTTP de mesa examinadora, mesa extraordinaria y curso de verano (Incremento 4, MOD-07;
 * FEAT-ACAD-001 etapa D; RF-19 y CU-19 parciales). Los tres flujos comparten el formato de sesiones
 * pero se registran y consultan por separado.
 */
public final class MesasDtos {

  private MesasDtos() {}

  /** Flujos distintos de DEC-F-017. */
  public enum TipoMesaCurso {
    MESA_EXAMINADORA,
    MESA_EXTRAORDINARIA,
    CURSO_VERANO;

    /**
     * La mesa extraordinaria exige al registrarse el documento que la autoriza. El curso de verano
     * se propone sin él: la autorización se adjunta cuando se acepta el plan.
     */
    public boolean exigeDocumento() {
      return this == MESA_EXTRAORDINARIA;
    }

    /** En el curso de verano, horario y docentes los deciden las autoridades: son opcionales. */
    public boolean exigeHorario() {
      return this != CURSO_VERANO;
    }
  }

  /** A quién se dirige la sesión, tal como se indica. No se verifica ni se aplica. */
  public enum AplicaA {
    TODOS,
    REPITENTES
  }

  public record Persona(long id, String nombreCompleto) {}

  // ---------- registro ----------

  /**
   * Sesión: materia de la malla, fecha (el día de la semana se deriva), horas, aula opcional, a
   * quién se dirige y docentes del directorio elegidos explícitamente. La fecha y la hora solo
   * pueden faltar en el curso de verano.
   */
  public record NuevaSesion(
      @NotBlank @Size(max = 20) String materiaSigla,
      LocalDate fecha,
      LocalTime horaInicio,
      LocalTime horaFin,
      @Size(max = 100) String aula,
      @NotNull AplicaA aplicaA,
      @Size(max = 5) List<@NotNull Long> docenteIds) {}

  /** Registro nuevo: crea el registro del flujo y su versión 1. */
  public record NuevoRegistro(
      @NotNull TipoMesaCurso tipo,
      @NotBlank @Size(max = 20) String periodo,
      @NotNull Long mallaVersionId,
      @NotEmpty @Size(max = 300) List<@Valid @NotNull NuevaSesion> sesiones) {}

  /**
   * Versión nueva de un registro existente. Indica la última versión conocida: si ya hay otra
   * posterior, se rechaza para no ocultar cambios ajenos. Exige el motivo del cambio.
   */
  public record NuevaVersion(
      @NotNull @Positive Integer basadaEnNumero,
      @NotBlank @Size(max = 500) String motivoCambio,
      @NotEmpty @Size(max = 300) List<@Valid @NotNull NuevaSesion> sesiones) {}

  /**
   * Oficio con que se remitió al CPD una versión aceptada (DEC-F-017, validado el 2026-12-11). El
   * código es el de la comunicación emitida; el sistema no genera correlativos.
   */
  public record NuevoOficio(
      @NotBlank @Size(max = 60) String codigo,
      @NotNull LocalDate fecha,
      @Size(max = 500) String observacion) {}

  // ---------- consulta ----------

  public record Oficio(
      long id,
      String codigo,
      LocalDate fecha,
      String observacion,
      Instant registradoEn,
      Persona registradoPor) {}

  public record ConfiguracionDocumento(
      boolean cargaHabilitada, List<String> extensiones, long tamanoMaximoBytes) {}

  public record Documento(
      long id, String nombre, String formato, long tamanoBytes, String sha256) {}

  public record ResumenMesaCurso(
      long id,
      TipoMesaCurso tipo,
      String carreraCodigo,
      String carreraNombre,
      String periodo,
      long mallaVersionId,
      int mallaNumero,
      int ultimaVersion,
      EstadoPlan estado,
      Instant ultimaActualizacion,
      Instant registradoEn,
      Persona registradoPor) {}

  public record ResumenVersion(
      long id,
      int numero,
      String motivoCambio,
      int sesiones,
      Documento documento,
      EstadoPlan estado,
      List<CambioEstado> cambios,
      /** Oficios de remisión al CPD, del primero al más reciente. */
      List<Oficio> oficios,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Sesión con el día de la semana derivado de la fecha (ISO: 1 = lunes … 7 = domingo). */
  public record Sesion(
      long id,
      int orden,
      String materiaSigla,
      String materiaNombre,
      LocalDate fecha,
      Integer diaSemana,
      LocalTime horaInicio,
      LocalTime horaFin,
      String aula,
      AplicaA aplicaA,
      List<Persona> docentes) {}

  public record DetalleVersion(ResumenVersion version, List<Sesion> sesiones) {}

  public record DetalleMesaCurso(
      ResumenMesaCurso registro,
      List<ResumenVersion> historial,
      DetalleVersion seleccionada,
      String aviso) {}
}
