package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.Avance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.EstadoActividad;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaActividad;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevoAvance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ResumenGestion;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL explícito del POA. Tablas de solo inserción; el avance vigente es el último registrado. */
@Repository
public class PoaRepositorio {

  private static final String RESUMEN =
      """
      WITH ultimo AS (
        SELECT DISTINCT ON (actividad_id) actividad_id, estado, porcentaje_avance, monto_ejecutado
        FROM poa_avance ORDER BY actividad_id, id DESC)
      SELECT g.id, g.anio, g.presupuesto_total, g.observacion, g.documento_id, g.registrado_en,
        g.registrado_por_id, u.nombre_completo AS registrado_por_nombre,
        d.nombre_original, d.tamano_bytes,
        count(a.id) AS actividades,
        count(*) FILTER (WHERE x.estado = 'CUMPLIDA') AS cumplidas,
        count(*) FILTER (WHERE x.estado = 'EN_CURSO') AS en_curso,
        COALESCE(avg(CASE WHEN a.id IS NULL THEN NULL ELSE COALESCE(x.porcentaje_avance, 0) END),
          0) AS avance,
        COALESCE(sum(a.presupuesto_asignado), 0) AS asignado,
        COALESCE(sum(x.monto_ejecutado), 0) AS ejecutado
      FROM poa_gestion g
      JOIN usuarios u ON u.id = g.registrado_por_id
      JOIN planificacion_documento d ON d.id = g.documento_id
      LEFT JOIN poa_actividad a ON a.gestion_id = g.id
      LEFT JOIN ultimo x ON x.actividad_id = a.id
      """;

  private static final String AGRUPAR =
      " GROUP BY g.id, u.nombre_completo, d.nombre_original, d.tamano_bytes";

  /** Resumen con los campos del detalle que no van en la comparación. */
  record GestionCompleta(
      ResumenGestion resumen, String observacion, long documentoId, String nombre, long tamano) {}

  record FilaActividad(
      long id, int orden, String descripcion, String meta, BigDecimal presupuestoAsignado) {}

  private final NamedParameterJdbcTemplate jdbc;

  PoaRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  List<GestionCompleta> gestiones() {
    return jdbc.query(RESUMEN + AGRUPAR + " ORDER BY g.anio DESC", (rs, n) -> gestion(rs));
  }

  Optional<GestionCompleta> gestion(long id) {
    return jdbc
        .query(
            RESUMEN + " WHERE g.id = :id" + AGRUPAR,
            new MapSqlParameterSource("id", id),
            (rs, n) -> gestion(rs))
        .stream()
        .findFirst();
  }

  boolean existeAnio(int anio) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM poa_gestion WHERE anio = :anio)",
            new MapSqlParameterSource("anio", anio),
            Boolean.class));
  }

  long insertarGestion(
      int anio,
      BigDecimal total,
      long documentoId,
      String observacion,
      Instant ahora,
      long actorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO poa_gestion (anio, presupuesto_total, documento_id, observacion,
          registrado_en, registrado_por_id)
        VALUES (:anio, :total, :documento, :observacion, :ahora, :actor) RETURNING id
        """,
        new MapSqlParameterSource("anio", anio)
            .addValue("total", total)
            .addValue("documento", documentoId)
            .addValue("observacion", observacion)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId),
        Long.class);
  }

  void insertarActividad(long gestionId, int orden, NuevaActividad a) {
    jdbc.update(
        """
        INSERT INTO poa_actividad (gestion_id, orden, descripcion, meta, presupuesto_asignado)
        VALUES (:gestion, :orden, :descripcion, :meta, :presupuesto)
        """,
        new MapSqlParameterSource("gestion", gestionId)
            .addValue("orden", orden)
            .addValue("descripcion", a.descripcion().strip())
            .addValue("meta", a.meta().strip())
            .addValue("presupuesto", a.presupuestoAsignado()));
  }

  List<FilaActividad> actividades(long gestionId) {
    return jdbc.query(
        "SELECT * FROM poa_actividad WHERE gestion_id = :id ORDER BY orden",
        new MapSqlParameterSource("id", gestionId),
        (rs, n) ->
            new FilaActividad(
                rs.getLong("id"),
                rs.getInt("orden"),
                rs.getString("descripcion"),
                rs.getString("meta"),
                rs.getBigDecimal("presupuesto_asignado")));
  }

  /** Gestión de la actividad, bloqueando la actividad para serializar sus avances. */
  Optional<Long> gestionDeActividad(long actividadId) {
    return jdbc
        .query(
            "SELECT gestion_id FROM poa_actividad WHERE id = :id FOR UPDATE",
            new MapSqlParameterSource("id", actividadId),
            (rs, n) -> rs.getLong(1))
        .stream()
        .findFirst();
  }

  Optional<LocalDate> ultimaFechaCorte(long actividadId) {
    return jdbc
        .query(
            "SELECT fecha_corte FROM poa_avance WHERE actividad_id = :id ORDER BY id DESC LIMIT 1",
            new MapSqlParameterSource("id", actividadId),
            (rs, n) -> rs.getObject(1, LocalDate.class))
        .stream()
        .findFirst();
  }

  void insertarAvance(
      long actividadId,
      NuevoAvance s,
      String observacion,
      Long documentoId,
      Instant ahora,
      long actorId) {
    jdbc.update(
        """
        INSERT INTO poa_avance (actividad_id, fecha_corte, porcentaje_avance, monto_ejecutado,
          estado, observacion, documento_id, registrado_en, registrado_por_id)
        VALUES (:actividad, :corte, :porcentaje, :monto, :estado, :observacion, :documento,
          :ahora, :actor)
        """,
        new MapSqlParameterSource("actividad", actividadId)
            .addValue("corte", s.fechaCorte())
            .addValue("porcentaje", s.porcentajeAvance())
            .addValue("monto", s.montoEjecutado())
            .addValue("estado", s.estado().name())
            .addValue("observacion", observacion)
            .addValue("documento", documentoId)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId));
  }

  /** Avances de las actividades de una gestión, del último al primero. */
  List<FilaAvance> avances(long gestionId) {
    return jdbc.query(
        """
        SELECT v.*, u.nombre_completo AS registrado_por_nombre, d.nombre_original, d.tamano_bytes
        FROM poa_avance v
        JOIN poa_actividad a ON a.id = v.actividad_id
        JOIN usuarios u ON u.id = v.registrado_por_id
        LEFT JOIN planificacion_documento d ON d.id = v.documento_id
        WHERE a.gestion_id = :id ORDER BY v.id DESC
        """,
        new MapSqlParameterSource("id", gestionId),
        (rs, n) ->
            new FilaAvance(
                rs.getLong("actividad_id"),
                new Avance(
                    rs.getLong("id"),
                    rs.getObject("fecha_corte", LocalDate.class),
                    rs.getBigDecimal("porcentaje_avance"),
                    rs.getBigDecimal("monto_ejecutado"),
                    EstadoActividad.valueOf(rs.getString("estado")),
                    rs.getString("observacion"),
                    DocumentosPlanificacion.documentoDe(rs),
                    rs.getTimestamp("registrado_en").toInstant(),
                    new Persona(
                        rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre")))));
  }

  record FilaAvance(long actividadId, Avance avance) {}

  /** El documento pertenece a la gestión (respaldo o documento de un avance). */
  boolean documentoDeGestion(long gestionId, long documentoId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM poa_gestion WHERE id = :g AND documento_id = :d)
              OR EXISTS (SELECT 1 FROM poa_avance v JOIN poa_actividad a ON a.id = v.actividad_id
                WHERE a.gestion_id = :g AND v.documento_id = :d)
            """,
            new MapSqlParameterSource("g", gestionId).addValue("d", documentoId),
            Boolean.class));
  }

  private static GestionCompleta gestion(ResultSet rs) throws SQLException {
    int actividades = rs.getInt("actividades");
    int cumplidas = rs.getInt("cumplidas");
    int enCurso = rs.getInt("en_curso");
    BigDecimal total = rs.getBigDecimal("presupuesto_total");
    BigDecimal ejecutado = rs.getBigDecimal("ejecutado");
    BigDecimal ejecucion =
        total.signum() == 0
            ? null
            : ejecutado.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP);
    ResumenGestion resumen =
        new ResumenGestion(
            rs.getLong("id"),
            rs.getInt("anio"),
            actividades,
            cumplidas,
            enCurso,
            actividades - cumplidas - enCurso,
            rs.getBigDecimal("avance").setScale(2, RoundingMode.HALF_UP),
            total,
            rs.getBigDecimal("asignado"),
            ejecutado,
            ejecucion,
            rs.getTimestamp("registrado_en").toInstant(),
            new Persona(rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre")));
    return new GestionCompleta(
        resumen,
        rs.getString("observacion"),
        rs.getLong("documento_id"),
        rs.getString("nombre_original"),
        rs.getLong("tamano_bytes"));
  }
}
