package bo.edu.uagrm.ficct.api.postulantes;

import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.Curriculum;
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
 * sin relación con el directorio de docentes activos.
 */
@Repository
public class PostulantesRepositorio {

  private static final String CONVOCATORIA =
      """
      SELECT c.id, c.titulo, c.fecha_inicio, c.fecha_cierre, c.criterios,
        c.registrado_en, c.registrado_por_id, u.nombre_completo AS registrado_por_nombre,
        (SELECT count(*) FROM postulacion_docente p WHERE p.convocatoria_id = c.id)
          AS postulaciones
      FROM convocatoria_docente c
      JOIN usuarios u ON u.id = c.registrado_por_id
      """;

  private static final String POSTULACION =
      """
      SELECT p.id, p.convocatoria_id, p.nombre_postulante, p.fecha_recepcion, p.observacion,
        p.registrado_en, p.registrado_por_id, u.nombre_completo AS registrado_por_nombre,
        c.titulo AS convocatoria_titulo,
        (p.fecha_recepcion < c.fecha_inicio OR p.fecha_recepcion > c.fecha_cierre)
          AS fuera_de_fechas,
        (SELECT count(*) FROM postulacion_cv v WHERE v.postulacion_id = p.id) AS curriculums
      FROM postulacion_docente p
      JOIN convocatoria_docente c ON c.id = p.convocatoria_id
      JOIN usuarios u ON u.id = p.registrado_por_id
      """;

  /** Convocatoria con los campos que no van en el resumen. */
  record ConvocatoriaCompleta(ResumenConvocatoria resumen, String criterios) {}

  /** Postulación con los campos que no van en el resumen. */
  record PostulacionCompleta(
      ResumenPostulacion resumen, String convocatoriaTitulo, String observacion) {}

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
                    rs.getString("observacion")))
        .stream()
        .findFirst();
  }

  long insertarPostulacion(
      long convocatoriaId,
      String nombre,
      LocalDate recepcion,
      String observacion,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO postulacion_docente (convocatoria_id, nombre_postulante, fecha_recepcion,
          observacion, registrado_en, registrado_por_id)
        VALUES (:convocatoria, :nombre, :recepcion, :observacion, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("convocatoria", convocatoriaId)
            .addValue("nombre", nombre)
            .addValue("recepcion", recepcion)
            .addValue("observacion", observacion)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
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
