package bo.edu.uagrm.ficct.api.malla;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contratos HTTP de la malla curricular versionada (Incremento 4, MOD-08; FEAT-ACAD-001). */
public final class MallaDtos {

  private MallaDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  /**
   * Tipo de relación entre materias. Solo el prerrequisito representado en la fuente (RF-20); su
   * semántica exacta está pendiente y el sistema no la aplica a inscripciones ni a la oferta.
   */
  public enum TipoRelacion {
    PRERREQUISITO
  }

  // ---------- registro ----------

  /**
   * Materia de una versión. El semestre es su ubicación en el plan (no el periodo en que se abre) y
   * puede omitirse solo en electivas que la fuente no ubica. El límite de 20 es técnico de captura.
   */
  public record NuevaMateria(
      @NotBlank @Size(max = 20) String sigla,
      @NotBlank @Size(max = 200) String nombre,
      @Positive @Max(20) Integer semestre,
      boolean electiva,
      @Size(max = 100) String grupoElectivo,
      /** Área y mención como las nombra la fuente; opcionales y sin interpretar. */
      @Size(max = 100) String area,
      @Size(max = 100) String mencion) {}

  /** Relación de prerrequisito por sigla: de la materia requerida a la que la requiere. */
  public record NuevaRelacion(
      @NotBlank @Size(max = 20) String origen,
      @NotBlank @Size(max = 20) String destino,
      @Size(max = 500) String nota) {}

  /**
   * Versión completa de una malla: se registra en una sola operación, junto con su documento
   * fuente, y no se modifica después. Un cambio se registra como versión nueva, que puede indicar
   * en qué versión se basa. La duración y la cantidad de semestres se declaran según la fuente; los
   * límites son técnicos de captura y el sistema no deriva uno del otro.
   */
  public record NuevaVersionMalla(
      @NotBlank @Size(max = 20) String carreraCodigo,
      @NotBlank @Size(max = 200) String carreraNombre,
      @Size(max = 40) String planCodigo,
      LocalDate vigenteDesde,
      @NotNull @Min(1) @Max(15) Integer duracionAnios,
      @NotNull @Min(1) @Max(20) Integer cantidadSemestres,
      Long basadaEnId,
      @NotEmpty @Size(max = 300) List<@Valid @NotNull NuevaMateria> materias,
      @Size(max = 1000) List<@Valid @NotNull NuevaRelacion> relaciones) {}

  // ---------- consulta ----------

  public record ResumenVersion(
      long id,
      String carreraCodigo,
      String carreraNombre,
      String planCodigo,
      int numero,
      String fuente,
      /** Vigencia declarada por la fuente, si se conoce. No indica que la versión esté vigente. */
      LocalDate vigenteDesde,
      String observacion,
      Long basadaEnId,
      Integer basadaEnNumero,
      /** Declarados al registrar; nulos en versiones anteriores a la migración V6. */
      Integer duracionAnios,
      Integer cantidadSemestres,
      /** Documento fuente cargado; nulo en versiones que solo tienen la fuente como texto. */
      Documento documento,
      int materias,
      int electivas,
      int relaciones,
      Instant registradoEn,
      Persona registradoPor,
      /**
       * Versión vigente de su plan según el último registro del Director (DEC-F-023, 2026-12-11).
       * Distinto de {@code vigenteDesde}, que es la fecha declarada por la fuente.
       */
      boolean vigente) {}

  /** Metadatos del documento fuente. El archivo solo se obtiene a través de la API. */
  public record Documento(String nombre, String formato, long tamanoBytes, String sha256) {}

  /** Condiciones vigentes para cargar el documento fuente (DEC-T-002, valores provisionales). */
  public record ConfiguracionDocumento(
      boolean cargaHabilitada, List<String> extensiones, long tamanoMaximoBytes) {}

  public record Materia(
      long id,
      String sigla,
      String nombre,
      Integer semestre,
      boolean electiva,
      String grupoElectivo,
      String area,
      String mencion) {}

  public record Relacion(long id, TipoRelacion tipo, String origen, String destino, String nota) {}

  /** Cambio del historial de vigencia del plan al que pertenece la versión. */
  public record CambioVigencia(
      long id,
      Long versionId,
      Integer versionNumero,
      String motivo,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetalleVersion(
      ResumenVersion version,
      List<Materia> materias,
      List<Relacion> relaciones,
      /** Historial de vigencia del plan de esta versión, del más reciente al primero. */
      List<CambioVigencia> vigencias,
      String aviso) {}

  /**
   * Carrera y planes admitidos al registrar una versión (definición del 2026-12-11). Sin
   * restricción, cualquier carrera y plan.
   */
  public record AlcanceMalla(
      boolean restringido, String carreraCodigo, String carreraNombre, List<String> planes) {}

  // ---------- vigencia ----------

  /** Motivo de marcar una versión como vigente o de dejar su plan sin versión vigente. */
  public record NuevaVigencia(@NotBlank @Size(max = 500) String motivo) {}

  // ---------- equivalencias entre planes (RF-20, CU-20) ----------

  /**
   * Equivalencia directa entre una materia de un plan y otra de otro plan de la misma carrera,
   * respaldada por una resolución. El sistema la registra; no la aplica a estudiantes.
   */
  public record NuevaEquivalencia(
      @NotNull Long materiaOrigenId,
      @NotNull Long materiaDestinoId,
      @NotBlank @Size(max = 200) String resolucion,
      @Size(max = 500) String observacion) {}

  public record Anulacion(@NotBlank @Size(max = 500) String motivo) {}

  public record MateriaDePlan(
      long id,
      long versionId,
      String planCodigo,
      int versionNumero,
      String sigla,
      String nombre,
      Integer semestre) {}

  public record AnulacionRegistrada(String motivo, Instant registradoEn, Persona registradoPor) {}

  public record Equivalencia(
      long id,
      MateriaDePlan origen,
      MateriaDePlan destino,
      String resolucion,
      String observacion,
      Instant registradoEn,
      Persona registradoPor,
      /** Nula si la equivalencia sigue registrada. */
      AnulacionRegistrada anulacion) {}
}
