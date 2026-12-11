package bo.edu.uagrm.ficct.api.memoria;

import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.CambioEstado;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.CantidadTitulados;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.EstadoPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.EstadoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevaPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoTitulado;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Pasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.TipoPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.TipoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Titulado;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Trabajo;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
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

/** SQL explícito de titulados, trabajos de grado y pasantías. Tablas de solo inserción. */
@Repository
public class MemoriaRepositorio {

  private static final String TITULADO =
      """
      SELECT t.*, u.nombre_completo AS registrado_por_nombre, n.numero AS numero_titulo,
        t.acta_documento_id AS documento_id, d.nombre_original, d.tamano_bytes
      FROM titulado t
      JOIN usuarios u ON u.id = t.registrado_por_id
      JOIN planificacion_documento d ON d.id = t.acta_documento_id
      LEFT JOIN titulado_titulo n ON n.titulado_id = t.id
      WHERE 1 = 1
      """;

  private static final String TRABAJO =
      """
      SELECT w.*, u.nombre_completo AS registrado_por_nombre, k.nombre_completo AS tutor_nombre,
        (SELECT e.estado FROM trabajo_grado_estado e WHERE e.trabajo_id = w.id
          ORDER BY e.id DESC LIMIT 1) AS estado
      FROM trabajo_grado w
      JOIN usuarios u ON u.id = w.registrado_por_id
      JOIN docente k ON k.id = w.docente_tutor_id
      WHERE 1 = 1
      """;

  private static final String PASANTIA =
      """
      SELECT s.*, u.nombre_completo AS registrado_por_nombre,
        (SELECT e.estado FROM pasantia_estado e WHERE e.pasantia_id = s.id
          ORDER BY e.id DESC LIMIT 1) AS estado
      FROM pasantia s
      JOIN usuarios u ON u.id = s.registrado_por_id
      WHERE 1 = 1
      """;

  private final NamedParameterJdbcTemplate jdbc;

  MemoriaRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  static String patron(String texto) {
    return "%" + texto.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
  }

  // ---------- titulados ----------

  Pagina<Titulado> titulados(String texto, Integer anio, int pagina, int tamano) {
    StringBuilder sql = new StringBuilder(TITULADO);
    MapSqlParameterSource p = new MapSqlParameterSource();
    if (texto != null) {
      sql.append(
          " AND (t.estudiante_nombre ILIKE :texto ESCAPE '\\'"
              + " OR t.estudiante_registro ILIKE :texto ESCAPE '\\')");
      p.addValue("texto", patron(texto));
    }
    if (anio != null) {
      sql.append(" AND extract(year FROM t.fecha_defensa) = :anio");
      p.addValue("anio", anio);
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY t.fecha_defensa DESC, t.id DESC",
        p,
        (rs, n) -> titulado(rs),
        pagina,
        tamano);
  }

  Optional<Titulado> titulado(long id) {
    return jdbc
        .query(
            TITULADO + " AND t.id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) -> titulado(rs))
        .stream()
        .findFirst();
  }

  boolean existeTitulado(String registro) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM titulado WHERE upper(estudiante_registro) = upper(:r))",
            new MapSqlParameterSource("r", registro),
            Boolean.class));
  }

  long insertarTitulado(
      NuevoTitulado s, String observacion, long actaId, Instant ahora, long actorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO titulado (estudiante_nombre, estudiante_registro, modalidad, fecha_defensa,
          nota_final, acta_documento_id, observacion, registrado_en, registrado_por_id)
        VALUES (:nombre, :registro, :modalidad, :fecha, :nota, :acta, :observacion, :ahora,
          :actor)
        RETURNING id
        """,
        new MapSqlParameterSource("nombre", s.estudianteNombre().strip())
            .addValue("registro", s.estudianteRegistro().strip())
            .addValue("modalidad", s.modalidad().strip())
            .addValue("fecha", s.fechaDefensa())
            .addValue("nota", s.notaFinal())
            .addValue("acta", actaId)
            .addValue("observacion", observacion)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId),
        Long.class);
  }

  /** Inserta el número de título si aún no existe; devuelve si se insertó. */
  boolean insertarNumeroTitulo(long tituladoId, String numero, Instant ahora, long actorId) {
    return jdbc.update(
            """
            INSERT INTO titulado_titulo (titulado_id, numero, registrado_en, registrado_por_id)
            VALUES (:id, :numero, :ahora, :actor) ON CONFLICT (titulado_id) DO NOTHING
            """,
            new MapSqlParameterSource("id", tituladoId)
                .addValue("numero", numero)
                .addValue("ahora", Timestamp.from(ahora))
                .addValue("actor", actorId))
        == 1;
  }

  List<CantidadTitulados> resumenTitulados(int desde, int hasta) {
    return jdbc.query(
        """
        SELECT extract(year FROM fecha_defensa)::int AS anio, modalidad, count(*) AS cantidad
        FROM titulado
        WHERE extract(year FROM fecha_defensa) BETWEEN :desde AND :hasta
        GROUP BY 1, 2 ORDER BY 1, 2
        """,
        new MapSqlParameterSource("desde", desde).addValue("hasta", hasta),
        (rs, n) ->
            new CantidadTitulados(
                rs.getInt("anio"), rs.getString("modalidad"), rs.getLong("cantidad")));
  }

  /** Valores ya usados de una columna de texto, los más frecuentes primero. */
  List<String> usados(String tabla, String columna) {
    return jdbc.queryForList(
        "SELECT "
            + columna
            + " FROM "
            + tabla
            + " GROUP BY "
            + columna
            + " ORDER BY count(*) DESC, "
            + columna
            + " LIMIT 50",
        new MapSqlParameterSource(),
        String.class);
  }

  // ---------- trabajos ----------

  Pagina<Trabajo> trabajos(String texto, TipoTrabajo tipo, int pagina, int tamano) {
    StringBuilder sql = new StringBuilder(TRABAJO);
    MapSqlParameterSource p = new MapSqlParameterSource();
    if (texto != null) {
      sql.append(
          " AND (w.titulo ILIKE :texto ESCAPE '\\' OR w.estudiante_nombre ILIKE :texto ESCAPE '\\'"
              + " OR w.estudiante_registro ILIKE :texto ESCAPE '\\'"
              + " OR w.linea_investigacion ILIKE :texto ESCAPE '\\')");
      p.addValue("texto", patron(texto));
    }
    if (tipo != null) {
      sql.append(" AND w.tipo = :tipo");
      p.addValue("tipo", tipo.name());
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY w.fecha_registro DESC, w.id DESC",
        p,
        (rs, n) -> trabajo(rs),
        pagina,
        tamano);
  }

  Optional<Trabajo> trabajo(long id) {
    return jdbc
        .query(
            TRABAJO + " AND w.id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) -> trabajo(rs))
        .stream()
        .findFirst();
  }

  void bloquear(String tabla, long id) {
    jdbc.query(
        "SELECT id FROM " + tabla + " WHERE id = :id FOR UPDATE",
        new MapSqlParameterSource("id", id),
        (rs, n) -> rs.getLong(1));
  }

  boolean existeDocente(long id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM docente WHERE id = :id)",
            new MapSqlParameterSource("id", id),
            Boolean.class));
  }

  long insertarTrabajo(NuevoTrabajo s, String nombre, String registro, Instant ahora, long actor) {
    return jdbc.queryForObject(
        """
        INSERT INTO trabajo_grado (titulo, tipo, estudiante_nombre, estudiante_registro,
          docente_tutor_id, linea_investigacion, fecha_registro, registrado_en, registrado_por_id)
        VALUES (:titulo, :tipo, :nombre, :registro, :tutor, :linea, :fecha, :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource("titulo", s.titulo().strip())
            .addValue("tipo", s.tipo().name())
            .addValue("nombre", nombre)
            .addValue("registro", registro)
            .addValue("tutor", s.docenteTutorId())
            .addValue("linea", s.lineaInvestigacion().strip())
            .addValue("fecha", s.fechaRegistro())
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor),
        Long.class);
  }

  void insertarEstadoTrabajo(
      long trabajoId, EstadoTrabajo estado, String observacion, Instant ahora, long actor) {
    jdbc.update(
        """
        INSERT INTO trabajo_grado_estado (trabajo_id, estado, observacion, registrado_en,
          registrado_por_id)
        VALUES (:id, :estado, :observacion, :ahora, :actor)
        """,
        new MapSqlParameterSource("id", trabajoId)
            .addValue("estado", estado.name())
            .addValue("observacion", observacion)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor));
  }

  List<CambioEstado> historialTrabajo(long trabajoId) {
    return jdbc.query(
        """
        SELECT e.estado, e.observacion, NULL::bigint AS documento_id, NULL AS nombre_original,
          NULL::bigint AS tamano_bytes, e.registrado_en, e.registrado_por_id,
          u.nombre_completo AS registrado_por_nombre
        FROM trabajo_grado_estado e JOIN usuarios u ON u.id = e.registrado_por_id
        WHERE e.trabajo_id = :id ORDER BY e.id DESC
        """,
        new MapSqlParameterSource("id", trabajoId),
        (rs, n) -> cambio(rs));
  }

  // ---------- pasantías ----------

  Pagina<Pasantia> pasantias(String texto, int pagina, int tamano) {
    StringBuilder sql = new StringBuilder(PASANTIA);
    MapSqlParameterSource p = new MapSqlParameterSource();
    if (texto != null) {
      sql.append(
          " AND (s.estudiante_nombre ILIKE :texto ESCAPE '\\'"
              + " OR s.estudiante_registro ILIKE :texto ESCAPE '\\'"
              + " OR s.empresa_destino ILIKE :texto ESCAPE '\\')");
      p.addValue("texto", patron(texto));
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY s.fecha_solicitud DESC, s.id DESC",
        p,
        (rs, n) -> pasantia(rs),
        pagina,
        tamano);
  }

  Optional<Pasantia> pasantia(long id) {
    return jdbc
        .query(
            PASANTIA + " AND s.id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) -> pasantia(rs))
        .stream()
        .findFirst();
  }

  Documento cartaDePasantia(long id) {
    return jdbc.queryForObject(
        """
        SELECT d.id AS documento_id, d.nombre_original, d.tamano_bytes
        FROM pasantia s JOIN planificacion_documento d ON d.id = s.carta_documento_id
        WHERE s.id = :id
        """,
        new MapSqlParameterSource("id", id),
        (rs, n) -> DocumentosPlanificacion.documentoDe(rs));
  }

  long insertarPasantia(NuevaPasantia s, long cartaId, Instant ahora, long actor) {
    return jdbc.queryForObject(
        """
        INSERT INTO pasantia (tipo, estudiante_nombre, estudiante_registro, empresa_destino,
          fecha_solicitud, carta_documento_id, registrado_en, registrado_por_id)
        VALUES (:tipo, :nombre, :registro, :empresa, :fecha, :carta, :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource("tipo", s.tipo().name())
            .addValue("nombre", s.estudianteNombre().strip())
            .addValue("registro", s.estudianteRegistro().strip())
            .addValue("empresa", s.empresaDestino().strip())
            .addValue("fecha", s.fechaSolicitud())
            .addValue("carta", cartaId)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor),
        Long.class);
  }

  void insertarEstadoPasantia(
      long pasantiaId,
      EstadoPasantia estado,
      String observacion,
      Long documentoId,
      Instant ahora,
      long actor) {
    jdbc.update(
        """
        INSERT INTO pasantia_estado (pasantia_id, estado, observacion, documento_id,
          registrado_en, registrado_por_id)
        VALUES (:id, :estado, :observacion, :documento, :ahora, :actor)
        """,
        new MapSqlParameterSource("id", pasantiaId)
            .addValue("estado", estado.name())
            .addValue("observacion", observacion)
            .addValue("documento", documentoId)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor));
  }

  List<CambioEstado> historialPasantia(long pasantiaId) {
    return jdbc.query(
        """
        SELECT e.estado, e.observacion, e.documento_id, d.nombre_original, d.tamano_bytes,
          e.registrado_en, e.registrado_por_id, u.nombre_completo AS registrado_por_nombre
        FROM pasantia_estado e
        JOIN usuarios u ON u.id = e.registrado_por_id
        LEFT JOIN planificacion_documento d ON d.id = e.documento_id
        WHERE e.pasantia_id = :id ORDER BY e.id DESC
        """,
        new MapSqlParameterSource("id", pasantiaId),
        (rs, n) -> cambio(rs));
  }

  boolean documentoDePasantia(long pasantiaId, long documentoId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM pasantia WHERE id = :p AND carta_documento_id = :d)
              OR EXISTS (SELECT 1 FROM pasantia_estado WHERE pasantia_id = :p
                AND documento_id = :d)
            """,
            new MapSqlParameterSource("p", pasantiaId).addValue("d", documentoId),
            Boolean.class));
  }

  // ---------- mapeo ----------

  private static Persona registradoPor(ResultSet rs) throws SQLException {
    return new Persona(rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre"));
  }

  private static Titulado titulado(ResultSet rs) throws SQLException {
    return new Titulado(
        rs.getLong("id"),
        rs.getString("estudiante_nombre"),
        rs.getString("estudiante_registro"),
        rs.getString("modalidad"),
        rs.getObject("fecha_defensa", LocalDate.class),
        rs.getBigDecimal("nota_final"),
        rs.getString("numero_titulo"),
        rs.getString("observacion"),
        DocumentosPlanificacion.documentoDe(rs),
        rs.getTimestamp("registrado_en").toInstant(),
        registradoPor(rs));
  }

  private static Trabajo trabajo(ResultSet rs) throws SQLException {
    return new Trabajo(
        rs.getLong("id"),
        rs.getString("titulo"),
        TipoTrabajo.valueOf(rs.getString("tipo")),
        rs.getString("estudiante_nombre"),
        rs.getString("estudiante_registro"),
        new Persona(rs.getLong("docente_tutor_id"), rs.getString("tutor_nombre")),
        rs.getString("linea_investigacion"),
        rs.getObject("fecha_registro", LocalDate.class),
        EstadoTrabajo.valueOf(rs.getString("estado")),
        rs.getTimestamp("registrado_en").toInstant(),
        registradoPor(rs));
  }

  private static Pasantia pasantia(ResultSet rs) throws SQLException {
    return new Pasantia(
        rs.getLong("id"),
        TipoPasantia.valueOf(rs.getString("tipo")),
        rs.getString("estudiante_nombre"),
        rs.getString("estudiante_registro"),
        rs.getString("empresa_destino"),
        rs.getObject("fecha_solicitud", LocalDate.class),
        EstadoPasantia.valueOf(rs.getString("estado")),
        rs.getTimestamp("registrado_en").toInstant(),
        registradoPor(rs));
  }

  private static CambioEstado cambio(ResultSet rs) throws SQLException {
    return new CambioEstado(
        rs.getString("estado"),
        rs.getString("observacion"),
        DocumentosPlanificacion.documentoDe(rs),
        rs.getTimestamp("registrado_en").toInstant(),
        registradoPor(rs));
  }
}
