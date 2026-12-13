package bo.edu.uagrm.ficct.api.reportes;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Conteos para los reportes. Solo lectura y solo agregados: ningún dato de personas. */
@Repository
class ReportesRepositorio {

  record OficiosDelMes(YearMonth mes, long recibidos, long emitidos, long sinRespuesta) {}

  record EventosDelMes(YearMonth mes, long eventos, long asistentes) {}

  /** Primera y última fecha con registros; nulas si no hay ninguno. */
  record Extremos(LocalDate primera, LocalDate ultima) {}

  record InventarioOferta(long periodos, long grupos, long conCapacidad) {}

  private static final String FECHA_OFICIO = "(c.creado_en AT TIME ZONE :zona)::date";

  private final NamedParameterJdbcTemplate jdbc;

  ReportesRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  // ---------- correspondencia ----------

  Extremos extremosOficios(ZoneId zona) {
    return extremos(
        "SELECT min(%1$s), max(%1$s) FROM correspondencia c WHERE c.anulada_en IS NULL"
            .formatted(FECHA_OFICIO),
        new MapSqlParameterSource("zona", zona.getId()));
  }

  List<OficiosDelMes> oficiosPorMes(LocalDate desde, LocalDate hasta, ZoneId zona) {
    return jdbc.query(
        """
        SELECT to_char(%1$s, 'YYYY-MM') AS mes,
          count(*) FILTER (WHERE c.tipo = 'RECIBIDA') AS recibidos,
          count(*) FILTER (WHERE c.tipo = 'EMITIDA') AS emitidos,
          count(*) FILTER (WHERE c.respuesta_registrada_en IS NULL) AS sin_respuesta
        FROM correspondencia c
        WHERE c.anulada_en IS NULL AND %1$s BETWEEN :desde AND :hasta
        GROUP BY mes ORDER BY mes
        """
            .formatted(FECHA_OFICIO),
        rango(desde, hasta).addValue("zona", zona.getId()),
        (rs, n) ->
            new OficiosDelMes(
                YearMonth.parse(rs.getString("mes")),
                rs.getLong("recibidos"),
                rs.getLong("emitidos"),
                rs.getLong("sin_respuesta")));
  }

  Instant ultimoOficio(LocalDate desde, LocalDate hasta, ZoneId zona) {
    return instante(
        """
        SELECT max(GREATEST(c.creado_en, (SELECT max(a.registrado_en)
          FROM correspondencia_actuacion a WHERE a.correspondencia_id = c.id)))
        FROM correspondencia c
        WHERE c.anulada_en IS NULL AND %s BETWEEN :desde AND :hasta
        """
            .formatted(FECHA_OFICIO),
        rango(desde, hasta).addValue("zona", zona.getId()));
  }

  // ---------- trámites ----------

  private static final String SOLICITUDES =
      " FROM solicitud s WHERE s.anulada_en IS NULL"
          + " AND (CAST(:periodo AS text) IS NULL OR s.periodo = :periodo)";

  long solicitudes(String periodo) {
    return jdbc.queryForObject(
        "SELECT count(*)" + SOLICITUDES, new MapSqlParameterSource("periodo", periodo), Long.class);
  }

  /** Derivaciones a otra unidad sin una respuesta registrada. */
  long derivacionesSinRespuesta(String periodo) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM solicitud_actuacion d WHERE d.tipo = 'DERIVACION_EXTERNA'"
            + " AND NOT EXISTS (SELECT 1 FROM solicitud_actuacion r WHERE r.derivacion_id = d.id)"
            + " AND d.solicitud_id IN (SELECT s.id"
            + SOLICITUDES
            + ")",
        new MapSqlParameterSource("periodo", periodo),
        Long.class);
  }

  Instant ultimaSolicitud(String periodo) {
    return instante(
        "SELECT max(a.registrado_en) FROM solicitud_actuacion a WHERE a.solicitud_id IN"
            + " (SELECT s.id"
            + SOLICITUDES
            + ")",
        new MapSqlParameterSource("periodo", periodo));
  }

  // ---------- POA ----------

  Instant ultimoPoa(long gestionId) {
    return instante(
        """
        SELECT GREATEST(g.registrado_en, (SELECT max(v.registrado_en) FROM poa_avance v
          JOIN poa_actividad a ON a.id = v.actividad_id WHERE a.gestion_id = g.id))
        FROM poa_gestion g WHERE g.id = :id
        """,
        new MapSqlParameterSource("id", gestionId));
  }

  // ---------- eventos ----------

  Extremos extremosEventos() {
    return extremos(
        "SELECT min(fecha_inicio), max(fecha_inicio) FROM evento", new MapSqlParameterSource());
  }

  List<EventosDelMes> eventosPorMes(LocalDate desde, LocalDate hasta) {
    return jdbc.query(
        """
        SELECT to_char(e.fecha_inicio, 'YYYY-MM') AS mes, count(*) AS eventos,
          sum((SELECT count(*) FROM evento_participante p WHERE p.evento_id = e.id)) AS asistentes
        FROM evento e WHERE e.fecha_inicio BETWEEN :desde AND :hasta
        GROUP BY mes ORDER BY mes
        """,
        rango(desde, hasta),
        (rs, n) ->
            new EventosDelMes(
                YearMonth.parse(rs.getString("mes")),
                rs.getLong("eventos"),
                rs.getLong("asistentes")));
  }

  Instant ultimoEvento(LocalDate desde, LocalDate hasta) {
    return instante(
        """
        SELECT max(GREATEST(e.registrado_en, (SELECT max(p.registrado_en)
          FROM evento_participante p WHERE p.evento_id = e.id)))
        FROM evento e WHERE e.fecha_inicio BETWEEN :desde AND :hasta
        """,
        rango(desde, hasta));
  }

  // ---------- inventario para estimaciones ----------

  /** Sobre la última versión de la oferta de cada periodo. */
  InventarioOferta inventarioOferta() {
    return jdbc.queryForObject(
        """
        SELECT count(DISTINCT u.periodo) AS periodos, count(g.id) AS grupos,
          count(g.capacidad) AS con_capacidad
        FROM (SELECT DISTINCT ON (o.carrera_codigo, o.periodo) o.id, o.periodo
              FROM oferta_version o ORDER BY o.carrera_codigo, o.periodo, o.numero DESC) u
        LEFT JOIN oferta_grupo g ON g.oferta_id = u.id
        """,
        new MapSqlParameterSource(),
        (rs, n) ->
            new InventarioOferta(
                rs.getLong("periodos"), rs.getLong("grupos"), rs.getLong("con_capacidad")));
  }

  // ---------- comunes ----------

  private static MapSqlParameterSource rango(LocalDate desde, LocalDate hasta) {
    return new MapSqlParameterSource("desde", desde).addValue("hasta", hasta);
  }

  private Extremos extremos(String sql, MapSqlParameterSource p) {
    return jdbc.queryForObject(
        sql,
        p,
        (rs, n) ->
            new Extremos(rs.getObject(1, LocalDate.class), rs.getObject(2, LocalDate.class)));
  }

  /** La consulta devuelve siempre una fila; nulo si no hay registros. */
  private Instant instante(String sql, MapSqlParameterSource p) {
    Timestamp marca = jdbc.queryForObject(sql, p, Timestamp.class);
    return marca == null ? null : marca.toInstant();
  }
}
