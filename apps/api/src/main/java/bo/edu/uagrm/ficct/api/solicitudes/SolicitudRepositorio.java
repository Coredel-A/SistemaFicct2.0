package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Actuacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Adjunto;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.CupoReferencia;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Indicadores;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.OrigenRequisito;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Pagina;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Persona;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Requisito;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Resumen;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.TipoTramite;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ValorLimite;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.VersionRequisitos;
import java.math.BigDecimal;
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
 * Acceso a datos de solicitudes, catálogo de requisitos, límite de materias y cupos de referencia
 * con SQL explícito. Todas las tablas son de solo inserción (la base de datos rechaza UPDATE,
 * DELETE y TRUNCATE).
 */
@Repository
public class SolicitudRepositorio {

  static final String LIMITE_MATERIAS = "CASOS_ESPECIALES_LIMITE_MATERIAS";

  /** Filtros de la búsqueda básica. Todos opcionales. */
  public record Filtro(String tipoTramite, String periodo, String texto, int pagina, int tamano) {}

  record NuevaSolicitud(
      String tipoTramite,
      String estudianteNombre,
      String estudianteRegistro,
      String periodo,
      LocalDate fechaRecepcion,
      String descripcion,
      Long requisitosVersionId,
      BigDecimal ppa,
      Long limiteMateriasId) {}

  record NuevaActuacion(
      long solicitudId,
      TipoActuacionSolicitud tipo,
      LocalDate fechaEvento,
      String descripcion,
      String unidadExterna,
      String resultadoComunicado,
      Long derivacionId,
      Long adjuntoId,
      Long correspondenciaId) {}

  /** Datos propios de la solicitud (sin historial ni adjuntos). */
  record Fila(
      long id,
      TipoTramite tipoTramite,
      String estudianteNombre,
      String estudianteRegistro,
      String periodo,
      LocalDate fechaRecepcion,
      String descripcion,
      Long requisitosVersionId,
      BigDecimal ppa,
      Long limiteMateriasId,
      Instant creadoEn,
      Persona creadoPor) {}

  record AdjuntoAlmacenado(Adjunto adjunto, String claveAlmacenamiento) {}

  private static final String INDICADORES =
      """
      (SELECT count(*) FROM solicitud_actuacion d
        WHERE d.solicitud_id = s.id AND d.tipo = 'DERIVACION_EXTERNA') AS derivaciones,
      (SELECT count(*) FROM solicitud_actuacion d
        WHERE d.solicitud_id = s.id AND d.tipo = 'DERIVACION_EXTERNA'
          AND NOT EXISTS (SELECT 1 FROM solicitud_actuacion r
                          WHERE r.derivacion_id = d.id)) AS derivaciones_sin_respuesta,
      (SELECT count(*) FROM solicitud_actuacion r
        WHERE r.solicitud_id = s.id AND r.tipo = 'RESPUESTA_EXTERNA') AS respuestas_externas
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public SolicitudRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  // ---------- tipos de trámite y requisitos ----------

  List<TipoTramite> tiposTramite() {
    return jdbc.query("SELECT * FROM tipo_tramite ORDER BY nombre", TIPO_TRAMITE);
  }

  Optional<TipoTramite> tipoTramite(String codigo) {
    return jdbc
        .query(
            "SELECT * FROM tipo_tramite WHERE codigo = :codigo",
            new MapSqlParameterSource("codigo", codigo),
            TIPO_TRAMITE)
        .stream()
        .findFirst();
  }

  /** Bloquea el tipo de trámite para numerar versiones sin carreras entre transacciones. */
  void bloquearTipoTramite(String codigo) {
    jdbc.query(
        "SELECT codigo FROM tipo_tramite WHERE codigo = :codigo FOR UPDATE",
        new MapSqlParameterSource("codigo", codigo),
        rs -> {});
  }

  int siguienteNumeroVersion(String tipoTramite) {
    return jdbc.queryForObject(
        "SELECT COALESCE(MAX(numero), 0) + 1 FROM requisitos_version WHERE tipo_tramite = :tipo",
        new MapSqlParameterSource("tipo", tipoTramite),
        Integer.class);
  }

  long insertarVersion(
      String tipoTramite,
      int numero,
      String fuente,
      LocalDate vigenteDesde,
      String observacion,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO requisitos_version (tipo_tramite, numero, fuente, vigente_desde, observacion,
          registrado_en, registrado_por_id)
        VALUES (:tipo, :numero, :fuente, :vigenteDesde, :observacion, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("tipo", tipoTramite)
            .addValue("numero", numero)
            .addValue("fuente", fuente)
            .addValue("vigenteDesde", vigenteDesde)
            .addValue("observacion", observacion)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  void insertarRequisito(long versionId, int orden, String descripcion, OrigenRequisito origen) {
    jdbc.update(
        """
        INSERT INTO requisito (version_id, orden, descripcion, origen)
        VALUES (:version, :orden, :descripcion, :origen)
        """,
        new MapSqlParameterSource()
            .addValue("version", versionId)
            .addValue("orden", orden)
            .addValue("descripcion", descripcion)
            .addValue("origen", origen.name()));
  }

  List<VersionRequisitos> versiones(String tipoTramite) {
    List<Long> ids =
        jdbc.queryForList(
            """
            SELECT id FROM requisitos_version WHERE tipo_tramite = :tipo
            ORDER BY numero DESC
            """,
            new MapSqlParameterSource("tipo", tipoTramite),
            Long.class);
    return ids.stream().map(id -> version(id).orElseThrow()).toList();
  }

  Optional<VersionRequisitos> version(long id) {
    MapSqlParameterSource p = new MapSqlParameterSource("id", id);
    List<Requisito> requisitos =
        jdbc.query(
            "SELECT * FROM requisito WHERE version_id = :id ORDER BY orden",
            p,
            (rs, n) ->
                new Requisito(
                    rs.getInt("orden"),
                    rs.getString("descripcion"),
                    OrigenRequisito.valueOf(rs.getString("origen"))));
    return jdbc
        .query(
            """
            SELECT v.*, u.nombre_completo FROM requisitos_version v
            JOIN usuarios u ON u.id = v.registrado_por_id
            WHERE v.id = :id
            """,
            p,
            (rs, n) ->
                new VersionRequisitos(
                    rs.getLong("id"),
                    rs.getString("tipo_tramite"),
                    rs.getInt("numero"),
                    rs.getString("fuente"),
                    rs.getObject("vigente_desde", LocalDate.class),
                    rs.getString("observacion"),
                    instante(rs, "registrado_en"),
                    new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")),
                    requisitos))
        .stream()
        .findFirst();
  }

  /** Versión aplicable a una fecha: la de mayor vigencia ya alcanzada (empate: la más reciente). */
  Optional<Long> versionAplicable(String tipoTramite, LocalDate fecha) {
    return jdbc
        .queryForList(
            """
            SELECT id FROM requisitos_version
            WHERE tipo_tramite = :tipo AND vigente_desde <= :fecha
            ORDER BY vigente_desde DESC, numero DESC
            LIMIT 1
            """,
            new MapSqlParameterSource().addValue("tipo", tipoTramite).addValue("fecha", fecha),
            Long.class)
        .stream()
        .findFirst();
  }

  // ---------- solicitudes ----------

  long insertar(NuevaSolicitud s, Instant creadoEn, long creadoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO solicitud (tipo_tramite, estudiante_nombre, estudiante_registro, periodo,
          fecha_recepcion, descripcion, requisitos_version_id, ppa, limite_materias_id,
          creado_en, creado_por_id)
        VALUES (:tipo, :nombre, :registro, :periodo, :fechaRecepcion, :descripcion, :version,
          :ppa, :limite, :creadoEn, :creadoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("tipo", s.tipoTramite())
            .addValue("nombre", s.estudianteNombre())
            .addValue("registro", s.estudianteRegistro())
            .addValue("periodo", s.periodo())
            .addValue("fechaRecepcion", s.fechaRecepcion())
            .addValue("descripcion", s.descripcion())
            .addValue("version", s.requisitosVersionId())
            .addValue("ppa", s.ppa())
            .addValue("limite", s.limiteMateriasId())
            .addValue("creadoEn", Timestamp.from(creadoEn))
            .addValue("creadoPor", creadoPorId),
        Long.class);
  }

  void insertarMateria(long solicitudId, int orden, MateriaSolicitada materia) {
    jdbc.update(
        """
        INSERT INTO solicitud_materia (solicitud_id, orden, materia, grupo)
        VALUES (:solicitud, :orden, :materia, :grupo)
        """,
        new MapSqlParameterSource()
            .addValue("solicitud", solicitudId)
            .addValue("orden", orden)
            .addValue("materia", materia.materia())
            .addValue("grupo", materia.grupo()));
  }

  long insertarActuacion(NuevaActuacion a, Instant registradoEn, long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO solicitud_actuacion (solicitud_id, tipo, fecha_evento, descripcion,
          unidad_externa, resultado_comunicado, derivacion_id, adjunto_id, correspondencia_id,
          registrado_en, registrado_por_id)
        VALUES (:solicitud, :tipo, :fecha, :descripcion, :unidad, :resultado, :derivacion,
          :adjunto, :correspondencia, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("solicitud", a.solicitudId())
            .addValue("tipo", a.tipo().name())
            .addValue("fecha", a.fechaEvento())
            .addValue("descripcion", a.descripcion())
            .addValue("unidad", a.unidadExterna())
            .addValue("resultado", a.resultadoComunicado())
            .addValue("derivacion", a.derivacionId())
            .addValue("adjunto", a.adjuntoId())
            .addValue("correspondencia", a.correspondenciaId())
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  /** Bloquea la solicitud para serializar los cambios de su historial y adjuntos. */
  boolean bloquear(long id) {
    return !jdbc.queryForList(
            "SELECT id FROM solicitud WHERE id = :id FOR UPDATE",
            new MapSqlParameterSource("id", id),
            Long.class)
        .isEmpty();
  }

  boolean existe(long id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM solicitud WHERE id = :id)",
            new MapSqlParameterSource("id", id),
            Boolean.class));
  }

  /** Tipo de actuación de una entrada del historial de la solicitud, si le pertenece. */
  Optional<TipoActuacionSolicitud> tipoActuacion(long actuacionId, long solicitudId) {
    return jdbc
        .queryForList(
            "SELECT tipo FROM solicitud_actuacion WHERE id = :id AND solicitud_id = :solicitud",
            new MapSqlParameterSource()
                .addValue("id", actuacionId)
                .addValue("solicitud", solicitudId),
            String.class)
        .stream()
        .findFirst()
        .map(TipoActuacionSolicitud::valueOf);
  }

  boolean adjuntoPertenece(long adjuntoId, long solicitudId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM solicitud_adjunto WHERE id = :adjunto"
                + " AND solicitud_id = :solicitud)",
            new MapSqlParameterSource()
                .addValue("adjunto", adjuntoId)
                .addValue("solicitud", solicitudId),
            Boolean.class));
  }

  /** Tipo (RECIBIDA/EMITIDA) de un registro de correspondencia, si existe. */
  Optional<String> tipoCorrespondencia(long correspondenciaId) {
    return jdbc
        .queryForList(
            "SELECT tipo FROM correspondencia WHERE id = :id",
            new MapSqlParameterSource("id", correspondenciaId),
            String.class)
        .stream()
        .findFirst();
  }

  Optional<Fila> fila(long id) {
    return jdbc
        .query(
            """
            SELECT s.*, t.nombre AS tipo_nombre, t.caso_especial, t.habilitado, t.nota,
                   u.nombre_completo
            FROM solicitud s
            JOIN tipo_tramite t ON t.codigo = s.tipo_tramite
            JOIN usuarios u ON u.id = s.creado_por_id
            WHERE s.id = :id
            """,
            new MapSqlParameterSource("id", id),
            (rs, n) ->
                new Fila(
                    rs.getLong("id"),
                    new TipoTramite(
                        rs.getString("tipo_tramite"),
                        rs.getString("tipo_nombre"),
                        rs.getBoolean("caso_especial"),
                        rs.getBoolean("habilitado"),
                        rs.getString("nota")),
                    rs.getString("estudiante_nombre"),
                    rs.getString("estudiante_registro"),
                    rs.getString("periodo"),
                    rs.getObject("fecha_recepcion", LocalDate.class),
                    rs.getString("descripcion"),
                    rs.getObject("requisitos_version_id", Long.class),
                    rs.getBigDecimal("ppa"),
                    rs.getObject("limite_materias_id", Long.class),
                    instante(rs, "creado_en"),
                    new Persona(rs.getLong("creado_por_id"), rs.getString("nombre_completo"))))
        .stream()
        .findFirst();
  }

  List<MateriaSolicitada> materias(long solicitudId) {
    return jdbc.query(
        "SELECT materia, grupo FROM solicitud_materia WHERE solicitud_id = :id ORDER BY orden",
        new MapSqlParameterSource("id", solicitudId),
        (rs, n) -> new MateriaSolicitada(rs.getString("materia"), rs.getString("grupo")));
  }

  List<Actuacion> historial(long solicitudId) {
    return jdbc.query(
        """
        SELECT a.*, u.nombre_completo FROM solicitud_actuacion a
        JOIN usuarios u ON u.id = a.registrado_por_id
        WHERE a.solicitud_id = :id ORDER BY a.id
        """,
        new MapSqlParameterSource("id", solicitudId),
        (rs, n) -> {
          TipoActuacionSolicitud tipo = TipoActuacionSolicitud.valueOf(rs.getString("tipo"));
          return new Actuacion(
              rs.getLong("id"),
              tipo,
              tipo.etiqueta(),
              tipo.externo() ? "EXTERNO" : "INTERNO",
              rs.getObject("fecha_evento", LocalDate.class),
              rs.getString("descripcion"),
              rs.getString("unidad_externa"),
              rs.getString("resultado_comunicado"),
              rs.getObject("derivacion_id", Long.class),
              rs.getObject("adjunto_id", Long.class),
              rs.getObject("correspondencia_id", Long.class),
              instante(rs, "registrado_en"),
              new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")));
        });
  }

  Indicadores indicadores(long solicitudId) {
    return jdbc.queryForObject(
        "SELECT " + INDICADORES + " FROM solicitud s WHERE s.id = :id",
        new MapSqlParameterSource("id", solicitudId),
        (rs, n) -> indicadores(rs));
  }

  Pagina<Resumen> buscar(Filtro f) {
    StringBuilder donde = new StringBuilder(" WHERE TRUE");
    MapSqlParameterSource p = new MapSqlParameterSource();
    if (f.tipoTramite() != null) {
      donde.append(" AND s.tipo_tramite = :tipo");
      p.addValue("tipo", f.tipoTramite());
    }
    if (f.periodo() != null) {
      donde.append(" AND s.periodo = :periodo");
      p.addValue("periodo", f.periodo());
    }
    if (f.texto() != null) {
      donde.append(
          " AND (s.estudiante_nombre ILIKE :texto ESCAPE '\\'"
              + " OR s.estudiante_registro ILIKE :texto ESCAPE '\\'"
              + " OR s.descripcion ILIKE :texto ESCAPE '\\')");
      p.addValue("texto", "%" + escaparLike(f.texto()) + "%");
    }
    long total = jdbc.queryForObject("SELECT count(*) FROM solicitud s" + donde, p, Long.class);
    p.addValue("limite", f.tamano()).addValue("desplazamiento", (long) f.pagina() * f.tamano());
    List<Resumen> elementos =
        jdbc.query(
            "SELECT s.id, s.tipo_tramite, t.nombre AS tipo_nombre, s.estudiante_nombre,"
                + " s.estudiante_registro, s.periodo, s.fecha_recepcion, s.creado_en,"
                + " (SELECT count(*) FROM solicitud_adjunto a WHERE a.solicitud_id = s.id)"
                + " AS adjuntos, "
                + INDICADORES
                + " FROM solicitud s JOIN tipo_tramite t ON t.codigo = s.tipo_tramite"
                + donde
                + " ORDER BY s.creado_en DESC, s.id DESC LIMIT :limite OFFSET :desplazamiento",
            p,
            (rs, n) ->
                new Resumen(
                    rs.getLong("id"),
                    rs.getString("tipo_tramite"),
                    rs.getString("tipo_nombre"),
                    rs.getString("estudiante_nombre"),
                    rs.getString("estudiante_registro"),
                    rs.getString("periodo"),
                    rs.getObject("fecha_recepcion", LocalDate.class),
                    instante(rs, "creado_en"),
                    rs.getInt("adjuntos"),
                    indicadores(rs)));
    return new Pagina<>(elementos, f.pagina(), f.tamano(), total);
  }

  /** Ids de todas las solicitudes de un tipo y periodo (sin filtrar por ningún dato). */
  List<Long> idsPorTipoYPeriodo(String tipoTramite, String periodo) {
    return jdbc.queryForList(
        "SELECT id FROM solicitud WHERE tipo_tramite = :tipo AND periodo = :periodo ORDER BY id",
        new MapSqlParameterSource().addValue("tipo", tipoTramite).addValue("periodo", periodo),
        Long.class);
  }

  // ---------- adjuntos ----------

  long sumaTamanoAdjuntos(long solicitudId) {
    return jdbc.queryForObject(
        "SELECT COALESCE(SUM(tamano_bytes), 0) FROM solicitud_adjunto WHERE solicitud_id = :id",
        new MapSqlParameterSource("id", solicitudId),
        Long.class);
  }

  long insertarAdjunto(
      long solicitudId,
      String nombre,
      String formato,
      String tipoContenido,
      long tamano,
      String sha256,
      String clave,
      Instant cargadoEn,
      long cargadoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO solicitud_adjunto (solicitud_id, nombre_original, formato, tipo_contenido,
          tamano_bytes, sha256, clave_almacenamiento, cargado_en, cargado_por_id)
        VALUES (:solicitud, :nombre, :formato, :tipoContenido, :tamano, :sha256, :clave,
          :cargadoEn, :cargadoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("solicitud", solicitudId)
            .addValue("nombre", nombre)
            .addValue("formato", formato)
            .addValue("tipoContenido", tipoContenido)
            .addValue("tamano", tamano)
            .addValue("sha256", sha256)
            .addValue("clave", clave)
            .addValue("cargadoEn", Timestamp.from(cargadoEn))
            .addValue("cargadoPor", cargadoPorId),
        Long.class);
  }

  List<Adjunto> adjuntos(long solicitudId) {
    return jdbc.query(
        """
        SELECT a.*, u.nombre_completo FROM solicitud_adjunto a
        JOIN usuarios u ON u.id = a.cargado_por_id
        WHERE a.solicitud_id = :id ORDER BY a.id
        """,
        new MapSqlParameterSource("id", solicitudId),
        ADJUNTO);
  }

  Optional<AdjuntoAlmacenado> adjunto(long solicitudId, long adjuntoId) {
    return jdbc
        .query(
            """
            SELECT a.*, u.nombre_completo FROM solicitud_adjunto a
            JOIN usuarios u ON u.id = a.cargado_por_id
            WHERE a.id = :adjunto AND a.solicitud_id = :solicitud
            """,
            new MapSqlParameterSource()
                .addValue("adjunto", adjuntoId)
                .addValue("solicitud", solicitudId),
            (rs, n) ->
                new AdjuntoAlmacenado(ADJUNTO.mapRow(rs, n), rs.getString("clave_almacenamiento")))
        .stream()
        .findFirst();
  }

  // ---------- límite de materias ----------

  /** Valor vigente a una fecha: mayor vigencia alcanzada; con igual vigencia, el más reciente. */
  Optional<ValorLimite> limiteVigente(LocalDate fecha) {
    return jdbc
        .query(
            """
            SELECT p.*, u.nombre_completo FROM parametro_historial p
            LEFT JOIN usuarios u ON u.id = p.registrado_por_id
            WHERE p.clave = :clave AND p.vigente_desde <= :fecha
            ORDER BY p.vigente_desde DESC, p.id DESC
            LIMIT 1
            """,
            new MapSqlParameterSource().addValue("clave", LIMITE_MATERIAS).addValue("fecha", fecha),
            VALOR_LIMITE)
        .stream()
        .findFirst();
  }

  Optional<ValorLimite> valorLimite(long id) {
    return jdbc
        .query(
            """
            SELECT p.*, u.nombre_completo FROM parametro_historial p
            LEFT JOIN usuarios u ON u.id = p.registrado_por_id
            WHERE p.id = :id
            """,
            new MapSqlParameterSource("id", id),
            VALOR_LIMITE)
        .stream()
        .findFirst();
  }

  List<ValorLimite> historialLimite() {
    return jdbc.query(
        """
        SELECT p.*, u.nombre_completo FROM parametro_historial p
        LEFT JOIN usuarios u ON u.id = p.registrado_por_id
        WHERE p.clave = :clave ORDER BY p.id DESC
        """,
        new MapSqlParameterSource("clave", LIMITE_MATERIAS),
        VALOR_LIMITE);
  }

  long insertarLimite(
      int valor,
      LocalDate vigenteDesde,
      String motivo,
      String fuente,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO parametro_historial (clave, valor, vigente_desde, motivo, fuente,
          registrado_en, registrado_por_id)
        VALUES (:clave, :valor, :vigenteDesde, :motivo, :fuente, :registradoEn, :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("clave", LIMITE_MATERIAS)
            .addValue("valor", valor)
            .addValue("vigenteDesde", vigenteDesde)
            .addValue("motivo", motivo)
            .addValue("fuente", fuente)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  // ---------- cupos de referencia ----------

  long insertarCupo(
      String periodo,
      String materia,
      String grupo,
      int cupos,
      String origen,
      String observacion,
      Instant registradoEn,
      long registradoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO cupo_referencia (periodo, materia, grupo, cupos_disponibles, origen,
          observacion, registrado_en, registrado_por_id)
        VALUES (:periodo, :materia, :grupo, :cupos, :origen, :observacion, :registradoEn,
          :registradoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("periodo", periodo)
            .addValue("materia", materia)
            .addValue("grupo", grupo)
            .addValue("cupos", cupos)
            .addValue("origen", origen)
            .addValue("observacion", observacion)
            .addValue("registradoEn", Timestamp.from(registradoEn))
            .addValue("registradoPor", registradoPorId),
        Long.class);
  }

  /** Historial completo de cupos del periodo, del más reciente al más antiguo. */
  List<CupoReferencia> cupos(String periodo) {
    return jdbc.query(
        """
        SELECT c.*, u.nombre_completo FROM cupo_referencia c
        JOIN usuarios u ON u.id = c.registrado_por_id
        WHERE c.periodo = :periodo ORDER BY c.id DESC
        """,
        new MapSqlParameterSource("periodo", periodo),
        (rs, n) ->
            new CupoReferencia(
                rs.getLong("id"),
                rs.getString("periodo"),
                rs.getString("materia"),
                rs.getString("grupo"),
                rs.getInt("cupos_disponibles"),
                rs.getString("origen"),
                rs.getString("observacion"),
                instante(rs, "registrado_en"),
                new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
  }

  // ---------- mapeo ----------

  private static final RowMapper<TipoTramite> TIPO_TRAMITE =
      (rs, n) ->
          new TipoTramite(
              rs.getString("codigo"),
              rs.getString("nombre"),
              rs.getBoolean("caso_especial"),
              rs.getBoolean("habilitado"),
              rs.getString("nota"));

  private static final RowMapper<Adjunto> ADJUNTO =
      (rs, n) ->
          new Adjunto(
              rs.getLong("id"),
              rs.getString("nombre_original"),
              rs.getString("formato"),
              rs.getString("tipo_contenido"),
              rs.getLong("tamano_bytes"),
              rs.getString("sha256"),
              instante(rs, "cargado_en"),
              new Persona(rs.getLong("cargado_por_id"), rs.getString("nombre_completo")));

  private static final RowMapper<ValorLimite> VALOR_LIMITE =
      (rs, n) -> {
        Long actor = rs.getObject("registrado_por_id", Long.class);
        return new ValorLimite(
            rs.getLong("id"),
            rs.getInt("valor"),
            rs.getObject("vigente_desde", LocalDate.class),
            rs.getString("motivo"),
            rs.getString("fuente"),
            instante(rs, "registrado_en"),
            actor == null ? null : new Persona(actor, rs.getString("nombre_completo")));
      };

  private static Indicadores indicadores(ResultSet rs) throws SQLException {
    return new Indicadores(
        rs.getInt("derivaciones"),
        rs.getInt("derivaciones_sin_respuesta"),
        rs.getInt("respuestas_externas"));
  }

  private static Instant instante(ResultSet rs, String columna) throws SQLException {
    Timestamp valor = rs.getTimestamp(columna);
    return valor == null ? null : valor.toInstant();
  }

  private static String escaparLike(String texto) {
    return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
