package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.malla.MallaDtos.AnulacionRegistrada;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.CambioVigencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Documento;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Equivalencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Materia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.MateriaDePlan;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Persona;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Relacion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.ResumenVersion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.TipoRelacion;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos de la malla curricular con SQL explícito. Las tablas son de solo inserción (la
 * base de datos rechaza UPDATE, DELETE y TRUNCATE).
 */
@Repository
public class MallaRepositorio {

  private static final String RESUMEN =
      """
      SELECT v.*, u.nombre_completo, b.numero AS basada_en_numero,
        d.nombre_original AS doc_nombre, d.formato AS doc_formato, d.tamano_bytes AS doc_tamano,
        d.sha256 AS doc_sha256,
        (SELECT count(*) FROM malla_materia m WHERE m.version_id = v.id) AS total_materias,
        (SELECT count(*) FROM malla_materia m WHERE m.version_id = v.id AND m.electiva)
          AS total_electivas,
        (SELECT count(*) FROM malla_relacion r WHERE r.version_id = v.id) AS total_relaciones,
        COALESCE((SELECT mv.version_id FROM malla_vigencia mv
          WHERE mv.carrera_codigo = v.carrera_codigo AND mv.plan_codigo = v.plan_codigo
          ORDER BY mv.id DESC LIMIT 1) = v.id, FALSE) AS vigente
      FROM malla_version v
      JOIN usuarios u ON u.id = v.registrado_por_id
      LEFT JOIN malla_version b ON b.id = v.basada_en_id
      LEFT JOIN malla_documento d ON d.version_id = v.id
      """;

  /** Documento fuente con la clave interna de almacenamiento (nunca se expone por la API). */
  record DocumentoAlmacenado(Documento documento, String tipoContenido, String clave) {}

  private final NamedParameterJdbcTemplate jdbc;

  public MallaRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Serializa la numeración de versiones de una carrera dentro de la transacción. */
  void bloquearCarrera(String carreraCodigo) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('malla_version:' || :carrera))",
        new MapSqlParameterSource("carrera", carreraCodigo),
        rs -> {});
  }

  int siguienteNumero(String carreraCodigo) {
    return jdbc.queryForObject(
        "SELECT COALESCE(MAX(numero), 0) + 1 FROM malla_version WHERE carrera_codigo = :carrera",
        new MapSqlParameterSource("carrera", carreraCodigo),
        Integer.class);
  }

  boolean existe(long id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM malla_version WHERE id = :id)",
            new MapSqlParameterSource("id", id),
            Boolean.class));
  }

  long insertarVersion(
      String carreraCodigo,
      String carreraNombre,
      String planCodigo,
      int numero,
      String fuente,
      LocalDate vigenteDesde,
      Integer duracionAnios,
      Integer cantidadSemestres,
      Long basadaEnId,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO malla_version (carrera_codigo, carrera_nombre, plan_codigo, numero, fuente,
          vigente_desde, duracion_anios, cantidad_semestres, basada_en_id, registrado_en,
          registrado_por_id)
        VALUES (:carreraCodigo, :carreraNombre, :planCodigo, :numero, :fuente, :vigenteDesde,
          :duracion, :semestres, :basadaEn, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("carreraCodigo", carreraCodigo)
            .addValue("carreraNombre", carreraNombre)
            .addValue("planCodigo", planCodigo)
            .addValue("numero", numero)
            .addValue("fuente", fuente)
            .addValue("vigenteDesde", vigenteDesde)
            .addValue("duracion", duracionAnios)
            .addValue("semestres", cantidadSemestres)
            .addValue("basadaEn", basadaEnId)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  long insertarMateria(
      long versionId,
      int orden,
      String sigla,
      String nombre,
      Integer semestre,
      boolean electiva,
      String grupoElectivo,
      String area,
      String mencion) {
    return jdbc.queryForObject(
        """
        INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre, electiva,
          grupo_electivo, area, mencion)
        VALUES (:version, :orden, :sigla, :nombre, :semestre, :electiva, :grupoElectivo, :area,
          :mencion)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("version", versionId)
            .addValue("orden", orden)
            .addValue("sigla", sigla)
            .addValue("nombre", nombre)
            .addValue("semestre", semestre)
            .addValue("electiva", electiva)
            .addValue("grupoElectivo", grupoElectivo)
            .addValue("area", area)
            .addValue("mencion", mencion),
        Long.class);
  }

  void insertarRelacion(
      long versionId, TipoRelacion tipo, long origenId, long destinoId, String nota) {
    jdbc.update(
        """
        INSERT INTO malla_relacion (version_id, tipo, materia_origen_id, materia_destino_id, nota)
        VALUES (:version, :tipo, :origen, :destino, :nota)
        """,
        new MapSqlParameterSource()
            .addValue("version", versionId)
            .addValue("tipo", tipo.name())
            .addValue("origen", origenId)
            .addValue("destino", destinoId)
            .addValue("nota", nota));
  }

  void insertarDocumento(
      long versionId,
      String nombre,
      String formato,
      String tipoContenido,
      long tamano,
      String sha256,
      String clave,
      Instant registradoEn,
      long registradoPorId) {
    jdbc.update(
        """
        INSERT INTO malla_documento (version_id, nombre_original, formato, tipo_contenido,
          tamano_bytes, sha256, clave_almacenamiento, registrado_en, registrado_por_id)
        VALUES (:version, :nombre, :formato, :tipo, :tamano, :sha256, :clave, :registradoEn,
          :registradoPor)
        """,
        new MapSqlParameterSource()
            .addValue("version", versionId)
            .addValue("nombre", nombre)
            .addValue("formato", formato)
            .addValue("tipo", tipoContenido)
            .addValue("tamano", tamano)
            .addValue("sha256", sha256)
            .addValue("clave", clave)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId));
  }

  Optional<DocumentoAlmacenado> documento(long versionId) {
    return jdbc
        .query(
            "SELECT * FROM malla_documento WHERE version_id = :id",
            new MapSqlParameterSource("id", versionId),
            (rs, n) ->
                new DocumentoAlmacenado(
                    new Documento(
                        rs.getString("nombre_original"),
                        rs.getString("formato"),
                        rs.getLong("tamano_bytes"),
                        rs.getString("sha256")),
                    rs.getString("tipo_contenido"),
                    rs.getString("clave_almacenamiento")))
        .stream()
        .findFirst();
  }

  Pagina<ResumenVersion> versiones(String carreraCodigo, int pagina, int tamano) {
    MapSqlParameterSource p = new MapSqlParameterSource("carrera", carreraCodigo);
    String filtro = carreraCodigo == null ? "" : " WHERE v.carrera_codigo = :carrera";
    return ConsultaPaginada.ejecutar(
        jdbc,
        RESUMEN + filtro,
        " ORDER BY v.carrera_codigo, v.numero DESC, v.id DESC",
        p,
        RESUMEN_VERSION,
        pagina,
        tamano);
  }

  Optional<ResumenVersion> version(long id) {
    return jdbc
        .query(RESUMEN + " WHERE v.id = :id", new MapSqlParameterSource("id", id), RESUMEN_VERSION)
        .stream()
        .findFirst();
  }

  List<Materia> materias(long versionId) {
    return jdbc.query(
        "SELECT * FROM malla_materia WHERE version_id = :id ORDER BY orden",
        new MapSqlParameterSource("id", versionId),
        (rs, n) ->
            new Materia(
                rs.getLong("id"),
                rs.getString("sigla"),
                rs.getString("nombre"),
                rs.getObject("semestre", Integer.class),
                rs.getBoolean("electiva"),
                rs.getString("grupo_electivo"),
                rs.getString("area"),
                rs.getString("mencion")));
  }

  List<Relacion> relaciones(long versionId) {
    return jdbc.query(
        """
        SELECT r.id, r.tipo, o.sigla AS origen, d.sigla AS destino, r.nota
        FROM malla_relacion r
        JOIN malla_materia o ON o.id = r.materia_origen_id
        JOIN malla_materia d ON d.id = r.materia_destino_id
        WHERE r.version_id = :id
        ORDER BY r.id
        """,
        new MapSqlParameterSource("id", versionId),
        (rs, n) ->
            new Relacion(
                rs.getLong("id"),
                TipoRelacion.valueOf(rs.getString("tipo")),
                rs.getString("origen"),
                rs.getString("destino"),
                rs.getString("nota")));
  }

  private static final RowMapper<ResumenVersion> RESUMEN_VERSION =
      (rs, n) -> {
        Timestamp registrado = rs.getTimestamp("registrado_en");
        return new ResumenVersion(
            rs.getLong("id"),
            rs.getString("carrera_codigo"),
            rs.getString("carrera_nombre"),
            rs.getString("plan_codigo"),
            rs.getInt("numero"),
            rs.getString("fuente"),
            rs.getObject("vigente_desde", LocalDate.class),
            rs.getString("observacion"),
            rs.getObject("basada_en_id", Long.class),
            rs.getObject("basada_en_numero", Integer.class),
            rs.getObject("duracion_anios", Integer.class),
            rs.getObject("cantidad_semestres", Integer.class),
            rs.getString("doc_nombre") == null
                ? null
                : new Documento(
                    rs.getString("doc_nombre"),
                    rs.getString("doc_formato"),
                    rs.getLong("doc_tamano"),
                    rs.getString("doc_sha256")),
            rs.getInt("total_materias"),
            rs.getInt("total_electivas"),
            rs.getInt("total_relaciones"),
            registrado == null ? null : registrado.toInstant(),
            new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")),
            rs.getBoolean("vigente"));
      };

  // ---------- vigencia ----------

  /** Serializa los cambios de vigencia de un plan dentro de la transacción. */
  void bloquearPlan(String carreraCodigo, String planCodigo) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('malla_vigencia:' || :carrera || ':' || :plan))",
        new MapSqlParameterSource("carrera", carreraCodigo).addValue("plan", planCodigo),
        rs -> {});
  }

  /** Versión vigente del plan según el último registro; vacío si no hay ninguna. */
  Optional<Long> vigenteDe(String carreraCodigo, String planCodigo) {
    return jdbc
        .query(
            """
            SELECT version_id FROM malla_vigencia
            WHERE carrera_codigo = :carrera AND plan_codigo = :plan
            ORDER BY id DESC LIMIT 1
            """,
            new MapSqlParameterSource("carrera", carreraCodigo).addValue("plan", planCodigo),
            (rs, n) -> rs.getObject("version_id", Long.class))
        .stream()
        .filter(java.util.Objects::nonNull)
        .findFirst();
  }

  void insertarVigencia(
      String carreraCodigo,
      String planCodigo,
      Long versionId,
      String motivo,
      Instant registradoEn,
      long registradoPorId) {
    jdbc.update(
        """
        INSERT INTO malla_vigencia (carrera_codigo, plan_codigo, version_id, motivo, registrado_en,
          registrado_por_id)
        VALUES (:carrera, :plan, :version, :motivo, :registradoEn, :registradoPor)
        """,
        new MapSqlParameterSource()
            .addValue("carrera", carreraCodigo)
            .addValue("plan", planCodigo)
            .addValue("version", versionId)
            .addValue("motivo", motivo)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId));
  }

  List<CambioVigencia> vigencias(String carreraCodigo, String planCodigo) {
    if (planCodigo == null) {
      return List.of();
    }
    return jdbc.query(
        """
        SELECT mv.*, v.numero, u.nombre_completo
        FROM malla_vigencia mv
        JOIN usuarios u ON u.id = mv.registrado_por_id
        LEFT JOIN malla_version v ON v.id = mv.version_id
        WHERE mv.carrera_codigo = :carrera AND mv.plan_codigo = :plan
        ORDER BY mv.id DESC
        """,
        new MapSqlParameterSource("carrera", carreraCodigo).addValue("plan", planCodigo),
        (rs, n) ->
            new CambioVigencia(
                rs.getLong("id"),
                rs.getObject("version_id", Long.class),
                rs.getObject("numero", Integer.class),
                rs.getString("motivo"),
                rs.getTimestamp("registrado_en").toInstant(),
                new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
  }

  // ---------- equivalencias ----------

  private static final String MATERIA_DE_PLAN =
      """
      SELECT m.id, m.version_id, v.carrera_codigo, v.plan_codigo, v.numero, m.sigla, m.nombre,
        m.semestre
      FROM malla_materia m JOIN malla_version v ON v.id = m.version_id
      """;

  /** Materia con los datos de su versión y la carrera (para validar equivalencias). */
  record MateriaConCarrera(MateriaDePlan materia, String carreraCodigo) {}

  Optional<MateriaConCarrera> materiaDePlan(long materiaId) {
    return jdbc
        .query(
            MATERIA_DE_PLAN + " WHERE m.id = :id",
            new MapSqlParameterSource("id", materiaId),
            (rs, n) -> new MateriaConCarrera(materiaDePlan(rs, ""), rs.getString("carrera_codigo")))
        .stream()
        .findFirst();
  }

  private static MateriaDePlan materiaDePlan(ResultSet rs, String prefijo) throws SQLException {
    return new MateriaDePlan(
        rs.getLong(prefijo + "id"),
        rs.getLong(prefijo + "version_id"),
        rs.getString(prefijo + "plan_codigo"),
        rs.getInt(prefijo + "numero"),
        rs.getString(prefijo + "sigla"),
        rs.getString(prefijo + "nombre"),
        rs.getObject(prefijo + "semestre", Integer.class));
  }

  /** Bloquea el registro de equivalencias entre dos materias (en cualquier orden). */
  void bloquearEquivalencia(long origenId, long destinoId) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('malla_equivalencia:' || :a || ':' || :b))",
        new MapSqlParameterSource("a", Math.min(origenId, destinoId))
            .addValue("b", Math.max(origenId, destinoId)),
        rs -> {});
  }

  boolean existeEquivalenciaActiva(long origenId, long destinoId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            """
            SELECT EXISTS (
              SELECT 1 FROM malla_equivalencia e
              WHERE e.materia_origen_id = :origen AND e.materia_destino_id = :destino
                AND NOT EXISTS (
                  SELECT 1 FROM malla_equivalencia_anulacion a WHERE a.equivalencia_id = e.id))
            """,
            new MapSqlParameterSource("origen", origenId).addValue("destino", destinoId),
            Boolean.class));
  }

  long insertarEquivalencia(
      long origenId,
      long destinoId,
      String resolucion,
      String observacion,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO malla_equivalencia (materia_origen_id, materia_destino_id, resolucion,
          observacion, registrado_en, registrado_por_id)
        VALUES (:origen, :destino, :resolucion, :observacion, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("origen", origenId)
            .addValue("destino", destinoId)
            .addValue("resolucion", resolucion)
            .addValue("observacion", observacion)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  void insertarAnulacion(
      long equivalenciaId, String motivo, Instant registradoEn, long registradoPorId) {
    jdbc.update(
        """
        INSERT INTO malla_equivalencia_anulacion (equivalencia_id, motivo, registrado_en,
          registrado_por_id)
        VALUES (:id, :motivo, :registradoEn, :registradoPor)
        """,
        new MapSqlParameterSource()
            .addValue("id", equivalenciaId)
            .addValue("motivo", motivo)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId));
  }

  private static final String EQUIVALENCIA =
      """
      SELECT e.id, e.resolucion, e.observacion, e.registrado_en, e.registrado_por_id,
        u.nombre_completo,
        mo.id AS o_id, mo.version_id AS o_version_id, vo.plan_codigo AS o_plan_codigo,
        vo.numero AS o_numero, mo.sigla AS o_sigla, mo.nombre AS o_nombre,
        mo.semestre AS o_semestre,
        md.id AS d_id, md.version_id AS d_version_id, vd.plan_codigo AS d_plan_codigo,
        vd.numero AS d_numero, md.sigla AS d_sigla, md.nombre AS d_nombre,
        md.semestre AS d_semestre,
        a.motivo AS a_motivo, a.registrado_en AS a_registrado_en,
        a.registrado_por_id AS a_registrado_por_id, ua.nombre_completo AS a_nombre
      FROM malla_equivalencia e
      JOIN usuarios u ON u.id = e.registrado_por_id
      JOIN malla_materia mo ON mo.id = e.materia_origen_id
      JOIN malla_version vo ON vo.id = mo.version_id
      JOIN malla_materia md ON md.id = e.materia_destino_id
      JOIN malla_version vd ON vd.id = md.version_id
      LEFT JOIN malla_equivalencia_anulacion a ON a.equivalencia_id = e.id
      LEFT JOIN usuarios ua ON ua.id = a.registrado_por_id
      """;

  /** Equivalencias en que participa alguna materia de la versión, en cualquier sentido. */
  List<Equivalencia> equivalencias(long versionId) {
    return jdbc.query(
        EQUIVALENCIA
            + " WHERE mo.version_id = :id OR md.version_id = :id"
            + " ORDER BY mo.orden, md.orden, e.id",
        new MapSqlParameterSource("id", versionId),
        MallaRepositorio::equivalencia);
  }

  Optional<Equivalencia> equivalencia(long id) {
    return jdbc
        .query(
            EQUIVALENCIA + " WHERE e.id = :id",
            new MapSqlParameterSource("id", id),
            MallaRepositorio::equivalencia)
        .stream()
        .findFirst();
  }

  private static Equivalencia equivalencia(ResultSet rs, int n) throws SQLException {
    Timestamp anulada = rs.getTimestamp("a_registrado_en");
    return new Equivalencia(
        rs.getLong("id"),
        materiaDePlan(rs, "o_"),
        materiaDePlan(rs, "d_"),
        rs.getString("resolucion"),
        rs.getString("observacion"),
        rs.getTimestamp("registrado_en").toInstant(),
        new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")),
        anulada == null
            ? null
            : new AnulacionRegistrada(
                rs.getString("a_motivo"),
                anulada.toInstant(),
                new Persona(rs.getLong("a_registrado_por_id"), rs.getString("a_nombre"))));
  }
}
