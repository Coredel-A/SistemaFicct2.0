package bo.edu.uagrm.ficct.api.postulantes;

import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.CambioEstadoConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.CambioEstadoPostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.Curriculum;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.DatosPostulante;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.EstadoConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.EstadoPostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.NuevaPostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.Persona;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ResumenConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ResumenPostulacion;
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

/**
 * Acceso a datos de convocatorias, postulaciones y CV con SQL explícito. Tablas de solo inserción,
 * sin relación con el directorio de docentes activos. El estado vigente es el último registrado;
 * sin estados (registros anteriores a V14), la convocatoria está ABIERTA y la postulación RECIBIDA
 * o FUERA_DE_PLAZO según sus fechas.
 */
@Repository
public class PostulantesRepositorio {

  private static final String ESTADO_CONVOCATORIA =
      """
      COALESCE((SELECT e.estado FROM convocatoria_estado e WHERE e.convocatoria_id = c.id
        ORDER BY e.id DESC LIMIT 1), 'ABIERTA')
      """;

  private static final String CONVOCATORIA =
      "SELECT c.id, c.titulo, c.fecha_inicio, c.fecha_cierre, c.criterios,"
          + " c.registrado_en, c.registrado_por_id, u.nombre_completo AS registrado_por_nombre,"
          + " (SELECT count(*) FROM postulacion_docente p WHERE p.convocatoria_id = c.id)"
          + " AS postulaciones, "
          + ESTADO_CONVOCATORIA
          + " AS estado FROM convocatoria_docente c JOIN usuarios u ON u.id = c.registrado_por_id ";

  private static final String FUERA =
      "(p.fecha_recepcion < c.fecha_inicio OR p.fecha_recepcion > c.fecha_cierre)";

  private static final String POSTULACION =
      "SELECT p.*, u.nombre_completo AS registrado_por_nombre, c.titulo AS convocatoria_titulo, "
          + ESTADO_CONVOCATORIA
          + " AS convocatoria_estado, "
          + FUERA
          + " AS fuera_de_fechas,"
          + " COALESCE((SELECT e.estado FROM postulacion_estado e WHERE e.postulacion_id = p.id"
          + " ORDER BY e.id DESC LIMIT 1), CASE WHEN "
          + FUERA
          + " THEN 'FUERA_DE_PLAZO' ELSE 'RECIBIDA' END) AS estado,"
          + " (SELECT count(*) FROM postulacion_cv v WHERE v.postulacion_id = p.id) AS curriculums"
          + " FROM postulacion_docente p"
          + " JOIN convocatoria_docente c ON c.id = p.convocatoria_id"
          + " JOIN usuarios u ON u.id = p.registrado_por_id ";

  /** Convocatoria con los campos que no van en el resumen. */
  record ConvocatoriaCompleta(ResumenConvocatoria resumen, String criterios) {}

  /** Postulación con los campos que no van en el resumen. */
  record PostulacionCompleta(
      ResumenPostulacion resumen,
      String convocatoriaTitulo,
      EstadoConvocatoria convocatoriaEstado,
      DatosPostulante datos,
      String observacion) {}

  /** CV con su clave de almacenamiento, que nunca sale de la API. */
  record CurriculumAlmacenado(Curriculum curriculum, String tipoContenido, String clave) {}

  private final NamedParameterJdbcTemplate jdbc;

  public PostulantesRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  Pagina<ResumenConvocatoria> convocatorias(int pagina, int tamano) {
    return ConsultaPaginada.ejecutar(
        jdbc,
        CONVOCATORIA,
        " ORDER BY c.fecha_inicio DESC, c.id DESC",
        new MapSqlParameterSource(),
        (rs, n) -> resumenConvocatoria(rs),
        pagina,
        tamano);
  }

  Optional<ConvocatoriaCompleta> convocatoria(long id) {
    return jdbc
        .query(
            CONVOCATORIA + " WHERE c.id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) -> new ConvocatoriaCompleta(resumenConvocatoria(rs), rs.getString("criterios")))
        .stream()
        .findFirst();
  }

  /** Bloquea la convocatoria para serializar cambios de estado y registros que dependen de él. */
  void bloquearConvocatoria(long id) {
    jdbc.query(
        "SELECT id FROM convocatoria_docente WHERE id = :id FOR UPDATE",
        new MapSqlParameterSource("id", id),
        (rs, n) -> rs.getLong(1));
  }

  long insertarConvocatoria(
      String titulo,
      LocalDate inicio,
      LocalDate cierre,
      String criterios,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO convocatoria_docente (titulo, fecha_inicio, fecha_cierre, criterios,
          registrado_en, registrado_por_id)
        VALUES (:titulo, :inicio, :cierre, :criterios, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("titulo", titulo)
            .addValue("inicio", inicio)
            .addValue("cierre", cierre)
            .addValue("criterios", criterios)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  void insertarEstadoConvocatoria(
      long convocatoriaId, EstadoConvocatoria estado, Instant ahora, long actorId) {
    jdbc.update(
        """
        INSERT INTO convocatoria_estado (convocatoria_id, estado, registrado_en, registrado_por_id)
        VALUES (:id, :estado, :ahora, :actor)
        """,
        new MapSqlParameterSource("id", convocatoriaId)
            .addValue("estado", estado.name())
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId));
  }

  List<CambioEstadoConvocatoria> historialConvocatoria(long convocatoriaId) {
    return jdbc.query(
        """
        SELECT e.estado, e.registrado_en, e.registrado_por_id,
          u.nombre_completo AS registrado_por_nombre
        FROM convocatoria_estado e JOIN usuarios u ON u.id = e.registrado_por_id
        WHERE e.convocatoria_id = :id ORDER BY e.id DESC
        """,
        new MapSqlParameterSource("id", convocatoriaId),
        (rs, n) ->
            new CambioEstadoConvocatoria(
                EstadoConvocatoria.valueOf(rs.getString("estado")),
                rs.getTimestamp("registrado_en").toInstant(),
                registradoPor(rs)));
  }

  /** Postulaciones de la convocatoria que siguen RECIBIDAS o EN_EVALUACION. */
  long pendientes(long convocatoriaId) {
    return jdbc
        .query(
            POSTULACION + " WHERE p.convocatoria_id = :id",
            new MapSqlParameterSource("id", convocatoriaId),
            (rs, n) -> EstadoPostulacion.valueOf(rs.getString("estado")))
        .stream()
        .filter(EstadoPostulacion.PENDIENTES::contains)
        .count();
  }

  Pagina<ResumenPostulacion> postulaciones(long convocatoriaId, int pagina, int tamano) {
    return ConsultaPaginada.ejecutar(
        jdbc,
        POSTULACION + " WHERE p.convocatoria_id = :convocatoria",
        " ORDER BY p.fecha_recepcion, p.id",
        new MapSqlParameterSource("convocatoria", convocatoriaId),
        (rs, n) -> resumenPostulacion(rs),
        pagina,
        tamano);
  }

  Optional<PostulacionCompleta> postulacion(long id) {
    return jdbc
        .query(
            POSTULACION + " WHERE p.id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) ->
                new PostulacionCompleta(
                    resumenPostulacion(rs),
                    rs.getString("convocatoria_titulo"),
                    EstadoConvocatoria.valueOf(rs.getString("convocatoria_estado")),
                    new DatosPostulante(
                        rs.getString("ci"),
                        rs.getString("correo"),
                        rs.getString("telefono"),
                        rs.getObject("tiene_diplomado", Boolean.class),
                        rs.getObject("tiene_maestria", Boolean.class),
                        rs.getString("area_interes")),
                    rs.getString("observacion")))
        .stream()
        .findFirst();
  }

  long insertarPostulacion(
      long convocatoriaId,
      NuevaPostulacion s,
      String observacion,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO postulacion_docente (convocatoria_id, nombre_postulante, fecha_recepcion,
          observacion, ci, correo, telefono, tiene_diplomado, tiene_maestria, area_interes,
          registrado_en, registrado_por_id)
        VALUES (:convocatoria, :nombre, :recepcion, :observacion, :ci, :correo, :telefono,
          :diplomado, :maestria, :area, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("convocatoria", convocatoriaId)
            .addValue("nombre", s.nombrePostulante().strip())
            .addValue("recepcion", s.fechaRecepcion())
            .addValue("observacion", observacion)
            .addValue("ci", s.ci().strip())
            .addValue("correo", s.correo().strip().toLowerCase(java.util.Locale.ROOT))
            .addValue("telefono", s.telefono().strip())
            .addValue("diplomado", s.tieneDiplomado())
            .addValue("maestria", s.tieneMaestria())
            .addValue("area", s.areaInteres().strip())
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  void insertarEstadoPostulacion(
      long postulacionId, EstadoPostulacion estado, String resultado, Instant ahora, long actor) {
    jdbc.update(
        """
        INSERT INTO postulacion_estado (postulacion_id, estado, resultado, registrado_en,
          registrado_por_id)
        VALUES (:id, :estado, :resultado, :ahora, :actor)
        """,
        new MapSqlParameterSource("id", postulacionId)
            .addValue("estado", estado.name())
            .addValue("resultado", resultado)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor));
  }

  List<CambioEstadoPostulacion> historialPostulacion(long postulacionId) {
    return jdbc.query(
        """
        SELECT e.estado, e.resultado, e.registrado_en, e.registrado_por_id,
          u.nombre_completo AS registrado_por_nombre
        FROM postulacion_estado e JOIN usuarios u ON u.id = e.registrado_por_id
        WHERE e.postulacion_id = :id ORDER BY e.id DESC
        """,
        new MapSqlParameterSource("id", postulacionId),
        (rs, n) ->
            new CambioEstadoPostulacion(
                EstadoPostulacion.valueOf(rs.getString("estado")),
                rs.getString("resultado"),
                rs.getTimestamp("registrado_en").toInstant(),
                registradoPor(rs)));
  }

  List<Curriculum> curriculums(long postulacionId) {
    return jdbc.query(
        CURRICULUM + " WHERE v.postulacion_id = :id ORDER BY v.id",
        new MapSqlParameterSource("id", postulacionId),
        (rs, n) -> curriculum(rs));
  }

  Optional<CurriculumAlmacenado> curriculum(long postulacionId, long curriculumId) {
    return jdbc
        .query(
            CURRICULUM + " WHERE v.postulacion_id = :postulacion AND v.id = :id",
            new MapSqlParameterSource("postulacion", postulacionId).addValue("id", curriculumId),
            (rs, n) ->
                new CurriculumAlmacenado(
                    curriculum(rs),
                    rs.getString("tipo_contenido"),
                    rs.getString("clave_almacenamiento")))
        .stream()
        .findFirst();
  }

  long insertarCurriculum(
      long postulacionId,
      String nombre,
      String formato,
      String tipoContenido,
      long tamano,
      String sha256,
      String clave,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO postulacion_cv (postulacion_id, nombre_original, formato, tipo_contenido,
          tamano_bytes, sha256, clave_almacenamiento, registrado_en, registrado_por_id)
        VALUES (:postulacion, :nombre, :formato, :tipoContenido, :tamano, :sha256, :clave,
          :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("postulacion", postulacionId)
            .addValue("nombre", nombre)
            .addValue("formato", formato)
            .addValue("tipoContenido", tipoContenido)
            .addValue("tamano", tamano)
            .addValue("sha256", sha256)
            .addValue("clave", clave)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  private static final String CURRICULUM =
      """
      SELECT v.id, v.nombre_original, v.formato, v.tipo_contenido, v.tamano_bytes, v.sha256,
        v.clave_almacenamiento, v.registrado_en, v.registrado_por_id,
        u.nombre_completo AS registrado_por_nombre
      FROM postulacion_cv v
      JOIN usuarios u ON u.id = v.registrado_por_id
      """;

  private static Persona registradoPor(ResultSet rs) throws SQLException {
    return new Persona(rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre"));
  }

  private static ResumenConvocatoria resumenConvocatoria(ResultSet rs) throws SQLException {
    return new ResumenConvocatoria(
        rs.getLong("id"),
        rs.getString("titulo"),
        rs.getObject("fecha_inicio", LocalDate.class),
        rs.getObject("fecha_cierre", LocalDate.class),
        EstadoConvocatoria.valueOf(rs.getString("estado")),
        rs.getLong("postulaciones"),
        rs.getTimestamp("registrado_en").toInstant(),
        registradoPor(rs));
  }

  private static ResumenPostulacion resumenPostulacion(ResultSet rs) throws SQLException {
    return new ResumenPostulacion(
        rs.getLong("id"),
        rs.getLong("convocatoria_id"),
        rs.getString("nombre_postulante"),
        rs.getObject("fecha_recepcion", LocalDate.class),
        rs.getBoolean("fuera_de_fechas"),
        EstadoPostulacion.valueOf(rs.getString("estado")),
        rs.getInt("curriculums"),
        rs.getTimestamp("registrado_en").toInstant(),
        registradoPor(rs));
  }

  private static Curriculum curriculum(ResultSet rs) throws SQLException {
    return new Curriculum(
        rs.getLong("id"),
        rs.getString("nombre_original"),
        rs.getString("formato"),
        rs.getLong("tamano_bytes"),
        rs.getString("sha256"),
        rs.getTimestamp("registrado_en").toInstant(),
        registradoPor(rs));
  }
}
