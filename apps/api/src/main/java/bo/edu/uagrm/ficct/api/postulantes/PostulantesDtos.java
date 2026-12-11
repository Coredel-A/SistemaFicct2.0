package bo.edu.uagrm.ficct.api.postulantes;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Contratos HTTP de convocatorias y postulaciones docentes (Incremento 5, MOD-10; RF-21, CU-21;
 * DEC-F-014, DEC-F-024 y Validación del Incremento 5).
 */
public final class PostulantesDtos {

  private PostulantesDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  /** BORRADOR → ABIERTA → CERRADA → FINALIZADA (Validación del Incremento 5). */
  public enum EstadoConvocatoria {
    BORRADOR,
    ABIERTA,
    CERRADA,
    FINALIZADA;

    boolean puedePasarA(EstadoConvocatoria otro) {
      return switch (this) {
        case BORRADOR -> otro == ABIERTA;
        case ABIERTA -> otro == CERRADA;
        case CERRADA -> otro == FINALIZADA;
        case FINALIZADA -> false;
      };
    }

    /** Admite registrar postulaciones (las tardías quedan FUERA_DE_PLAZO). */
    boolean recibe() {
      return this == ABIERTA || this == CERRADA;
    }
  }

  /**
   * RECIBIDA → EN_EVALUACION → SELECCIONADA | NO_SELECCIONADA. FUERA_DE_PLAZO no pasa a evaluación.
   */
  public enum EstadoPostulacion {
    RECIBIDA,
    FUERA_DE_PLAZO,
    EN_EVALUACION,
    SELECCIONADA,
    NO_SELECCIONADA;

    static final Set<EstadoPostulacion> PENDIENTES = Set.of(RECIBIDA, EN_EVALUACION);

    boolean puedePasarA(EstadoPostulacion otro) {
      return switch (this) {
        case RECIBIDA -> otro == EN_EVALUACION;
        case EN_EVALUACION -> otro == SELECCIONADA || otro == NO_SELECCIONADA;
        default -> false;
      };
    }

    boolean exigeResultado() {
      return this == SELECCIONADA || this == NO_SELECCIONADA;
    }
  }

  /**
   * Convocatoria (campaña) registrada por Dirección. {@code criterios} es el texto tal como se
   * publicó para esta convocatoria: no se convierte en reglas permanentes ni se evalúa.
   */
  public record NuevaConvocatoria(
      @NotBlank @Size(max = 200) String titulo,
      @NotNull LocalDate fechaInicio,
      @NotNull LocalDate fechaCierre,
      @NotBlank @Size(max = 10000) String criterios) {}

  public record NuevoEstadoConvocatoria(@NotNull EstadoConvocatoria estado) {}

  /** Postulación recibida con los datos mínimos validados el 2026-12-11. */
  public record NuevaPostulacion(
      @NotBlank @Size(max = 200) String nombrePostulante,
      @NotBlank @Size(max = 20) String ci,
      @NotBlank @Email @Size(max = 200) String correo,
      @NotBlank @Size(max = 30) String telefono,
      @NotNull Boolean tieneDiplomado,
      @NotNull Boolean tieneMaestria,
      @NotBlank @Size(max = 500) String areaInteres,
      @NotNull LocalDate fechaRecepcion,
      @Size(max = 1000) String observacion) {}

  public record NuevoEstadoPostulacion(
      @NotNull EstadoPostulacion estado, @Size(max = 1000) String resultado) {}

  public record CambioEstadoConvocatoria(
      EstadoConvocatoria estado, Instant registradoEn, Persona registradoPor) {}

  public record CambioEstadoPostulacion(
      EstadoPostulacion estado, String resultado, Instant registradoEn, Persona registradoPor) {}

  public record ResumenConvocatoria(
      long id,
      String titulo,
      LocalDate fechaInicio,
      LocalDate fechaCierre,
      EstadoConvocatoria estado,
      long postulaciones,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetalleConvocatoria(
      ResumenConvocatoria convocatoria,
      String criterios,
      List<CambioEstadoConvocatoria> historial,
      String aviso) {}

  public record ResumenPostulacion(
      long id,
      long convocatoriaId,
      String nombrePostulante,
      LocalDate fechaRecepcion,
      boolean recibidaFueraDeFechas,
      EstadoPostulacion estado,
      int curriculums,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Datos mínimos; nulos en las postulaciones registradas antes del 2026-12-11. */
  public record DatosPostulante(
      String ci,
      String correo,
      String telefono,
      Boolean tieneDiplomado,
      Boolean tieneMaestria,
      String areaInteres) {}

  /** Metadatos de un CV cargado; el contenido solo se obtiene con la descarga auditada. */
  public record Curriculum(
      long id,
      String nombre,
      String formato,
      long tamanoBytes,
      String sha256,
      Instant registradoEn,
      Persona registradoPor) {}

  /** El último CV es el vigente; los anteriores se conservan como historial. */
  public record DetallePostulacion(
      ResumenPostulacion postulacion,
      String convocatoriaTitulo,
      EstadoConvocatoria convocatoriaEstado,
      DatosPostulante datos,
      String observacion,
      List<Curriculum> curriculums,
      List<CambioEstadoPostulacion> historial,
      String aviso) {}

  /**
   * Constancia de una recepción registrada por Secretaría: sin datos personales ni CV, que solo ve
   * el Director.
   */
  public record Recepcion(
      long id,
      long convocatoriaId,
      String convocatoriaTitulo,
      LocalDate fechaRecepcion,
      EstadoPostulacion estado,
      Instant registradoEn) {}

  /** Configuración de la carga de CV: solo PDF y los límites provisionales de DEC-T-002. */
  public record ConfiguracionCurriculum(
      boolean cargaHabilitada, List<String> extensiones, long tamanoMaximoBytes) {}
}
