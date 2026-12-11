package bo.edu.uagrm.ficct.api.postulantes;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Contratos HTTP de convocatorias y postulaciones docentes (Incremento 5, MOD-10; RF-21, CU-21
 * parciales; DEC-F-014, DEC-F-024). Datos mínimos: sin documento de identidad, contacto, estados ni
 * resultados de selección, que siguen pendientes de validación.
 */
public final class PostulantesDtos {

  private PostulantesDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  /**
   * Convocatoria (campaña) registrada por Dirección. {@code criterios} es el texto tal como se
   * publicó para esta convocatoria: no se convierte en reglas permanentes ni se evalúa.
   */
  public record NuevaConvocatoria(
      @NotBlank @Size(max = 200) String titulo,
      @NotNull LocalDate fechaInicio,
      @NotNull LocalDate fechaCierre,
      @NotBlank @Size(max = 10000) String criterios) {}

  /** Postulación recibida por el correo oficial y registrada manualmente por Dirección. */
  public record NuevaPostulacion(
      @NotBlank @Size(max = 200) String nombrePostulante,
      @NotNull LocalDate fechaRecepcion,
      @Size(max = 1000) String observacion) {}

  public record ResumenConvocatoria(
      long id,
      String titulo,
      LocalDate fechaInicio,
      LocalDate fechaCierre,
      long postulaciones,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetalleConvocatoria(
      ResumenConvocatoria convocatoria, String criterios, String aviso) {}

  public record ResumenPostulacion(
      long id,
      long convocatoriaId,
      String nombrePostulante,
      LocalDate fechaRecepcion,
      boolean recibidaFueraDeFechas,
      int curriculums,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Metadatos de un CV cargado; el contenido solo se obtiene con la descarga auditada. */
  public record Curriculum(
      long id,
      String nombre,
      String formato,
      long tamanoBytes,
      String sha256,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetallePostulacion(
      ResumenPostulacion postulacion,
      String convocatoriaTitulo,
      String observacion,
      List<Curriculum> curriculums,
      String aviso) {}

  /** Configuración de la carga de CV: solo PDF y los límites provisionales de DEC-T-002. */
  public record ConfiguracionCurriculum(
      boolean cargaHabilitada, List<String> extensiones, long tamanoMaximoBytes) {}
}
