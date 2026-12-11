package bo.edu.uagrm.ficct.api.mesas;

import bo.edu.uagrm.ficct.api.mesas.MesasDtos.AplicaA;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.Documento;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.Oficio;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.Persona;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ResumenMesaCurso;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ResumenVersion;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.Sesion;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.TipoMesaCurso;
import bo.edu.uagrm.ficct.api.planificacion.EstadosPlan;
import bo.edu.uagrm.ficct.api.planificacion.EstadosPlan.Sujeto;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.CambioEstado;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Acceso a datos de mesas y cursos de verano con SQL explícito. Tablas de solo inserción. */
@Repository
class MesasRepositorio {

  private static final String RESUMEN_REGISTRO =
      """
      SELECT mc.*, mv.carrera_nombre, mv.numero AS malla_numero, u.nombre_completo,
        ult.numero AS ultima_version, ult.registrado_en AS ultima_actualizacion,
        %s AS estado
      FROM mesa_curso mc
      JOIN malla_version mv ON mv.id = mc.malla_version_id
      JOIN usuarios u ON u.id = mc.registrado_por_id
      JOIN LATERAL (
        SELECT v.id, v.numero, v.registrado_en FROM mesa_curso_version v
        WHERE v.mesa_curso_id = mc.id AND (NOT :soloAceptadas OR %s = 'ACEPTADO')
        ORDER BY v.numero DESC LIMIT 1
      ) ult ON TRUE
      """
          .formatted(
              Sujeto.MESA_VERSION.sqlEstado("ult.id"), Sujeto.MESA_VERSION.sqlEstado("v.id"));

  private static final String RESUMEN_VERSION =
      """
      SELECT v.*, u.nombre_completo,
        d.nombre_original, d.formato, d.tamano_bytes, d.sha256,
        (SELECT count(*) FROM mesa_curso_sesion s WHERE s.version_id = v.id) AS total_sesiones
      FROM mesa_curso_version v
      JOIN usuarios u ON u.id = v.registrado_por_id
      LEFT JOIN mesa_curso_documento d ON d.id = v.documento_id
      """;

  /** Versión de malla de la que se toman las materias: carrera y materias por sigla. */
  record MallaBase(String carreraCodigo, Map<String, Long> materiasPorSigla) {}

  /** Documento con la clave interna de almacenamiento (nunca se expone por la API). */
  record DocumentoAlmacenado(Documento documento, String tipoContenido, String clave) {}

  private final NamedParameterJdbcTemplate jdbc;
  private final EstadosPlan estados;

  MesasRepositorio(NamedParameterJdbcTemplate jdbc, EstadosPlan estados) {
    this.jdbc = jdbc;
    this.estados = estados;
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

  /** Serializa la numeración de versiones de un registro dentro de la transacción. */
  void bloquear(long registroId) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('mesa_curso:' || :id))",
        new MapSqlParameterSource("id", registroId),
        rs -> {});
  }

  /** Número y documento de la última versión del registro. */
  record UltimaVersion(long id, int numero, Long documentoId) {}

  Optional<UltimaVersion> ultimaVersion(long registroId) {
    return jdbc
        .query(
            """
            SELECT id, numero, documento_id FROM mesa_curso_version WHERE mesa_curso_id = :id
            ORDER BY numero DESC LIMIT 1
            """,
            new MapSqlParameterSource("id", registroId),
            (rs, n) ->
                new UltimaVersion(
                    rs.getLong("id"),
                    rs.getInt("numero"),
                    rs.getObject("documento_id", Long.class)))
        .stream()
        .findFirst();
  }

  long insertarRegistro(
      TipoMesaCurso tipo,
      String carreraCodigo,
      String periodo,
      long mallaVersionId,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO mesa_curso (tipo, carrera_codigo, periodo, malla_version_id, registrado_en,
          registrado_por_id)
        VALUES (:tipo, :carrera, :periodo, :malla, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("tipo", tipo.name())
            .addValue("carrera", carreraCodigo)
            .addValue("periodo", periodo)
            .addValue("malla", mallaVersionId)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  long insertarDocumento(
      long registroId,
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
        INSERT INTO mesa_curso_documento (mesa_curso_id, nombre_original, formato, tipo_contenido,
          tamano_bytes, sha256, clave_almacenamiento, registrado_en, registrado_por_id)
        VALUES (:registro, :nombre, :formato, :tipoContenido, :tamano, :sha256, :clave,
          :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("registro", registroId)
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

  long insertarVersion(
      long registroId,
      long mallaVersionId,
      int numero,
      Long documentoId,
      String motivoCambio,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO mesa_curso_version (mesa_curso_id, malla_version_id, numero, documento_id,
          motivo_cambio, registrado_en, registrado_por_id)
        VALUES (:registro, :malla, :numero, :documento, :motivo, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("registro", registroId)
            .addValue("malla", mallaVersionId)
            .addValue("numero", numero)
            .addValue("documento", documentoId)
            .addValue("motivo", motivoCambio)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  long insertarSesion(
      long versionId,
      long mallaVersionId,
      long materiaId,
      int orden,
      LocalDate fecha,
      LocalTime horaInicio,
      LocalTime horaFin,
      String aula,
      AplicaA aplicaA) {
    return jdbc.queryForObject(
        """
        INSERT INTO mesa_curso_sesion (version_id, malla_version_id, materia_id, orden, fecha,
          hora_inicio, hora_fin, aula, aplica_a)
        VALUES (:version, :malla, :materia, :orden, :fecha, :inicio, :fin, :aula, :aplicaA)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("version", versionId)
            .addValue("malla", mallaVersionId)
            .addValue("materia", materiaId)
            .addValue("orden", orden)
            .addValue("fecha", fecha == null ? null : Date.valueOf(fecha))
            .addValue("inicio", horaInicio)
            .addValue("fin", horaFin)
            .addValue("aula", aula)
            .addValue("aplicaA", aplicaA.name()),
        Long.class);
  }

  void insertarDocente(long versionId, long sesionId, int orden, long docenteId) {
    jdbc.update(
        """
        INSERT INTO mesa_curso_docente (version_id, sesion_id, orden, docente_id)
        VALUES (:version, :sesion, :orden, :docente)
        """,
        new MapSqlParameterSource()
            .addValue("version", versionId)
            .addValue("sesion", sesionId)
            .addValue("orden", orden)
            .addValue("docente", docenteId));
  }

  /** Con {@code soloAceptadas}, solo cuentan las versiones aceptadas de cada registro. */
  Pagina<ResumenMesaCurso> listar(
      TipoMesaCurso tipo,
      String carreraCodigo,
      String periodo,
      boolean soloAceptadas,
      int pagina,
      int tamano) {
    MapSqlParameterSource p = new MapSqlParameterSource("soloAceptadas", soloAceptadas);
    StringBuilder sql = new StringBuilder(RESUMEN_REGISTRO).append(" WHERE TRUE");
    if (tipo != null) {
      sql.append(" AND mc.tipo = :tipo");
      p.addValue("tipo", tipo.name());
    }
    if (carreraCodigo != null) {
      sql.append(" AND mc.carrera_codigo = :carrera");
      p.addValue("carrera", carreraCodigo);
    }
    if (periodo != null) {
      sql.append(" AND mc.periodo = :periodo");
      p.addValue("periodo", periodo);
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY ult.registrado_en DESC, mc.id DESC",
        p,
        this::resumenRegistro,
        pagina,
        tamano);
  }

  Optional<ResumenMesaCurso> registro(long id, boolean soloAceptadas) {
    return jdbc
        .query(
            RESUMEN_REGISTRO + " WHERE mc.id = :id",
            new MapSqlParameterSource("id", id).addValue("soloAceptadas", soloAceptadas),
            this::resumenRegistro)
        .stream()
        .findFirst();
  }

  /** Historial completo de versiones, de la más reciente a la primera. */
  List<ResumenVersion> versiones(long registroId, boolean soloAceptadas) {
    MapSqlParameterSource p = new MapSqlParameterSource("id", registroId);
    Map<Long, List<CambioEstado>> cambios =
        estados.cambios(
            Sujeto.MESA_VERSION,
            jdbc.queryForList(
                "SELECT id FROM mesa_curso_version WHERE mesa_curso_id = :id", p, Long.class));
    Map<Long, List<Oficio>> oficios = new HashMap<>();
    jdbc.query(
        """
        SELECT o.*, u.nombre_completo
        FROM mesa_curso_oficio o
        JOIN mesa_curso_version v ON v.id = o.version_id
        JOIN usuarios u ON u.id = o.registrado_por_id
        WHERE v.mesa_curso_id = :id
        ORDER BY o.id
        """,
        p,
        rs -> {
          oficios
              .computeIfAbsent(rs.getLong("version_id"), k -> new ArrayList<>())
              .add(
                  new Oficio(
                      rs.getLong("id"),
                      rs.getString("codigo"),
                      rs.getObject("fecha", LocalDate.class),
                      rs.getString("observacion"),
                      rs.getTimestamp("registrado_en").toInstant(),
                      new Persona(
                          rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
        });
    return jdbc
        .query(
            RESUMEN_VERSION + " WHERE v.mesa_curso_id = :id ORDER BY v.numero DESC",
            p,
            (rs, n) ->
                resumenVersion(
                    rs,
                    cambios.getOrDefault(rs.getLong("id"), List.of()),
                    oficios.getOrDefault(rs.getLong("id"), List.of())))
        .stream()
        .filter(v -> !soloAceptadas || v.estado() == EstadoPlan.ACEPTADO)
        .toList();
  }

  /** Sesiones de una versión en el orden registrado, con sus docentes. */
  List<Sesion> sesiones(long versionId) {
    MapSqlParameterSource p = new MapSqlParameterSource("id", versionId);
    Map<Long, List<Persona>> docentes = new HashMap<>();
    jdbc.query(
        """
        SELECT md.sesion_id, d.id, d.nombre_completo
        FROM mesa_curso_docente md
        JOIN docente d ON d.id = md.docente_id
        WHERE md.version_id = :id
        ORDER BY md.sesion_id, md.orden
        """,
        p,
        rs -> {
          docentes
              .computeIfAbsent(rs.getLong("sesion_id"), k -> new ArrayList<>())
              .add(new Persona(rs.getLong("id"), rs.getString("nombre_completo")));
        });
    return jdbc.query(
        """
        SELECT s.*, m.sigla, m.nombre AS materia_nombre
        FROM mesa_curso_sesion s
        JOIN malla_materia m ON m.id = s.materia_id
        WHERE s.version_id = :id
        ORDER BY s.orden
        """,
        p,
        (rs, n) -> {
          long id = rs.getLong("id");
          LocalDate fecha = rs.getObject("fecha", LocalDate.class);
          return new Sesion(
              id,
              rs.getInt("orden"),
              rs.getString("sigla"),
              rs.getString("materia_nombre"),
              fecha,
              fecha == null ? null : Integer.valueOf(fecha.getDayOfWeek().getValue()),
              rs.getObject("hora_inicio", LocalTime.class),
              rs.getObject("hora_fin", LocalTime.class),
              rs.getString("aula"),
              AplicaA.valueOf(rs.getString("aplica_a")),
              docentes.getOrDefault(id, List.of()));
        });
  }

  Optional<DocumentoAlmacenado> documento(long registroId, long documentoId) {
    return jdbc
        .query(
            "SELECT * FROM mesa_curso_documento WHERE mesa_curso_id = :registro AND id = :id",
            new MapSqlParameterSource()
                .addValue("registro", registroId)
                .addValue("id", documentoId),
            (rs, n) ->
                new DocumentoAlmacenado(
                    new Documento(
                        rs.getLong("id"),
                        rs.getString("nombre_original"),
                        rs.getString("formato"),
                        rs.getLong("tamano_bytes"),
                        rs.getString("sha256")),
                    rs.getString("tipo_contenido"),
                    rs.getString("clave_almacenamiento")))
        .stream()
        .findFirst();
  }

  private ResumenMesaCurso resumenRegistro(ResultSet rs, int n) throws SQLException {
    return new ResumenMesaCurso(
        rs.getLong("id"),
        TipoMesaCurso.valueOf(rs.getString("tipo")),
        rs.getString("carrera_codigo"),
        rs.getString("carrera_nombre"),
        rs.getString("periodo"),
        rs.getLong("malla_version_id"),
        rs.getInt("malla_numero"),
        rs.getInt("ultima_version"),
        EstadoPlan.valueOf(rs.getString("estado")),
        rs.getTimestamp("ultima_actualizacion").toInstant(),
        rs.getTimestamp("registrado_en").toInstant(),
        new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")));
  }

  void insertarOficio(
      long versionId,
      String codigo,
      LocalDate fecha,
      String observacion,
      Instant registradoEn,
      long registradoPorId) {
    jdbc.update(
        """
        INSERT INTO mesa_curso_oficio (version_id, codigo, fecha, observacion, registrado_en,
          registrado_por_id)
        VALUES (:version, :codigo, :fecha, :observacion, :registradoEn, :registradoPor)
        """,
        new MapSqlParameterSource()
            .addValue("version", versionId)
            .addValue("codigo", codigo)
            .addValue("fecha", fecha)
            .addValue("observacion", observacion)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId));
  }

  private static ResumenVersion resumenVersion(
      ResultSet rs, List<CambioEstado> cambios, List<Oficio> oficios) throws SQLException {
    Long documentoId = rs.getObject("documento_id", Long.class);
    return new ResumenVersion(
        rs.getLong("id"),
        rs.getInt("numero"),
        rs.getString("motivo_cambio"),
        rs.getInt("total_sesiones"),
        documentoId == null
            ? null
            : new Documento(
                documentoId,
                rs.getString("nombre_original"),
                rs.getString("formato"),
                rs.getLong("tamano_bytes"),
                rs.getString("sha256")),
        EstadosPlan.actual(cambios),
        cambios,
        oficios,
        rs.getTimestamp("registrado_en").toInstant(),
        new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")));
  }
}
