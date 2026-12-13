package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ClaseVentana;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ConteoTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.EstadoTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.FechasTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.FilaTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.FiltroRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.OrdenSolicitudes;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Pagina;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Persona;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SituacionSolicitud;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Temporada;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos de las temporadas de recepción: un trámite en un periodo, con sus fechas en {@code
 * ventana_recepcion} (vale la última) y las solicitudes de ese trámite y periodo.
 */
@Repository
class TemporadaRepositorio {

  /** {@code documentoId} es el documento que las autoriza, si se adjuntó. */
  record DatosFechas(ClaseVentana clase, LocalDate desde, LocalDate hasta, Long documentoId) {}

  /** Fechas que le corresponden a un trámite en un periodo. */
  record Fechas(LocalDate desde, LocalDate hasta) {}

  /** Filtros de las solicitudes de una temporada. Todos opcionales salvo el orden. */
  record FiltroSolicitudes(
      String texto,
      SituacionSolicitud situacion,
      FiltroRequisitos requisitos,
      OrdenSolicitudes orden,
      int pagina,
      int tamano) {}

  private final NamedParameterJdbcTemplate jdbc;

  TemporadaRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  // ---------- temporadas ----------

  private static final String ESTADO =
      "CASE WHEN :hoy < v.desde THEN 'PROXIMA' WHEN :hoy > v.hasta THEN 'CERRADA'"
          + " ELSE 'ABIERTA' END";

  private static final String DESDE_TEMPORADA =
      " FROM temporada_tramite t"
          + " JOIN tipo_tramite tt ON tt.codigo = t.tipo_tramite"
          + " JOIN LATERAL (SELECT w.desde, w.hasta FROM ventana_recepcion w"
          + "   WHERE w.tipo_tramite = t.tipo_tramite AND w.periodo = t.periodo"
          + "   ORDER BY w.id DESC LIMIT 1) v ON TRUE";

  private static String conteo(SituacionSolicitud situacion, String columna) {
    return ", count(*) FILTER (WHERE x.situacion = '" + situacion + "') AS " + columna;
  }

  private static final String CONTEO =
      " CROSS JOIN LATERAL (SELECT count(*) AS total"
          + conteo(SituacionSolicitud.RECIBIDA, "recibidas")
          + conteo(SituacionSolicitud.EN_REVISION, "en_revision")
          + conteo(SituacionSolicitud.OBSERVADA, "observadas")
          + conteo(SituacionSolicitud.APROBADA, "aprobadas")
          + conteo(SituacionSolicitud.RECHAZADA, "rechazadas")
          + conteo(SituacionSolicitud.FINALIZADA, "finalizadas")
          + " FROM (SELECT "
          + SolicitudRepositorio.SITUACION
          + " AS situacion FROM solicitud s WHERE s.tipo_tramite = t.tipo_tramite"
          + " AND s.periodo = t.periodo AND s.anulada_en IS NULL) x) c";

  private static final String TEMPORADAS =
      "SELECT t.id AS temporada_id, t.periodo, tt.*, v.desde, v.hasta, c.*, "
          + ESTADO
          + " AS estado"
          + DESDE_TEMPORADA
          + CONTEO;

  private static final RowMapper<Temporada> TEMPORADA =
      (rs, n) ->
          new Temporada(
              rs.getLong("temporada_id"),
              SolicitudRepositorio.TIPO_TRAMITE.mapRow(rs, n),
              rs.getString("periodo"),
              EstadoTemporada.valueOf(rs.getString("estado")),
              rs.getObject("desde", LocalDate.class),
              rs.getObject("hasta", LocalDate.class),
              new ConteoTemporada(
                  rs.getInt("total"),
                  rs.getInt("recibidas"),
                  rs.getInt("en_revision"),
                  rs.getInt("observadas"),
                  rs.getInt("aprobadas"),
                  rs.getInt("rechazadas"),
                  rs.getInt("finalizadas")));

  /** Primero las abiertas, luego las próximas y al final las cerradas más recientes. */
  Pagina<Temporada> temporadas(
      String tipoTramite, EstadoTemporada estado, LocalDate hoy, int pagina, int tamano) {
    StringBuilder donde = new StringBuilder(" WHERE TRUE");
    MapSqlParameterSource p = new MapSqlParameterSource("hoy", hoy);
    if (tipoTramite != null) {
      donde.append(" AND t.tipo_tramite = :tipo");
      p.addValue("tipo", tipoTramite);
    }
    if (estado != null) {
      donde.append(" AND ").append(ESTADO).append(" = :estado");
      p.addValue("estado", estado.name());
    }
    long total = jdbc.queryForObject("SELECT count(*)" + DESDE_TEMPORADA + donde, p, Long.class);
    p.addValue("limite", tamano).addValue("desplazamiento", (long) pagina * tamano);
    List<Temporada> elementos =
        jdbc.query(
            TEMPORADAS
                + donde
                + " ORDER BY array_position(ARRAY['ABIERTA', 'PROXIMA', 'CERRADA'], "
                + ESTADO
                + "), v.hasta DESC, t.id DESC LIMIT :limite OFFSET :desplazamiento",
            p,
            TEMPORADA);
    return new Pagina<>(elementos, pagina, tamano, total);
  }

  Optional<Temporada> temporada(long id, LocalDate hoy) {
    return jdbc
        .query(
            TEMPORADAS + " WHERE t.id = :id",
            new MapSqlParameterSource("id", id).addValue("hoy", hoy),
            TEMPORADA)
        .stream()
        .findFirst();
  }

  private static MapSqlParameterSource clave(String tipoTramite, String periodo) {
    return new MapSqlParameterSource("tipo", tipoTramite).addValue("periodo", periodo);
  }

  Optional<Long> idDe(String tipoTramite, String periodo) {
    return jdbc
        .queryForList(
            "SELECT id FROM temporada_tramite WHERE tipo_tramite = :tipo AND periodo = :periodo",
            clave(tipoTramite, periodo),
            Long.class)
        .stream()
        .findFirst();
  }

  /** Crea la temporada; vacío si ya existe una de ese trámite y periodo. */
  Optional<Long> insertar(String tipoTramite, String periodo, Instant en, long porId) {
    return jdbc
        .queryForList(
            """
            INSERT INTO temporada_tramite (tipo_tramite, periodo, creado_en, creado_por_id)
            VALUES (:tipo, :periodo, :en, :por)
            ON CONFLICT (tipo_tramite, periodo) DO NOTHING
            RETURNING id
            """,
            clave(tipoTramite, periodo).addValue("en", Timestamp.from(en)).addValue("por", porId),
            Long.class)
        .stream()
        .findFirst();
  }

  /** Serializa los cambios de fechas de una temporada. */
  void bloquear(long id) {
    jdbc.query(
        "SELECT pg_advisory_xact_lock(hashtext('temporada_tramite'), CAST(:id AS int))",
        new MapSqlParameterSource("id", id),
        rs -> {});
  }

  // ---------- fechas ----------

  /** De la más reciente a la más antigua; vale la primera. */
  List<FechasTemporada> fechas(String tipoTramite, String periodo) {
    return jdbc.query(
        """
        SELECT v.*, u.nombre_completo, d.nombre_original, d.tamano_bytes
        FROM ventana_recepcion v
        JOIN usuarios u ON u.id = v.registrado_por_id
        LEFT JOIN planificacion_documento d ON d.id = v.documento_id
        WHERE v.tipo_tramite = :tipo AND v.periodo = :periodo ORDER BY v.id DESC
        """,
        clave(tipoTramite, periodo),
        (rs, n) ->
            new FechasTemporada(
                rs.getLong("id"),
                ClaseVentana.valueOf(rs.getString("clase")),
                rs.getObject("desde", LocalDate.class),
                rs.getObject("hasta", LocalDate.class),
                rs.getString("documento"),
                rs.getString("autoridad"),
                rs.getString("observacion"),
                DocumentosPlanificacion.documentoDe(rs),
                SolicitudRepositorio.instante(rs, "registrado_en"),
                new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
  }

  /**
   * Las fechas del trámite en el periodo o, si no tiene temporada, las generales del periodo (solo
   * existen en registros anteriores a las temporadas).
   */
  Optional<Fechas> fechasAplicables(String tipoTramite, String periodo) {
    return jdbc
        .query(
            """
            SELECT desde, hasta FROM ventana_recepcion
            WHERE periodo = :periodo AND (tipo_tramite = :tipo OR tipo_tramite IS NULL)
            ORDER BY tipo_tramite IS NULL, id DESC LIMIT 1
            """,
            clave(tipoTramite, periodo),
            (rs, n) ->
                new Fechas(
                    rs.getObject("desde", LocalDate.class), rs.getObject("hasta", LocalDate.class)))
        .stream()
        .findFirst();
  }

  void insertarFechas(String tipoTramite, String periodo, DatosFechas f, Instant en, long porId) {
    jdbc.update(
        """
        INSERT INTO ventana_recepcion (periodo, tipo_tramite, clase, desde, hasta, documento_id,
          registrado_en, registrado_por_id)
        VALUES (:periodo, :tipo, :clase, :desde, :hasta, :documento, :en, :por)
        """,
        clave(tipoTramite, periodo)
            .addValue("clase", f.clase().name())
            .addValue("desde", f.desde())
            .addValue("hasta", f.hasta())
            .addValue("documento", f.documentoId())
            .addValue("en", Timestamp.from(en))
            .addValue("por", porId));
  }

  // ---------- solicitudes de la temporada ----------

  private static final String SIN_VERIFICAR =
      "(SELECT count(*) FROM requisito r WHERE r.version_id = s.requisitos_version_id"
          + " AND NOT EXISTS (SELECT 1 FROM solicitud_requisito v"
          + "   WHERE v.solicitud_id = s.id AND v.requisito_id = r.id))";

  /** Sin las anuladas, salvo que se filtre por esa situación. */
  Pagina<FilaTemporada> solicitudes(Temporada t, FiltroSolicitudes f) {
    StringBuilder donde =
        new StringBuilder(" WHERE s.tipo_tramite = :tipo AND s.periodo = :periodo");
    MapSqlParameterSource p = clave(t.tipoTramite().codigo(), t.periodo());
    if (f.situacion() == null) {
      donde.append(" AND s.anulada_en IS NULL");
    } else {
      donde.append(" AND ").append(SolicitudRepositorio.SITUACION).append(" = :situacion");
      p.addValue("situacion", f.situacion().name());
    }
    if (f.requisitos() != null) {
      donde
          .append(f.requisitos() == FiltroRequisitos.COMPLETOS ? " AND " : " AND NOT ")
          .append("(" + SolicitudRepositorio.FALTANTES + " = 0 AND " + SIN_VERIFICAR + " = 0)");
    }
    if (f.texto() != null) {
      donde.append(
          " AND (s.estudiante_nombre ILIKE :texto ESCAPE '\\'"
              + " OR s.estudiante_registro ILIKE :texto ESCAPE '\\'"
              + " OR EXISTS (SELECT 1 FROM solicitud_materia m WHERE m.solicitud_id = s.id"
              + "   AND m.materia ILIKE :texto ESCAPE '\\'))");
      p.addValue("texto", "%" + SolicitudRepositorio.escaparLike(f.texto()) + "%");
    }
    long total = jdbc.queryForObject("SELECT count(*) FROM solicitud s" + donde, p, Long.class);
    String orden =
        switch (f.orden()) {
          case PPA_DESCENDENTE -> "s.ppa DESC NULLS LAST, ";
          case PPA_ASCENDENTE -> "s.ppa ASC NULLS LAST, ";
          case FECHA_RECEPCION -> "";
        };
    p.addValue("limite", f.tamano()).addValue("desplazamiento", (long) f.pagina() * f.tamano());
    List<FilaTemporada> filas =
        jdbc.query(
            "SELECT s.id, s.estudiante_nombre, s.estudiante_registro, s.ppa, s.fecha_recepcion,"
                + " coalesce((SELECT count(*) FROM solicitud_materia m WHERE m.solicitud_id = s.id)"
                + "   > (SELECT l.valor FROM parametro_historial l"
                + "      WHERE l.id = s.limite_materias_id), FALSE) AS supera,"
                + " (SELECT count(*) FROM solicitud_adjunto a WHERE a.solicitud_id = s.id)"
                + "   AS documentos, "
                + SolicitudRepositorio.FALTANTES
                + " AS faltantes, "
                + SIN_VERIFICAR
                + " AS sin_verificar, "
                + SolicitudRepositorio.SITUACION
                + " AS situacion FROM solicitud s"
                + donde
                + " ORDER BY "
                + orden
                + "s.fecha_recepcion, s.id LIMIT :limite OFFSET :desplazamiento",
            p,
            (rs, n) ->
                new FilaTemporada(
                    rs.getLong("id"),
                    rs.getString("estudiante_nombre"),
                    rs.getString("estudiante_registro"),
                    rs.getBigDecimal("ppa"),
                    rs.getObject("fecha_recepcion", LocalDate.class),
                    new ArrayList<>(),
                    rs.getBoolean("supera"),
                    rs.getInt("documentos"),
                    rs.getInt("faltantes"),
                    rs.getInt("sin_verificar"),
                    SituacionSolicitud.valueOf(rs.getString("situacion"))));
    agregarMaterias(filas);
    return new Pagina<>(filas, f.pagina(), f.tamano(), total);
  }

  private void agregarMaterias(List<FilaTemporada> filas) {
    if (filas.isEmpty()) {
      return;
    }
    Map<Long, FilaTemporada> porId = new HashMap<>();
    filas.forEach(f -> porId.put(f.solicitudId(), f));
    jdbc.query(
        "SELECT solicitud_id, materia, grupo FROM solicitud_materia WHERE solicitud_id IN (:ids)"
            + " ORDER BY solicitud_id, orden",
        new MapSqlParameterSource("ids", porId.keySet()),
        rs -> {
          porId
              .get(rs.getLong("solicitud_id"))
              .materias()
              .add(new MateriaSolicitada(rs.getString("materia"), rs.getString("grupo")));
        });
  }

  /** Solicitudes de la temporada que siguen recibidas. */
  List<Long> recibidas(Temporada t) {
    return jdbc.queryForList(
        "SELECT s.id FROM solicitud s WHERE s.tipo_tramite = :tipo AND s.periodo = :periodo"
            + " AND s.anulada_en IS NULL AND "
            + SolicitudRepositorio.SITUACION
            + " = 'RECIBIDA' ORDER BY s.id",
        clave(t.tipoTramite().codigo(), t.periodo()),
        Long.class);
  }
}
