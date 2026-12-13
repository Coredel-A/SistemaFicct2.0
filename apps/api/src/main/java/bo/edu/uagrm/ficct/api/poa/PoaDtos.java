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

  /** El POA con firmas escaneado, o el PDF tal como lo entregó la unidad que lo elabora. */
  public enum TipoDocumento {
    FIRMADO,
    DIGITAL
  }

  public record NuevaActividad(
      @Size(max = 30) String codigo,
      @NotBlank @Size(max = 500) String descripcion,
      @Size(max = 500) String indicador,
      @Size(max = 500) String meta,
      @Size(max = 200) String responsable,
      @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2)
          BigDecimal presupuestoAsignado) {}

  /** Presupuesto de una partida de gasto, con el código y el texto del documento. */
  public record NuevaPartida(
      @Size(max = 30) String codigo,
      @NotBlank @Size(max = 300) String descripcion,
      @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal monto) {}

  /** Gestión completa con sus actividades; se registra una vez por año y no se modifica. */
  public record NuevaGestion(
      @NotNull @Min(2000) @Max(2100) Integer anio,
      @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal presupuestoTotal,
      @Size(max = 1000) String observacion,
      @NotEmpty @Size(max = 300) List<@Valid @NotNull NuevaActividad> actividades,
      @Size(max = 200) List<@Valid @NotNull NuevaPartida> partidas) {}

  /** Lo leído de un documento, por comprobar. Vacío lo que no se reconoció. */
  public record LecturaPoa(
      Integer anio,
      BigDecimal presupuestoTotal,
      boolean digital,
      List<ActividadLeida> actividades,
      List<PartidaLeida> partidas,
      List<String> avisos) {}

  public record ActividadLeida(
      String codigo,
      String descripcion,
      String indicador,
      String meta,
      String responsable,
      BigDecimal presupuesto) {}

  public record PartidaLeida(String codigo, String descripcion, BigDecimal monto) {}

  /** Avance a una fecha de corte; el monto ejecutado es el acumulado. */
  public record NuevoAvance(
      @NotNull LocalDate fechaCorte,
      @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
          BigDecimal porcentajeAvance,
      @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal montoEjecutado,
      @NotNull EstadoActividad estado,
      @Size(max = 1000) String observacion) {}

  /**
   * Una fila de la comparación entre gestiones. {@code conAvance} cuenta las actividades con algún
   * avance registrado: sin ninguno, no hay ejecución que informar.
   */
  public record ResumenGestion(
      long id,
      int anio,
      int actividades,
      int cumplidas,
      int enCurso,
      int pendientes,
      int conAvance,
      BigDecimal avancePromedio,
      BigDecimal presupuestoTotal,
      BigDecimal presupuestoAsignado,
      BigDecimal montoEjecutado,
      BigDecimal porcentajeEjecucion,
      boolean firmado,
      boolean digital,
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
      String codigo,
      String descripcion,
      String indicador,
      String meta,
      String responsable,
      BigDecimal presupuestoAsignado,
      Avance avance,
      List<Avance> historial) {}

  public record DetalleGestion(
      ResumenGestion gestion,
      String observacion,
      List<DocumentoPoa> documentos,
      boolean conMontos,
      List<Actividad> actividades,
      List<NuevaPartida> partidas,
      String aviso) {}

  /** Documento del POA; de cada tipo, el vigente es el primero. */
  public record DocumentoPoa(
      long id,
      TipoDocumento tipo,
      String nombre,
      long tamanoBytes,
      Instant registradoEn,
      Persona registradoPor) {}

  /** Datos de todas las gestiones, de la más antigua a la más reciente. */
  public record ReportePoa(
      boolean conMontos,
      List<ResumenGestion> gestiones,
      List<ActividadHistorica> actividades,
      List<PartidaHistorica> partidas) {}

  /** Una actividad que aparece con el mismo nombre en una o más gestiones. */
  public record ActividadHistorica(String descripcion, List<ActividadGestion> gestiones) {}

  public record ActividadGestion(
      int anio,
      String meta,
      BigDecimal presupuesto,
      BigDecimal ejecutado,
      BigDecimal avance,
      EstadoActividad estado) {}

  public record PartidaHistorica(String codigo, String descripcion, List<MontoGestion> gestiones) {}

  public record MontoGestion(int anio, BigDecimal monto) {}
}
