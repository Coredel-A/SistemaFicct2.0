package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ActividadGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.Avance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.DocumentoPoa;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.EstadoActividad;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaActividad;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaPartida;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevoAvance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ResumenGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.TipoDocumento;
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
      SELECT g.id, g.anio, g.presupuesto_total, g.observacion, g.registrado_en,
        g.registrado_por_id, u.nombre_completo AS registrado_por_nombre,
        EXISTS (SELECT 1 FROM poa_documento p
          WHERE p.gestion_id = g.id AND p.tipo = 'FIRMADO') AS firmado,
        EXISTS (SELECT 1 FROM poa_documento p
          WHERE p.gestion_id = g.id AND p.tipo = 'DIGITAL') AS digital,
        count(a.id) AS actividades,
        count(x.actividad_id) AS con_avance,
        count(*) FILTER (WHERE x.estado = 'CUMPLIDA') AS cumplidas,
        count(*) FILTER (WHERE x.estado = 'EN_CURSO') AS en_curso,
        COALESCE(avg(CASE WHEN a.id IS NULL THEN NULL ELSE COALESCE(x.porcentaje_avance, 0) END),
          0) AS avance,
        COALESCE(sum(a.presupuesto_asignado), 0) AS asignado,
        COALESCE(sum(x.monto_ejecutado), 0) AS ejecutado
      FROM poa_gestion g
      JOIN usuarios u ON u.id = g.registrado_por_id
      LEFT JOIN poa_actividad a ON a.gestion_id = g.id
      LEFT JOIN ultimo x ON x.actividad_id = a.id
      """;

  private static final String AGRUPAR = " GROUP BY g.id, u.nombre_completo";

  /** Resumen con los campos del detalle que no van en la comparación. */
  record GestionCompleta(ResumenGestion resumen, String observacion) {}

  record FilaActividad(
      long id,
      int orden,
      String codigo,
      String descripcion,
      String indicador,
      String meta,
      String responsable,
      BigDecimal presupuestoAsignado) {}

  /** Una actividad con su gestión, para el análisis histórico. */
  record FilaHistorica(String descripcion, ActividadGestion datos) {}

  record FilaPartida(int anio, NuevaPartida partida) {}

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
      int anio, BigDecimal total, String observacion, Instant ahora, long actorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO poa_gestion (anio, presupuesto_total, observacion, registrado_en,
          registrado_por_id)
        VALUES (:anio, :total, :observacion, :ahora, :actor) RETURNING id
        """,
        new MapSqlParameterSource("anio", anio)
            .addValue("total", total)
            .addValue("observacion", observacion)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId),
        Long.class);
  }

  void insertarActividad(long gestionId, int orden, NuevaActividad a) {
    jdbc.update(
        """
        INSERT INTO poa_actividad (gestion_id, orden, codigo, descripcion, indicador, meta,
          responsable, presupuesto_asignado)
        VALUES (:gestion, :orden, :codigo, :descripcion, :indicador, :meta, :responsable,
          :presupuesto)
        """,
        new MapSqlParameterSource("gestion", gestionId)
            .addValue("orden", orden)
            .addValue("descripcion", a.descripcion().strip())
            .addValue("codigo", PoaService.texto(a.codigo()))
            .addValue("indicador", PoaService.texto(a.indicador()))
            .addValue("meta", PoaService.texto(a.meta()))
            .addValue("responsable", PoaService.texto(a.responsable()))
            .addValue("presupuesto", a.presupuestoAsignado()));
  }

  void insertarPartida(long gestionId, int orden, NuevaPartida p) {
    jdbc.update(
        """
        INSERT INTO poa_partida (gestion_id, orden, codigo, descripcion, monto)
        VALUES (:gestion, :orden, :codigo, :descripcion, :monto)
        """,
        new MapSqlParameterSource("gestion", gestionId)
            .addValue("orden", orden)
            .addValue("codigo", PoaService.texto(p.codigo()))
            .addValue("descripcion", p.descripcion().strip())
            .addValue("monto", p.monto()));
  }

  void insertarDocumento(
      long gestionId, TipoDocumento tipo, long documentoId, Instant ahora, long actorId) {
    jdbc.update(
        """
        INSERT INTO poa_documento (gestion_id, tipo, documento_id, registrado_en,
          registrado_por_id)
        VALUES (:gestion, :tipo, :documento, :ahora, :actor)
        """,
        new MapSqlParameterSource("gestion", gestionId)
            .addValue("tipo", tipo.name())
            .addValue("documento", documentoId)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId));
  }

  /** Documentos de la gestión, del último al primero. */
  List<DocumentoPoa> documentos(long gestionId) {
    return jdbc.query(
        """
        SELECT p.tipo, p.registrado_en, p.registrado_por_id, u.nombre_completo,
          d.id, d.nombre_original, d.tamano_bytes
        FROM poa_documento p
        JOIN planificacion_documento d ON d.id = p.documento_id
        JOIN usuarios u ON u.id = p.registrado_por_id
        WHERE p.gestion_id = :id ORDER BY p.id DESC
        """,
        new MapSqlParameterSource("id", gestionId),
        (rs, n) ->
            new DocumentoPoa(
                rs.getLong("id"),
                TipoDocumento.valueOf(rs.getString("tipo")),
                rs.getString("nombre_original"),
                rs.getLong("tamano_bytes"),
                rs.getTimestamp("registrado_en").toInstant(),
                new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
  }

  /** Partidas de una gestión o, sin id, de todas, por año y en su orden. */
  List<FilaPartida> partidas(Long gestionId) {
    return jdbc.query(
        """
        SELECT g.anio, p.codigo, p.descripcion, p.monto
        FROM poa_partida p JOIN poa_gestion g ON g.id = p.gestion_id
        WHERE CAST(:id AS BIGINT) IS NULL OR g.id = CAST(:id AS BIGINT)
        ORDER BY g.anio, p.orden
        """,
        new MapSqlParameterSource("id", gestionId),
        (rs, n) ->
            new FilaPartida(
                rs.getInt("anio"),
                new NuevaPartida(
                    rs.getString("codigo"),
                    rs.getString("descripcion"),
                    rs.getBigDecimal("monto"))));
  }

  /** Actividades de todas las gestiones con su avance vigente, por año y en su orden. */
  List<FilaHistorica> historico() {
    return jdbc.query(
        """
        SELECT g.anio, a.descripcion, a.meta, a.presupuesto_asignado, x.estado,
          x.porcentaje_avance, x.monto_ejecutado
        FROM poa_actividad a
        JOIN poa_gestion g ON g.id = a.gestion_id
        LEFT JOIN LATERAL (SELECT * FROM poa_avance v WHERE v.actividad_id = a.id
          ORDER BY v.id DESC LIMIT 1) x ON TRUE
        ORDER BY g.anio, a.orden
        """,
        (rs, n) -> {
          String estado = rs.getString("estado");
          return new FilaHistorica(
              rs.getString("descripcion"),
              new ActividadGestion(
                  rs.getInt("anio"),
                  rs.getString("meta"),
                  rs.getBigDecimal("presupuesto_asignado"),
                  rs.getBigDecimal("monto_ejecutado"),
                  rs.getBigDecimal("porcentaje_avance"),
                  estado == null ? null : EstadoActividad.valueOf(estado)));
        });
  }

  List<FilaActividad> actividades(long gestionId) {
    return jdbc.query(
        "SELECT * FROM poa_actividad WHERE gestion_id = :id ORDER BY orden",
        new MapSqlParameterSource("id", gestionId),
        (rs, n) ->
            new FilaActividad(
                rs.getLong("id"),
                rs.getInt("orden"),
                rs.getString("codigo"),
                rs.getString("descripcion"),
                rs.getString("indicador"),
                rs.getString("meta"),
                rs.getString("responsable"),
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
            SELECT EXISTS (SELECT 1 FROM poa_documento WHERE gestion_id = :g AND documento_id = :d)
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
            rs.getInt("con_avance"),
            rs.getBigDecimal("avance").setScale(2, RoundingMode.HALF_UP),
            total,
            rs.getBigDecimal("asignado"),
            ejecutado,
            ejecucion,
            rs.getBoolean("firmado"),
            rs.getBoolean("digital"),
            rs.getTimestamp("registrado_en").toInstant(),
            new Persona(rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre")));
    return new GestionCompleta(resumen, rs.getString("observacion"));
  }
}
