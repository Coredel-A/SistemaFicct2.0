package bo.edu.uagrm.ficct.api.alertas;

import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contratos HTTP de las alertas operativas (Incremento 7, MOD-15; RF-08, RF-29; CU-28). */
public final class AlertasDtos {

  private AlertasDtos() {}

  /**
   * Reglas que se revisan (FEAT-ANA-001). Cada una exige consultar su fuente; atender exige además
   * poder operarla.
   */
  public enum Regla {
    SEGUIMIENTO_VENCIDO(
        "Seguimiento vencido",
        "Oficios con la fecha de seguimiento alcanzada y sin respuesta registrada.",
        Permiso.CONSULTAR_CORRESPONDENCIA,
        Permiso.REGISTRAR_CORRESPONDENCIA),
    SOLICITUDES_SIN_RESULTADO(
        "Solicitudes sin resultado",
        "Recepciones ya cerradas con solicitudes recibidas o en revisión. No hay un plazo definido"
            + " para resolverlas.",
        Permiso.CONSULTAR_SOLICITUDES,
        Permiso.REVISAR_SOLICITUDES),
    CAPACIDAD_SOBRE_LIMITE(
        "Capacidad por encima del límite de aviso",
        "Ofertas no cerradas con grupos por encima del límite de aviso y sin la aprobación del"
            + " Vicedecano.",
        Permiso.CONSULTAR_OFERTA,
        Permiso.REGISTRAR_OFERTA);

    private final String nombre;
    private final String descripcion;
    private final Permiso consulta;
    private final Permiso operacion;

    Regla(String nombre, String descripcion, Permiso consulta, Permiso operacion) {
      this.nombre = nombre;
      this.descripcion = descripcion;
      this.consulta = consulta;
      this.operacion = operacion;
    }

    public String nombre() {
      return nombre;
    }

    public String descripcion() {
      return descripcion;
    }

    Permiso consulta() {
      return consulta;
    }

    Permiso operacion() {
      return operacion;
    }
  }

  public enum EstadoAlerta {
    PENDIENTE,
    ATENDIDA
  }

  public record Atencion(
      EstadoAlerta estado, String nota, Instant registradoEn, Persona registradoPor) {}

  /**
   * Una alerta vigente. {@code condicion} identifica el hecho que la causa: si cambia, es otra
   * alerta. {@code desde} es la fecha del hecho. Las atenciones van de la última a la primera.
   */
  public record Alerta(
      Regla regla,
      long entidadId,
      String condicion,
      String titulo,
      String motivo,
      List<String> factores,
      String fuente,
      String periodo,
      LocalDate desde,
      String limitacion,
      EstadoAlerta estado,
      boolean puedeAtender,
      List<Atencion> atenciones) {}

  public record ReglaRevisada(Regla regla, String nombre, String descripcion) {}

  /** De la más antigua a la más reciente según la fecha del hecho. */
  public record RespuestaAlertas(
      Instant calculadoEn, List<ReglaRevisada> reglas, List<Alerta> alertas, String aviso) {}

  public record NuevaAtencion(
      @NotNull Regla regla,
      @NotNull Long entidadId,
      @NotBlank @Size(max = 40) String condicion,
      @NotNull EstadoAlerta estado,
      @NotBlank @Size(max = 1000) String nota) {}
}
