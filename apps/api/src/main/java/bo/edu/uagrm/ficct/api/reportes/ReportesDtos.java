package bo.edu.uagrm.ficct.api.reportes;

import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Contratos HTTP de reportes y tablero (Incremento 7, MOD-16; RF-33, CU-30). Solo cifras agregadas,
 * sin datos personales. Un valor nulo significa «sin datos», nunca cero.
 */
public final class ReportesDtos {

  private ReportesDtos() {}

  /** Área de un reporte; cada una exige consultar su fuente. */
  public enum Area {
    CORRESPONDENCIA("Correspondencia y seguimientos", Permiso.CONSULTAR_CORRESPONDENCIA),
    TRAMITES("Trámites", Permiso.CONSULTAR_SOLICITUDES),
    OFERTA("Oferta académica", Permiso.CONSULTAR_OFERTA),
    POA("POA", Permiso.CONSULTAR_POA),
    EVENTOS("Eventos institucionales", Permiso.CONSULTAR_MEMORIA),
    ALERTAS("Alertas", Permiso.CONSULTAR_ALERTAS);

    private final String titulo;
    private final Permiso consulta;

    Area(String titulo, Permiso consulta) {
      this.titulo = titulo;
      this.consulta = consulta;
    }

    public String titulo() {
      return titulo;
    }

    Permiso consulta() {
      return consulta;
    }
  }

  public enum Unidad {
    CANTIDAD,
    PORCENTAJE,
    BOLIVIANOS
  }

  /** Filtros opcionales; cada área usa los suyos. */
  public record Filtro(LocalDate desde, LocalDate hasta, String periodo, Integer gestion) {}

  /** {@code valor} nulo: no hay datos con qué calcularlo. */
  public record Cifra(
      String clave, String nombre, BigDecimal valor, Unidad unidad, String detalle) {}

  public record Columna(String nombre, Unidad unidad) {}

  public record Fila(String nombre, List<BigDecimal> valores) {}

  public record Tabla(
      String clave, String titulo, String encabezado, List<Columna> columnas, List<Fila> filas) {}

  /**
   * Cifras de un área. {@code actualizadoEn} es el último registro considerado (nulo sin registros)
   * y {@code calculadoEn}, el momento de la consulta.
   */
  public record Reporte(
      Area area,
      String titulo,
      String fuente,
      String periodo,
      Instant actualizadoEn,
      Instant calculadoEn,
      /** No hay ningún registro en el periodo. */
      boolean sinRegistros,
      List<Cifra> cifras,
      List<Tabla> tablas,
      /** Datos incompletos que cambian la lectura de las cifras. */
      List<String> avisos,
      List<String> limitaciones) {}

  public record OpcionArea(Area area, String titulo) {}

  /** Áreas que la persona puede ver y valores de los filtros (vacíos si no hay registros). */
  public record Opciones(
      List<OpcionArea> areas,
      LocalDate desde,
      LocalDate hasta,
      List<String> periodosTramites,
      List<String> periodosOferta,
      List<Integer> gestionesPoa) {}

  public record DatoNecesario(String nombre, String registrado, String falta) {}

  /** No hay estimaciones: {@code disponible} es falso hasta que se resuelva DEC-T-006. */
  public record Estimaciones(
      boolean disponible, Instant calculadoEn, String motivo, List<DatoNecesario> datos) {}
}
