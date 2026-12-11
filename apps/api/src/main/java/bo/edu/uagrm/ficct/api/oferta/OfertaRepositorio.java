package bo.edu.uagrm.ficct.api.oferta;

import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Compartido;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.DocenteAsignado;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.DocumentoOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Grupo;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Modalidad;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Persona;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.QuienDicta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.ResumenOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Sesion;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.TipoDocumentoOferta;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.EstadosPlan.Sujeto;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Acceso a datos de la oferta por periodo con SQL explícito. Tablas de solo inserción. */
@Repository
public class OfertaRepositorio {

  private static final String RESUMEN =
      """
      SELECT o.*, mv.carrera_nombre, mv.numero AS malla_numero, u.nombre_completo,
        b.numero AS basada_en_numero, b.periodo AS basada_en_periodo,
        (SELECT count(*) FROM oferta_grupo g WHERE g.oferta_id = o.id) AS total_grupos,
        (SELECT count(*) FROM oferta_sesion s WHERE s.oferta_id = o.id) AS total_sesiones,
        %s AS estado
      FROM oferta_version o
      JOIN malla_version mv ON mv.id = o.malla_version_id
      JOIN usuarios u ON u.id = o.registrado_por_id
      LEFT JOIN oferta_version b ON b.id = o.basada_en_id
      """
          .formatted(Sujeto.OFERTA.sqlEstado("o.id"));

  /** Versión de malla sobre la que se construye una oferta: carrera y materias por sigla. */
  record MallaBase(String carreraCodigo, Map<String, Long> materiasPorSigla) {}

  /** Carrera de una oferta existente (para validar la oferta base). */
  record OfertaBase(long id, String carreraCodigo) {}

  private final NamedParameterJdbcTemplate jdbc;

  public OfertaRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  List<Modalidad> modalidades() {
    return jdbc.query(
        "SELECT * FROM modalidad ORDER BY habilitada DESC, nombre",
        (rs, n) ->
            new Modalidad(
                rs.getString("codigo"), rs.getString("nombre"), rs.getBoolean("habilitada")));
  }

  Optional<MallaBase> malla(long mallaVersionId) {
    MapSqlParameterSource p = new MapSqlParameterSource("id", mallaVersionId);
    List<String> carrera =
        jdbc.queryForList(
            "SELECT carrera_codigo FROM malla_version WHERE id = :id", p, String.class);
    if (carrera.isEmpty()) {
      return Optional.empty();
    }
    Map<String, Long> materias = new HashMap<>();
    jdbc.query(
        "SELECT id, sigla FROM malla_materia WHERE version_id = :id",
        p,
        rs -> {
          materias.put(rs.getString("sigla").toUpperCase(Locale.ROOT), rs.getLong("id"));
        });
    return Optional.of(new MallaBase(carrera.getFirst(), materias));
  }

  Optional<OfertaBase> ofertaBase(long id) {
    return jdbc
        .query(
            "SELECT id, carrera_codigo FROM oferta_version WHERE id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) -> new OfertaBase(rs.getLong("id"), rs.getString("carrera_codigo")))
        .stream()
        .findFirst();
  }

  /** Serializa la numeración de ofertas de una carrera y periodo dentro de la transacción. */
  void bloquear(String carreraCodigo, String periodo) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('oferta:' || :carrera || ':' || :periodo))",
        new MapSqlParameterSource().addValue("carrera", carreraCodigo).addValue("periodo", periodo),
        rs -> {});
  }

  /** Estado de la última oferta registrada de la carrera y el periodo, si hay alguna. */
  Optional<EstadoPlan> estadoUltima(String carreraCodigo, String periodo) {
    return jdbc
        .query(
            ("SELECT %s AS estado FROM oferta_version o"
                    + " WHERE o.carrera_codigo = :carrera AND o.periodo = :periodo"
                    + " ORDER BY o.numero DESC LIMIT 1")
                .formatted(Sujeto.OFERTA.sqlEstado("o.id")),
            new MapSqlParameterSource()
                .addValue("carrera", carreraCodigo)
                .addValue("periodo", periodo),
            (rs, n) -> EstadoPlan.valueOf(rs.getString("estado")))
        .stream()
        .findFirst();
  }

  int siguienteNumero(String carreraCodigo, String periodo) {
    return jdbc.queryForObject(
        """
        SELECT COALESCE(MAX(numero), 0) + 1 FROM oferta_version
        WHERE carrera_codigo = :carrera AND periodo = :periodo
        """,
        new MapSqlParameterSource().addValue("carrera", carreraCodigo).addValue("periodo", periodo),
        Integer.class);
  }

  long insertarOferta(
      String carreraCodigo,
      String periodo,
      int numero,
      long mallaVersionId,
      Long basadaEnId,
      String fuente,
      String oficioCorreccion,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO oferta_version (carrera_codigo, periodo, numero, malla_version_id, basada_en_id,
          fuente, oficio_correccion, registrado_en, registrado_por_id)
        VALUES (:carrera, :periodo, :numero, :malla, :basadaEn, :fuente, :oficio, :registradoEn,
          :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("carrera", carreraCodigo)
            .addValue("periodo", periodo)
            .addValue("numero", numero)
            .addValue("malla", mallaVersionId)
            .addValue("basadaEn", basadaEnId)
            .addValue("fuente", fuente)
            .addValue("oficio", oficioCorreccion)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  long insertarGrupo(
      long ofertaId,
      long mallaVersionId,
      long materiaId,
      int orden,
      String codigo,
      String modalidad,
      Integer capacidad,
      String capacidadOrigen,
      Long docenteId) {
    return jdbc.queryForObject(
        """
        INSERT INTO oferta_grupo (oferta_id, malla_version_id, materia_id, orden, codigo, modalidad,
          capacidad, capacidad_origen, docente_id)
        VALUES (:oferta, :malla, :materia, :orden, :codigo, :modalidad, :capacidad, :origen,
          :docente)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("oferta", ofertaId)
            .addValue("malla", mallaVersionId)
            .addValue("materia", materiaId)
            .addValue("orden", orden)
            .addValue("codigo", codigo)
            .addValue("modalidad", modalidad)
            .addValue("capacidad", capacidad)
            .addValue("origen", capacidadOrigen)
            .addValue("docente", docenteId),
        Long.class);
  }

  void insertarCompartido(long grupoId, Compartido c) {
    jdbc.update(
        "INSERT INTO oferta_grupo_compartido (grupo_id, unidad, dicta)"
            + " VALUES (:grupo, :unidad, :dicta)",
        new MapSqlParameterSource()
            .addValue("grupo", grupoId)
            .addValue("unidad", c.unidad().strip())
            .addValue("dicta", c.dicta().name()));
  }

  void insertarDocumento(long ofertaId, TipoDocumentoOferta tipo, long documentoId) {
    jdbc.update(
        "INSERT INTO oferta_documento (oferta_id, tipo, documento_id)"
            + " VALUES (:oferta, :tipo, :documento)",
        new MapSqlParameterSource()
            .addValue("oferta", ofertaId)
            .addValue("tipo", tipo.name())
            .addValue("documento", documentoId));
  }

  /** Cronogramas y autorizaciones, del más reciente al primero. */
  List<DocumentoOferta> documentos(long ofertaId) {
    return jdbc.query(
        """
        SELECT od.tipo, od.documento_id, d.nombre_original, d.tamano_bytes, d.registrado_en,
          d.registrado_por_id, u.nombre_completo
        FROM oferta_documento od
        JOIN planificacion_documento d ON d.id = od.documento_id
        JOIN usuarios u ON u.id = d.registrado_por_id
        WHERE od.oferta_id = :id
        ORDER BY od.id DESC
        """,
        new MapSqlParameterSource("id", ofertaId),
        (rs, n) ->
            new DocumentoOferta(
                TipoDocumentoOferta.valueOf(rs.getString("tipo")),
                DocumentosPlanificacion.documentoDe(rs),
                rs.getTimestamp("registrado_en").toInstant(),
                new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
  }

  void insertarSesion(long ofertaId, long grupoId, int dia, LocalTime inicio, LocalTime fin) {
    jdbc.update(
        """
        INSERT INTO oferta_sesion (oferta_id, grupo_id, dia, hora_inicio, hora_fin)
        VALUES (:oferta, :grupo, :dia, :inicio, :fin)
        """,
        new MapSqlParameterSource()
            .addValue("oferta", ofertaId)
            .addValue("grupo", grupoId)
            .addValue("dia", dia)
            .addValue("inicio", inicio)
            .addValue("fin", fin));
  }

  Pagina<ResumenOferta> listar(String carreraCodigo, String periodo, int pagina, int tamano) {
    MapSqlParameterSource p = new MapSqlParameterSource();
    StringBuilder sql = new StringBuilder(RESUMEN).append(" WHERE TRUE");
    if (carreraCodigo != null) {
      sql.append(" AND o.carrera_codigo = :carrera");
      p.addValue("carrera", carreraCodigo);
    }
    if (periodo != null) {
      sql.append(" AND o.periodo = :periodo");
      p.addValue("periodo", periodo);
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY o.registrado_en DESC, o.id DESC",
        p,
        RESUMEN_OFERTA,
        pagina,
        tamano);
  }

  Optional<ResumenOferta> oferta(long id) {
    return jdbc
        .query(RESUMEN + " WHERE o.id = :id", new MapSqlParameterSource("id", id), RESUMEN_OFERTA)
        .stream()
        .findFirst();
  }

  List<Grupo> grupos(long ofertaId) {
    MapSqlParameterSource p = new MapSqlParameterSource("id", ofertaId);
    Map<Long, List<Sesion>> sesiones = new HashMap<>();
    jdbc.query(
        "SELECT * FROM oferta_sesion WHERE oferta_id = :id ORDER BY dia, hora_inicio, id",
        p,
        rs -> {
          sesiones
              .computeIfAbsent(rs.getLong("grupo_id"), k -> new ArrayList<>())
              .add(
                  new Sesion(
                      rs.getLong("id"),
                      rs.getInt("dia"),
                      rs.getObject("hora_inicio", LocalTime.class),
                      rs.getObject("hora_fin", LocalTime.class)));
        });
    Map<Long, Grupo> grupos = new LinkedHashMap<>();
    jdbc.query(
        """
        SELECT g.*, m.sigla, m.nombre AS materia_nombre, m.semestre, m.electiva,
          d.nombre_completo AS docente_nombre, gc.unidad, gc.dicta
        FROM oferta_grupo g
        JOIN malla_materia m ON m.id = g.materia_id
        LEFT JOIN docente d ON d.id = g.docente_id
        LEFT JOIN oferta_grupo_compartido gc ON gc.grupo_id = g.id
        WHERE g.oferta_id = :id
        ORDER BY g.orden
        """,
        p,
        rs -> {
          long id = rs.getLong("id");
          Long docenteId = rs.getObject("docente_id", Long.class);
          grupos.put(
              id,
              new Grupo(
                  id,
                  rs.getString("sigla"),
                  rs.getString("materia_nombre"),
                  rs.getObject("semestre", Integer.class),
                  rs.getBoolean("electiva"),
                  rs.getString("codigo"),
                  rs.getString("modalidad"),
                  rs.getObject("capacidad", Integer.class),
                  rs.getString("capacidad_origen"),
                  docenteId == null
                      ? null
                      : new DocenteAsignado(docenteId, rs.getString("docente_nombre")),
                  rs.getString("unidad") == null
                      ? null
                      : new Compartido(
                          rs.getString("unidad"), QuienDicta.valueOf(rs.getString("dicta"))),
                  sesiones.getOrDefault(id, List.of())));
        });
    return List.copyOf(grupos.values());
  }

  private static final RowMapper<ResumenOferta> RESUMEN_OFERTA =
      (rs, n) ->
          new ResumenOferta(
              rs.getLong("id"),
              rs.getString("carrera_codigo"),
              rs.getString("carrera_nombre"),
              rs.getString("periodo"),
              rs.getInt("numero"),
              rs.getLong("malla_version_id"),
              rs.getInt("malla_numero"),
              rs.getObject("basada_en_id", Long.class),
              rs.getObject("basada_en_numero", Integer.class),
              rs.getString("basada_en_periodo"),
              rs.getString("fuente"),
              rs.getInt("total_grupos"),
              rs.getInt("total_sesiones"),
              EstadoPlan.valueOf(rs.getString("estado")),
              rs.getString("oficio_correccion"),
              rs.getTimestamp("registrado_en").toInstant(),
              new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")));
}
