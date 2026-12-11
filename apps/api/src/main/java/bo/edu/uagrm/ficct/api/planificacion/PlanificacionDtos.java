package bo.edu.uagrm.ficct.api.planificacion;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Contratos comunes de los planes (mesas, cursos de verano y oferta) y de sus documentos. */
public final class PlanificacionDtos {

  private PlanificacionDtos() {}

  public record Persona(long id, String nombreCompleto) {}

  /** PDF guardado; la clave interna de almacenamiento nunca se expone. */
  public record Documento(long id, String nombre, long tamanoBytes) {}

  /**
   * Estado de un plan. Aprobación (DEC-F-017): corregir un plan observado crea una versión nueva en
   * borrador y la anterior se conserva. Solo la oferta sigue después el ciclo del periodo: aceptada
   * → en curso → cerrada (definición del 2026-12-11); en mesas y cursos, aceptado es el último.
   */
  public enum EstadoPlan {
    BORRADOR("borrador"),
    EN_ESPERA("en espera de aprobación"),
    ACEPTADO("aceptado"),
    OBSERVADO("observado"),
    RECHAZADO("rechazado"),
    EN_CURSO("en curso"),
    CERRADO("cerrado");

    private final String texto;

    EstadoPlan(String texto) {
      this.texto = texto;
    }

    public String texto() {
      return texto;
    }

    /** Estados del ciclo del periodo, que solo admite la oferta. */
    public boolean esDelCiclo() {
      return this == EN_CURSO || this == CERRADO;
    }

    public boolean puedePasarA(EstadoPlan destino) {
      return switch (this) {
        case BORRADOR -> destino == EN_ESPERA;
        case EN_ESPERA -> destino == ACEPTADO || destino == OBSERVADO || destino == RECHAZADO;
        case ACEPTADO -> destino == EN_CURSO;
        case EN_CURSO -> destino == CERRADO;
        case OBSERVADO, RECHAZADO, CERRADO -> false;
      };
    }
  }

  public record NuevoEstado(@NotNull EstadoPlan estado, @Size(max = 1000) String observacion) {}

  public record CambioEstado(
      EstadoPlan estado,
      String observacion,
      Documento documento,
      Instant registradoEn,
      Persona registradoPor) {}
}
