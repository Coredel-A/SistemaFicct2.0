package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Contratos HTTP del POA (Incremento 5, MOD-11; RF-22, CU-22). Los montos van vacíos para quien no
 * tiene {@code VER_MONTOS_POA} (solo Director).
 */
public final class PoaDtos {

  private PoaDtos() {}

  public enum EstadoActividad {
    PENDIENTE,
    EN_CURSO,
    CUMPLIDA
  }

  public record NuevaActividad(
      @NotBlank @Size(max = 500) String descripcion,
      @NotBlank @Size(max = 500) String meta,
      @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2)
          BigDecimal presupuestoAsignado) {}

  /** Gestión completa con sus actividades; se registra una vez por año y no se modifica. */
  public record NuevaGestion(
      @NotNull @Min(2000) @Max(2100) Integer anio,
      @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal presupuestoTotal,
      @Size(max = 1000) String observacion,
      @NotEmpty @Size(max = 300) List<@Valid @NotNull NuevaActividad> actividades) {}

  /** Avance a una fecha de corte; el monto ejecutado es el acumulado. */
  public record NuevoAvance(
      @NotNull LocalDate fechaCorte,
      @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
          BigDecimal porcentajeAvance,
      @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal montoEjecutado,
      @NotNull EstadoActividad estado,
      @Size(max = 1000) String observacion) {}

  /** Una fila de la comparación entre gestiones. */
  public record ResumenGestion(
      long id,
      int anio,
      int actividades,
      int cumplidas,
      int enCurso,
      int pendientes,
      BigDecimal avancePromedio,
      BigDecimal presupuestoTotal,
      BigDecimal presupuestoAsignado,
      BigDecimal montoEjecutado,
      BigDecimal porcentajeEjecucion,
      Instant registradoEn,
      Persona registradoPor) {}

  public record Avance(
      long id,
      LocalDate fechaCorte,
      BigDecimal porcentajeAvance,
      BigDecimal montoEjecutado,
      EstadoActividad estado,
      String observacion,
      Documento documento,
      Instant registradoEn,
      Persona registradoPor) {}

  /** {@code avance} es el vigente (el último), o nulo si aún no hay; el historial va del último. */
  public record Actividad(
      long id,
      int orden,
      String descripcion,
      String meta,
      BigDecimal presupuestoAsignado,
      Avance avance,
      List<Avance> historial) {}

  public record DetalleGestion(
      ResumenGestion gestion,
      String observacion,
      Documento documento,
      boolean conMontos,
      List<Actividad> actividades,
      String aviso) {}
}
