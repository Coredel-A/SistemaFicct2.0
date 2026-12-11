package bo.edu.uagrm.ficct.api.docentes;

import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.Asignacion;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.CategoriaDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.DatosRegistrados;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.EstadoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.OrigenPostulacion;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.Persona;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.ResumenDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.Vigencia;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos del directorio de docentes con SQL explícito. Las tablas son de solo inserción; el
 * estado vigente es el último evento registrado del historial.
 */
@Repository
public class DocenteRepositorio {

  private static final String RESUMEN =
      """
      SELECT d.id, d.nombre_completo, d.identificador, d.registrado_en, d.registrado_por_id,
        u.nombre_completo AS registrado_por_nombre, v.estado, v.desde,
        dd.correo_institucional, dd.categoria
      FROM docente d
      JOIN usuarios u ON u.id = d.registrado_por_id
      JOIN LATERAL (
        SELECT estado, desde FROM docente_vigencia x WHERE x.docente_id = d.id
        ORDER BY x.id DESC LIMIT 1
      ) v ON TRUE
      LEFT JOIN LATERAL (
        SELECT correo_institucional, categoria FROM docente_datos y WHERE y.docente_id = d.id
        ORDER BY y.id DESC LIMIT 1
      ) dd ON TRUE
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public DocenteRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Serializa los cambios de vigencia de un docente dentro de la transacción. */
  void bloquear(long docenteId) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('docente:' || :id))",
        new MapSqlParameterSource("id", docenteId),
        rs -> {});
  }

  boolean existeIdentificador(String identificador) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM docente WHERE upper(identificador) = upper(:id))",
            new MapSqlParameterSource("id", identificador),
            Boolean.class));
  }

  long insertarDocente(
      String nombre, String identificador, Instant registradoEn, long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO docente (nombre_completo, identificador, registrado_en, registrado_por_id)
        VALUES (:nombre, :identificador, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("nombre", nombre)
            .addValue("identificador", identificador)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  long insertarVigencia(
      long docenteId,
      EstadoDocente estado,
      LocalDate desde,
      String fuente,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO docente_vigencia (docente_id, estado, desde, fuente, registrado_en,
          registrado_por_id)
        VALUES (:docente, :estado, :desde, :fuente, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("docente", docenteId)
            .addValue("estado", estado.name())
            .addValue("desde", desde)
            .addValue("fuente", fuente)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  /**
   * Busca docentes. El texto se compara con el nombre palabra por palabra (todas deben aparecer, en
   * cualquier orden), sin distinguir tildes ni mayúsculas; también puede coincidir con el
   * identificador completo. {@code ids} limita el resultado a esos docentes.
   */
  Pagina<ResumenDocente> listar(
      EstadoDocente estado, String texto, Collection<Long> ids, int pagina, int tamano) {
    MapSqlParameterSource p = new MapSqlParameterSource();
    StringBuilder sql = new StringBuilder(RESUMEN).append(" WHERE TRUE");
    if (estado != null) {
      sql.append(" AND v.estado = :estado");
      p.addValue("estado", estado.name());
    }
    if (ids != null && !ids.isEmpty()) {
      sql.append(" AND d.id IN (:ids)");
      p.addValue("ids", ids);
    }
    if (texto != null) {
      List<String> palabras = palabras(texto);
      StringBuilder nombre = new StringBuilder("TRUE");
      for (int i = 0; i < palabras.size(); i++) {
        nombre
            .append(" AND translate(lower(d.nombre_completo), :conTilde, :sinTilde) LIKE :palabra")
            .append(i)
            .append(" ESCAPE '\\'");
        p.addValue("palabra" + i, "%" + escaparComodines(palabras.get(i)) + "%");
      }
      sql.append(" AND ((").append(nombre).append(") OR d.identificador ILIKE :texto ESCAPE '\\')");
      p.addValue("conTilde", CON_TILDE)
          .addValue("sinTilde", SIN_TILDE)
          .addValue("texto", "%" + escaparComodines(texto) + "%");
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY d.nombre_completo, d.id",
        p,
        RESUMEN_DOCENTE,
        pagina,
        tamano);
  }

  Optional<ResumenDocente> docente(long id) {
    return jdbc
        .query(RESUMEN + " WHERE d.id = :id", new MapSqlParameterSource("id", id), RESUMEN_DOCENTE)
        .stream()
        .findFirst();
  }

  /** Estado vigente de cada docente indicado (los inexistentes no figuran en el resultado). */
  public Map<Long, EstadoDocente> estados(Collection<Long> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return jdbc
        .query(
            RESUMEN + " WHERE d.id IN (:ids)",
            new MapSqlParameterSource("ids", ids),
            RESUMEN_DOCENTE)
        .stream()
        .collect(Collectors.toMap(ResumenDocente::id, ResumenDocente::estado));
  }

  List<Vigencia> historial(long docenteId) {
    return jdbc.query(
        """
        SELECT v.*, u.nombre_completo
        FROM docente_vigencia v JOIN usuarios u ON u.id = v.registrado_por_id
        WHERE v.docente_id = :id
        ORDER BY v.id DESC
        """,
        new MapSqlParameterSource("id", docenteId),
        (rs, n) ->
            new Vigencia(
                rs.getLong("id"),
                EstadoDocente.valueOf(rs.getString("estado")),
                rs.getObject("desde", LocalDate.class),
                rs.getString("fuente"),
                rs.getTimestamp("registrado_en").toInstant(),
                new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
  }

  void insertarDatos(
      long docenteId,
      String correo,
      CategoriaDocente categoria,
      String fuente,
      Instant registradoEn,
      long registradoPorId) {
    jdbc.update(
        """
        INSERT INTO docente_datos (docente_id, correo_institucional, categoria, fuente,
          registrado_en, registrado_por_id)
        VALUES (:docente, :correo, :categoria, :fuente, :registradoEn, :registradoPor)
        """,
        new MapSqlParameterSource()
            .addValue("docente", docenteId)
            .addValue("correo", correo)
            .addValue("categoria", categoria.name())
            .addValue("fuente", fuente)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId));
  }

  List<DatosRegistrados> historialDatos(long docenteId) {
    return jdbc.query(
        """
        SELECT x.*, u.nombre_completo
        FROM docente_datos x JOIN usuarios u ON u.id = x.registrado_por_id
        WHERE x.docente_id = :id
        ORDER BY x.id DESC
        """,
        new MapSqlParameterSource("id", docenteId),
        (rs, n) ->
            new DatosRegistrados(
                rs.getLong("id"),
                rs.getString("correo_institucional"),
                CategoriaDocente.valueOf(rs.getString("categoria")),
                rs.getString("fuente"),
                rs.getTimestamp("registrado_en").toInstant(),
                new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
  }

  Optional<Long> convocatoriaDePostulacion(long postulacionId) {
    return jdbc
        .queryForList(
            "SELECT convocatoria_id FROM postulacion_docente WHERE id = :id",
            new MapSqlParameterSource("id", postulacionId),
            Long.class)
        .stream()
        .findFirst();
  }

  boolean postulacionYaUsada(long postulacionId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM docente_origen_postulacion WHERE postulacion_id = :id)",
            new MapSqlParameterSource("id", postulacionId),
            Boolean.class));
  }

  void insertarOrigen(
      long docenteId, long postulacionId, Instant registradoEn, long registradoPorId) {
    jdbc.update(
        """
        INSERT INTO docente_origen_postulacion (docente_id, postulacion_id, registrado_en,
          registrado_por_id)
        VALUES (:docente, :postulacion, :registradoEn, :registradoPor)
        """,
        new MapSqlParameterSource()
            .addValue("docente", docenteId)
            .addValue("postulacion", postulacionId)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId));
  }

  Optional<OrigenPostulacion> origen(long docenteId) {
    return jdbc
        .query(
            """
            SELECT o.postulacion_id, p.convocatoria_id
            FROM docente_origen_postulacion o
            JOIN postulacion_docente p ON p.id = o.postulacion_id
            WHERE o.docente_id = :id
            """,
            new MapSqlParameterSource("id", docenteId),
            (rs, n) ->
                new OrigenPostulacion(rs.getLong("postulacion_id"), rs.getLong("convocatoria_id")))
        .stream()
        .findFirst();
  }

  List<Asignacion> asignaciones(long docenteId) {
    return jdbc.query(
        """
        SELECT o.id AS oferta_id, o.carrera_codigo, o.periodo, o.numero, m.sigla, m.nombre,
          g.codigo
        FROM oferta_grupo g
        JOIN oferta_version o ON o.id = g.oferta_id
        JOIN malla_materia m ON m.id = g.materia_id
        WHERE g.docente_id = :id
        ORDER BY o.registrado_en DESC, o.id DESC, g.orden
        """,
        new MapSqlParameterSource("id", docenteId),
        (rs, n) ->
            new Asignacion(
                rs.getLong("oferta_id"),
                rs.getString("carrera_codigo"),
                rs.getString("periodo"),
                rs.getInt("numero"),
                rs.getString("sigla"),
                rs.getString("nombre"),
                rs.getString("codigo")));
  }

  private static final String CON_TILDE = "áàäâéèëêíìïîóòöôúùüûñ";
  private static final String SIN_TILDE = "aaaaeeeeiiiioooouuuun";

  /**
   * Palabras del texto en minúsculas y sin tildes, igual que el {@code translate} de la consulta.
   */
  static List<String> palabras(String texto) {
    String sinTildes =
        Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "");
    return Arrays.stream(sinTildes.split("\\s+")).filter(s -> !s.isEmpty()).toList();
  }

  private static String escaparComodines(String texto) {
    return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  private static final RowMapper<ResumenDocente> RESUMEN_DOCENTE =
      (rs, n) ->
          new ResumenDocente(
              rs.getLong("id"),
              rs.getString("nombre_completo"),
              rs.getString("identificador"),
              rs.getString("correo_institucional"),
              rs.getString("categoria") == null
                  ? null
                  : CategoriaDocente.valueOf(rs.getString("categoria")),
              EstadoDocente.valueOf(rs.getString("estado")),
              rs.getObject("desde", LocalDate.class),
              rs.getTimestamp("registrado_en").toInstant(),
              new Persona(rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre")));
}
