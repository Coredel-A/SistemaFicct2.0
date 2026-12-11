package bo.edu.uagrm.ficct.api.cobertura;

import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.CambioEstado;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.Cobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.EstadoCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.GrupoCubierto;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.NuevaCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.TipoCobertura;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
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

/** Acceso a datos de la cobertura docente. Tablas de solo inserción. */
@Repository
class CoberturaRepositorio {

  /** Coberturas con su estado y reemplazo actuales (los de su último cambio). */
  private static final String CONSULTA =
      """
      SELECT c.*, g.oferta_id, g.codigo, o.carrera_codigo, o.periodo, o.numero,
        m.sigla, m.nombre AS materia_nombre, u.nombre_completo,
        da.nombre_completo AS ausente_nombre,
        COALESCE(e.estado, 'POR_CUBRIR') AS estado, e.reemplazo_id,
        dr.nombre_completo AS reemplazo_nombre
      FROM cobertura_docente c
      JOIN oferta_grupo g ON g.id = c.grupo_id
      JOIN oferta_version o ON o.id = g.oferta_id
      JOIN malla_materia m ON m.id = g.materia_id
      JOIN usuarios u ON u.id = c.registrado_por_id
      LEFT JOIN docente da ON da.id = c.docente_ausente_id
      LEFT JOIN LATERAL (
        SELECT ce.estado, ce.reemplazo_id FROM cobertura_docente_estado ce
        WHERE ce.cobertura_id = c.id ORDER BY ce.secuencia DESC LIMIT 1
      ) e ON TRUE
      LEFT JOIN docente dr ON dr.id = e.reemplazo_id
      WHERE TRUE
      """;

  private final NamedParameterJdbcTemplate jdbc;

  CoberturaRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  Pagina<Cobertura> listar(EstadoCobertura estado, int pagina, int tamano) {
    MapSqlParameterSource p = new MapSqlParameterSource();
    String sql = CONSULTA;
    if (estado != null) {
      sql += " AND COALESCE(e.estado, 'POR_CUBRIR') = :estado";
      p.addValue("estado", estado.name());
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql,
        " ORDER BY (COALESCE(e.estado, 'POR_CUBRIR') = 'FINALIZADO'), c.desde DESC, c.id DESC",
        p,
        CoberturaRepositorio::cobertura,
        pagina,
        tamano);
  }

  Optional<Cobertura> cobertura(long id) {
    return jdbc
        .query(
            CONSULTA + " AND c.id = :id",
            new MapSqlParameterSource("id", id),
            CoberturaRepositorio::cobertura)
        .stream()
        .findFirst();
  }

  boolean existeGrupo(long grupoId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM oferta_grupo WHERE id = :id)",
            new MapSqlParameterSource("id", grupoId),
            Boolean.class));
  }

  long insertar(NuevaCobertura s, String nota, Instant ahora, long actorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO cobertura_docente (tipo, grupo_id, docente_ausente_id, desde, hasta, nota,
          registrado_en, registrado_por_id)
        VALUES (:tipo, :grupo, :ausente, :desde, :hasta, :nota, :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("tipo", s.tipo().name())
            .addValue("grupo", s.grupoId())
            .addValue("ausente", s.docenteAusenteId())
            .addValue("desde", s.desde())
            .addValue("hasta", s.hasta())
            .addValue("nota", nota)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId),
        Long.class);
  }

  /** Serializa los cambios de estado de una cobertura dentro de la transacción. */
  void bloquear(long id) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('cobertura:' || :id))",
        new MapSqlParameterSource("id", id),
        rs -> {});
  }

  void insertarEstado(
      long coberturaId,
      EstadoCobertura estado,
      Long reemplazoId,
      String observacion,
      Long documentoId,
      Instant ahora,
      long actorId) {
    jdbc.update(
        """
        INSERT INTO cobertura_docente_estado (cobertura_id, secuencia, estado, reemplazo_id,
          observacion, documento_id, registrado_en, registrado_por_id)
        VALUES (:cobertura,
          (SELECT COALESCE(MAX(secuencia), 0) + 1 FROM cobertura_docente_estado
            WHERE cobertura_id = :cobertura),
          :estado, :reemplazo, :observacion, :documento, :ahora, :actor)
        """,
        new MapSqlParameterSource()
            .addValue("cobertura", coberturaId)
            .addValue("estado", estado.name())
            .addValue("reemplazo", reemplazoId)
            .addValue("observacion", observacion)
            .addValue("documento", documentoId)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId));
  }

  List<CambioEstado> cambios(long coberturaId) {
    return jdbc.query(
        """
        SELECT e.*, d.nombre_original, d.tamano_bytes, u.nombre_completo,
          r.nombre_completo AS reemplazo_nombre
        FROM cobertura_docente_estado e
        JOIN usuarios u ON u.id = e.registrado_por_id
        LEFT JOIN docente r ON r.id = e.reemplazo_id
        LEFT JOIN planificacion_documento d ON d.id = e.documento_id
        WHERE e.cobertura_id = :id
        ORDER BY e.secuencia
        """,
        new MapSqlParameterSource("id", coberturaId),
        (rs, n) ->
            new CambioEstado(
                EstadoCobertura.valueOf(rs.getString("estado")),
                persona(rs, "reemplazo_id", "reemplazo_nombre"),
                rs.getString("observacion"),
                DocumentosPlanificacion.documentoDe(rs),
                rs.getTimestamp("registrado_en").toInstant(),
                persona(rs, "registrado_por_id", "nombre_completo")));
  }

  /**
   * Grupos cuyo horario se cruza con el del grupo cubierto y que dicta el reemplazo: los de la
   * misma oferta, y los que ya cubre en la misma carrera y periodo con fechas que coinciden.
   */
  List<String> choques(long coberturaId, long reemplazoId) {
    return jdbc.queryForList(
        """
        WITH cubierta AS (
          SELECT c.id, c.grupo_id, c.desde, c.hasta, g.oferta_id, o.carrera_codigo, o.periodo
          FROM cobertura_docente c
          JOIN oferta_grupo g ON g.id = c.grupo_id
          JOIN oferta_version o ON o.id = g.oferta_id
          WHERE c.id = :cobertura
        ), ocupados AS (
          SELECT g.id AS grupo_id FROM oferta_grupo g JOIN cubierta x ON x.oferta_id = g.oferta_id
          WHERE g.docente_id = :reemplazo AND g.id <> x.grupo_id
          UNION
          SELECT c.grupo_id FROM cobertura_docente c
          JOIN oferta_grupo g ON g.id = c.grupo_id
          JOIN oferta_version o ON o.id = g.oferta_id
          JOIN cubierta x ON x.id <> c.id AND x.carrera_codigo = o.carrera_codigo
            AND x.periodo = o.periodo
            AND (x.hasta IS NULL OR c.desde <= x.hasta) AND (c.hasta IS NULL OR x.desde <= c.hasta)
          JOIN LATERAL (
            SELECT ce.estado, ce.reemplazo_id FROM cobertura_docente_estado ce
            WHERE ce.cobertura_id = c.id ORDER BY ce.secuencia DESC LIMIT 1
          ) e ON e.reemplazo_id = :reemplazo AND e.estado IN ('PROPUESTO', 'DESIGNADO')
        )
        SELECT DISTINCT m.sigla || ' grupo ' || g.codigo AS nombre
        FROM cubierta x
        JOIN oferta_sesion a ON a.grupo_id = x.grupo_id
        JOIN ocupados oc ON TRUE
        JOIN oferta_sesion b ON b.grupo_id = oc.grupo_id AND b.dia = a.dia
          AND a.hora_inicio < b.hora_fin AND b.hora_inicio < a.hora_fin
        JOIN oferta_grupo g ON g.id = oc.grupo_id
        JOIN malla_materia m ON m.id = g.materia_id
        ORDER BY nombre
        """,
        new MapSqlParameterSource()
            .addValue("cobertura", coberturaId)
            .addValue("reemplazo", reemplazoId),
        String.class);
  }

  private static Persona persona(ResultSet rs, String id, String nombre) throws SQLException {
    Long valor = rs.getObject(id, Long.class);
    return valor == null ? null : new Persona(valor, rs.getString(nombre));
  }

  private static Cobertura cobertura(ResultSet rs, int n) throws SQLException {
    return new Cobertura(
        rs.getLong("id"),
        TipoCobertura.valueOf(rs.getString("tipo")),
        EstadoCobertura.valueOf(rs.getString("estado")),
        new GrupoCubierto(
            rs.getLong("grupo_id"),
            rs.getLong("oferta_id"),
            rs.getString("carrera_codigo"),
            rs.getString("periodo"),
            rs.getInt("numero"),
            rs.getString("sigla"),
            rs.getString("materia_nombre"),
            rs.getString("codigo")),
        persona(rs, "docente_ausente_id", "ausente_nombre"),
        persona(rs, "reemplazo_id", "reemplazo_nombre"),
        rs.getObject("desde", LocalDate.class),
        rs.getObject("hasta", LocalDate.class),
        rs.getString("nota"),
        rs.getTimestamp("registrado_en").toInstant(),
        persona(rs, "registrado_por_id", "nombre_completo"),
        List.of());
  }
}
