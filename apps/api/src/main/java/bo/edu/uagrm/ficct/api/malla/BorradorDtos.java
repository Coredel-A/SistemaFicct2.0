package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.malla.MallaDtos.Persona;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contratos HTTP de los borradores de malla y de la lectura de archivos (CU-18, CU-24). */
public final class BorradorDtos {

  private BorradorDtos() {}

  /** Materia requerida, por su clave dentro del borrador: no depende de la sigla. */
  public record Prerrequisito(
      @NotBlank @Size(max = 40) String clave, @Size(max = 500) String nota) {}

  /**
   * Materia de un borrador. Sigla, nombre y semestre pueden faltar mientras se planifica. {@code
   * porComprobar} indica que la leyó el sistema y nadie la confirmó todavía.
   */
  public record MateriaBorrador(
      @NotBlank @Size(max = 40) String clave,
      @NotNull @Size(max = 20) String sigla,
      @NotNull @Size(max = 200) String nombre,
      @Min(1) @Max(20) Integer semestre,
      boolean electiva,
      @Size(max = 100) String grupoElectivo,
      @Size(max = 100) String area,
      @Size(max = 100) String mencion,
      boolean porComprobar,
      @NotNull @Size(max = 30) List<@Valid @NotNull Prerrequisito> prerrequisitos) {}

  public record Contenido(
      @Size(max = 20) String carreraCodigo,
      @Size(max = 200) String carreraNombre,
      @Size(max = 40) String planCodigo,
      LocalDate vigenteDesde,
      @Min(1) @Max(15) Integer duracionAnios,
      @Min(1) @Max(20) Integer cantidadSemestres,
      @NotNull @Size(max = 300) List<@Valid @NotNull MateriaBorrador> materias) {}

  public record NuevoBorrador(Long basadaEnId, @NotNull @Valid Contenido contenido) {}

  /** {@code version} es la que se estaba viendo: si otra sesión guardó antes, se rechaza. */
  public record CambioBorrador(@NotNull Integer version, @NotNull @Valid Contenido contenido) {}

  public record ResumenBorrador(
      long id,
      int version,
      String carreraNombre,
      String planCodigo,
      int materias,
      Long basadaEnId,
      Integer basadaEnNumero,
      Instant actualizadoEn,
      Persona actualizadoPor) {}

  public record Borrador(ResumenBorrador resumen, Contenido contenido) {}

  /** Lo leído de un archivo. No se guarda: la persona crea el borrador con ello. */
  public record LecturaMalla(
      Integer cantidadSemestres, List<MateriaBorrador> materias, List<String> avisos) {}
}
