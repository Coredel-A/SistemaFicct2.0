package bo.edu.uagrm.ficct.api.docentes;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Contratos HTTP del directorio de docentes (Incremento 4, MOD-09; FEAT-ACAD-001 etapa B;
 * DEC-F-024). Datos mínimos validados el 2026-12-11: código de docente, nombre completo, correo
 * institucional, categoría y vigencia. Sin CV ni datos laborales adicionales.
 */
public final class DocenteDtos {

  private DocenteDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  /** Estado en el directorio según la fuente registrada. No es una condición laboral. */
  public enum EstadoDocente {
    ACTIVO,
    INACTIVO
  }

  /** Categoría del docente según el plantel oficial de la carrera (DEC-F-024, 2026-12-11). */
  public enum CategoriaDocente {
    TITULAR,
    INTERINO,
    INVITADO
  }

  /**
   * Alta en el directorio: el docente queda activo desde la fecha indicada por la fuente
   * institucional (plantel oficial, resolución u otra referencia verificable). El identificador es
   * el código de docente.
   */
  public record NuevoDocente(
      @NotBlank @Size(max = 200) String nombreCompleto,
      @NotBlank @Size(max = 40) String identificador,
      @NotBlank @Email @Size(max = 200) String correoInstitucional,
      @NotNull CategoriaDocente categoria,
      @NotNull LocalDate activoDesde,
      @NotBlank @Size(max = 500) String fuente,
      /**
       * Postulación de la que proviene, solo para el Director (definición del 2026-12-11). No se
       * copia el CV ni otros datos de la postulación.
       */
      Long postulacionOrigenId) {}

  /** Postulación de origen; solo se informa a quien puede consultar postulantes. */
  public record OrigenPostulacion(long postulacionId, long convocatoriaId) {}

  /** Cambio de correo o categoría: se agrega al historial; los datos anteriores se conservan. */
  public record NuevosDatos(
      @NotBlank @Email @Size(max = 200) String correoInstitucional,
      @NotNull CategoriaDocente categoria,
      @NotBlank @Size(max = 500) String fuente) {}

  public record DatosRegistrados(
      long id,
      String correoInstitucional,
      CategoriaDocente categoria,
      String fuente,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Cambio de vigencia: se agrega al historial; los eventos anteriores no se modifican. */
  public record NuevaVigencia(
      @NotNull EstadoDocente estado,
      @NotNull LocalDate desde,
      @NotBlank @Size(max = 500) String fuente) {}

  public record ResumenDocente(
      long id,
      String nombreCompleto,
      String identificador,
      /** Nulos en docentes registrados antes de la migración V12 sin datos posteriores. */
      String correoInstitucional,
      CategoriaDocente categoria,
      EstadoDocente estado,
      LocalDate estadoDesde,
      Instant registradoEn,
      Persona registradoPor) {}

  public record Vigencia(
      long id,
      EstadoDocente estado,
      LocalDate desde,
      String fuente,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Grupo de una oferta registrada en el que figura el docente (dato histórico, no laboral). */
  public record Asignacion(
      long ofertaId,
      String carreraCodigo,
      String periodo,
      int ofertaNumero,
      String materiaSigla,
      String materiaNombre,
      String grupoCodigo) {}

  public record DetalleDocente(
      ResumenDocente docente,
      List<Vigencia> historial,
      /** Historial de correo y categoría, del más reciente al primero. */
      List<DatosRegistrados> historialDatos,
      List<Asignacion> asignaciones,
      /** Nula si no tiene o si quien consulta no puede ver postulantes. */
      OrigenPostulacion origen,
      String aviso) {}
}
