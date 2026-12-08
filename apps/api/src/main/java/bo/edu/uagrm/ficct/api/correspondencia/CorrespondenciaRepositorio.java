package bo.edu.uagrm.ficct.api.correspondencia;

import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Actuacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Adjunto;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Detalle;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Pagina;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Persona;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Relacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Resumen;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos de correspondencia con SQL explícito. Historial, adjuntos y relaciones solo se
 * insertan; de la correspondencia solo cambian la fecha de seguimiento y la marca de respuesta (la
 * base de datos rechaza lo demás).
 */
@Repository
public class CorrespondenciaRepositorio {

  /** Criterios de búsqueda estructurada básica (CU-08). Todos opcionales. */
  public record Filtro(
      TipoCorrespondencia tipo,
      String texto,
      LocalDate registradoDesde,
      LocalDate registradoHasta,
      boolean soloAlertas,
      boolean soloSinRespuesta,
      int pagina,
      int tamano) {}

  /** Datos de un registro nuevo (alta normal o reiterativa). */
  record NuevoRegistro(
      TipoCorrespondencia tipo,
      String referenciaExterna,
      String asunto,
      String resumen,
      String remitente,
      String destinatario,
      String unidadRelacionada,
      LocalDate fechaDocumento,
      LocalDate fechaRecepcion,
      LocalDate fechaEmision,
      LocalDate fechaSeguimiento) {}

  /** Entrada nueva del historial. */
  record NuevaActuacion(
      long correspondenciaId,
      TipoActuacion tipo,
      LocalDate fechaActuacion,
      String descripcion,
      String origenExterno,
      Long adjuntoId,
      Long correspondenciaRelacionadaId,
      String valorAnterior,
      String valorNuevo) {}

  /** Estado mínimo de un registro bloqueado para modificarlo. */
  record Bloqueo(long id, TipoCorrespondencia tipo, LocalDate fechaSeguimiento) {}

  /** Metadatos de un adjunto con su clave de almacenamiento (uso interno, no se expone). */
  record AdjuntoAlmacenado(Adjunto adjunto, String claveAlmacenamiento) {}

  private static final String COLUMNAS_RESUMEN =
      """
      c.id, c.tipo, c.referencia_externa, c.asunto, c.remitente, c.destinatario,
      c.fecha_documento, c.fecha_seguimiento, c.creado_en,
      c.respuesta_registrada_en IS NOT NULL AS respuesta_registrada,
      (c.fecha_seguimiento IS NOT NULL AND c.fecha_seguimiento <= :hoy
        AND c.respuesta_registrada_en IS NULL) AS alerta,
      (SELECT count(*) FROM correspondencia_adjunto a WHERE a.correspondencia_id = c.id) AS adjuntos
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public CorrespondenciaRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  long insertar(NuevoRegistro r, Instant creadoEn, long creadoPorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO correspondencia (tipo, referencia_externa, asunto, resumen, remitente,
          destinatario, unidad_relacionada, fecha_documento, fecha_recepcion, fecha_emision,
          fecha_seguimiento, creado_en, creado_por_id)
        VALUES (:tipo, :referencia, :asunto, :resumen, :remitente, :destinatario, :unidad,
          :fechaDocumento, :fechaRecepcion, :fechaEmision, :fechaSeguimiento, :creadoEn, :creadoPor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("tipo", r.tipo().name())
            .addValue("referencia", r.referenciaExterna())
            .addValue("asunto", r.asunto())
            .addValue("resumen", r.resumen())
            .addValue("remitente", r.remitente())
            .addValue("destinatario", r.destinatario())
            .addValue("unidad", r.unidadRelacionada())
            .addValue("fechaDocumento", r.fechaDocumento())
            .addValue("fechaRecepcion", r.fechaRecepcion())
            .addValue("fechaEmision", r.fechaEmision())
            .addValue("fechaSeguimiento", r.fechaSeguimiento())
            .addValue("creadoEn", Timestamp.from(creadoEn))
            .addValue("creadoPor", creadoPorId),
        Long.class);
  }

  /** Bloquea la fila hasta el fin de la transacción (operaciones concurrentes sobre un oficio). */
  Optional<Bloqueo> bloquear(long id) {
    return jdbc
        .query(
            "SELECT id, tipo, fecha_seguimiento FROM correspondencia WHERE id = :id FOR UPDATE",
            new MapSqlParameterSource("id", id),
            (rs, n) ->
                new Bloqueo(
                    rs.getLong("id"),
                    TipoCorrespondencia.valueOf(rs.getString("tipo")),
                    rs.getObject("fecha_seguimiento", LocalDate.class)))
        .stream()
        .findFirst();
  }

  boolean existe(long id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM correspondencia WHERE id = :id)",
            new MapSqlParameterSource("id", id),
            Boolean.class));
  }

  Optional<TipoCorrespondencia> tipoDe(long id) {
    return jdbc
        .query(
            "SELECT tipo FROM correspondencia WHERE id = :id",
            new MapSqlParameterSource("id", id),
            (rs, n) -> TipoCorrespondencia.valueOf(rs.getString("tipo")))
        .stream()
        .findFirst();
  }

  void actualizarSeguimiento(long id, LocalDate fecha) {
    jdbc.update(
        "UPDATE correspondencia SET fecha_seguimiento = :fecha, version = version + 1 WHERE id = :id",
        new MapSqlParameterSource().addValue("id", id).addValue("fecha", fecha));
  }

  /** Marca que hay al menos una respuesta registrada (conserva la fecha de la primera). */
  void marcarRespuesta(long id, Instant en) {
    jdbc.update(
        """
        UPDATE correspondencia SET respuesta_registrada_en = :en, version = version + 1
        WHERE id = :id AND respuesta_registrada_en IS NULL
        """,
        new MapSqlParameterSource().addValue("id", id).addValue("en", Timestamp.from(en)));
  }

  long insertarActuacion(NuevaActuacion a, Instant en, long porId) {
    return jdbc.queryForObject(
        """
        INSERT INTO correspondencia_actuacion (correspondencia_id, tipo, fecha_actuacion,
          descripcion, origen_externo, adjunto_id, correspondencia_relacionada_id, valor_anterior,
          valor_nuevo, registrado_en, registrado_por_id)
        VALUES (:correspondencia, :tipo, :fecha, :descripcion, :origen, :adjunto, :relacionada,
          :anterior, :nuevo, :en, :por)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("correspondencia", a.correspondenciaId())
            .addValue("tipo", a.tipo().name())
            .addValue("fecha", a.fechaActuacion())
            .addValue("descripcion", a.descripcion())
            .addValue("origen", a.origenExterno())
            .addValue("adjunto", a.adjuntoId())
            .addValue("relacionada", a.correspondenciaRelacionadaId())
            .addValue("anterior", a.valorAnterior())
            .addValue("nuevo", a.valorNuevo())
            .addValue("en", Timestamp.from(en))
            .addValue("por", porId),
        Long.class);
  }

  boolean existeRelacion(long a, long b, TipoRelacion tipo) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM correspondencia_relacion WHERE tipo = :tipo
              AND ((origen_id = :a AND destino_id = :b) OR (origen_id = :b AND destino_id = :a)))
            """,
            new MapSqlParameterSource()
                .addValue("a", a)
                .addValue("b", b)
                .addValue("tipo", tipo.name()),
            Boolean.class));
  }

  long insertarRelacion(long origen, long destino, TipoRelacion tipo, Instant en, long porId) {
    return jdbc.queryForObject(
        """
        INSERT INTO correspondencia_relacion (origen_id, destino_id, tipo, registrado_en,
          registrado_por_id)
        VALUES (:origen, :destino, :tipo, :en, :por) RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("origen", origen)
            .addValue("destino", destino)
            .addValue("tipo", tipo.name())
            .addValue("en", Timestamp.from(en))
            .addValue("por", porId),
        Long.class);
  }

  long sumaTamanoAdjuntos(long correspondenciaId) {
    Long total =
        jdbc.queryForObject(
            "SELECT COALESCE(SUM(tamano_bytes), 0) FROM correspondencia_adjunto"
                + " WHERE correspondencia_id = :id",
            new MapSqlParameterSource("id", correspondenciaId),
            Long.class);
    return total == null ? 0 : total;
  }

  long insertarAdjunto(
      long correspondenciaId,
      String nombreOriginal,
      String formato,
      String tipoContenido,
      long tamanoBytes,
      String sha256,
      String claveAlmacenamiento,
      Instant en,
      long porId) {
    return jdbc.queryForObject(
        """
        INSERT INTO correspondencia_adjunto (correspondencia_id, nombre_original, formato,
          tipo_contenido, tamano_bytes, sha256, clave_almacenamiento, cargado_en, cargado_por_id)
        VALUES (:correspondencia, :nombre, :formato, :tipoContenido, :tamano, :sha, :clave, :en,
          :por)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("correspondencia", correspondenciaId)
            .addValue("nombre", nombreOriginal)
            .addValue("formato", formato)
            .addValue("tipoContenido", tipoContenido)
            .addValue("tamano", tamanoBytes)
            .addValue("sha", sha256)
            .addValue("clave", claveAlmacenamiento)
            .addValue("en", Timestamp.from(en))
            .addValue("por", porId),
        Long.class);
  }

  boolean adjuntoPertenece(long adjuntoId, long correspondenciaId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM correspondencia_adjunto WHERE id = :adjunto"
                + " AND correspondencia_id = :correspondencia)",
            new MapSqlParameterSource()
                .addValue("adjunto", adjuntoId)
                .addValue("correspondencia", correspondenciaId),
            Boolean.class));
  }

  Optional<AdjuntoAlmacenado> adjunto(long correspondenciaId, long adjuntoId) {
    return jdbc
        .query(
            """
            SELECT a.*, u.nombre_completo FROM correspondencia_adjunto a
            JOIN usuarios u ON u.id = a.cargado_por_id
            WHERE a.id = :adjunto AND a.correspondencia_id = :correspondencia
            """,
            new MapSqlParameterSource()
                .addValue("adjunto", adjuntoId)
                .addValue("correspondencia", correspondenciaId),
            (rs, n) ->
                new AdjuntoAlmacenado(ADJUNTO.mapRow(rs, n), rs.getString("clave_almacenamiento")))
        .stream()
        .findFirst();
  }

  Optional<Detalle> detalle(long id, LocalDate hoy) {
    MapSqlParameterSource p = new MapSqlParameterSource().addValue("id", id).addValue("hoy", hoy);
    List<Detalle> encontrados =
        jdbc.query(
            """
            SELECT c.*, u.nombre_completo AS creado_por_nombre,
              (c.fecha_seguimiento IS NOT NULL AND c.fecha_seguimiento <= :hoy
                AND c.respuesta_registrada_en IS NULL) AS alerta
            FROM correspondencia c JOIN usuarios u ON u.id = c.creado_por_id
            WHERE c.id = :id
            """,
            p,
            (rs, n) ->
                new Detalle(
                    rs.getLong("id"),
                    TipoCorrespondencia.valueOf(rs.getString("tipo")),
                    rs.getString("referencia_externa"),
                    rs.getString("asunto"),
                    rs.getString("resumen"),
                    rs.getString("remitente"),
                    rs.getString("destinatario"),
                    rs.getString("unidad_relacionada"),
                    rs.getObject("fecha_documento", LocalDate.class),
                    rs.getObject("fecha_recepcion", LocalDate.class),
                    rs.getObject("fecha_emision", LocalDate.class),
                    rs.getObject("fecha_seguimiento", LocalDate.class),
                    instante(rs, "respuesta_registrada_en"),
                    rs.getBoolean("alerta"),
                    instante(rs, "creado_en"),
                    new Persona(rs.getLong("creado_por_id"), rs.getString("creado_por_nombre")),
                    List.of(),
                    List.of(),
                    List.of()));
    if (encontrados.isEmpty()) {
      return Optional.empty();
    }
    Detalle d = encontrados.getFirst();
    List<Adjunto> adjuntos =
        jdbc.query(
            """
            SELECT a.*, u.nombre_completo FROM correspondencia_adjunto a
            JOIN usuarios u ON u.id = a.cargado_por_id
            WHERE a.correspondencia_id = :id ORDER BY a.id
            """,
            p,
            ADJUNTO);
    List<Actuacion> historial =
        jdbc.query(
            """
            SELECT h.*, u.nombre_completo FROM correspondencia_actuacion h
            JOIN usuarios u ON u.id = h.registrado_por_id
            WHERE h.correspondencia_id = :id ORDER BY h.id
            """,
            p,
            (rs, n) -> {
              TipoActuacion tipo = TipoActuacion.valueOf(rs.getString("tipo"));
              return new Actuacion(
                  rs.getLong("id"),
                  tipo.name(),
                  tipo.etiqueta(),
                  rs.getObject("fecha_actuacion", LocalDate.class),
                  rs.getString("descripcion"),
                  rs.getString("origen_externo"),
                  rs.getObject("adjunto_id", Long.class),
                  rs.getObject("correspondencia_relacionada_id", Long.class),
                  rs.getString("valor_anterior"),
                  rs.getString("valor_nuevo"),
                  instante(rs, "registrado_en"),
                  new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")));
            });
    List<Relacion> relaciones =
        jdbc.query(
            """
            SELECT r.id, r.tipo, r.registrado_en,
              CASE WHEN r.origen_id = :id THEN 'SALIENTE' ELSE 'ENTRANTE' END AS sentido,
              o.id AS otro_id, o.tipo AS otro_tipo, o.asunto AS otro_asunto,
              o.referencia_externa AS otro_referencia
            FROM correspondencia_relacion r
            JOIN correspondencia o
              ON o.id = CASE WHEN r.origen_id = :id THEN r.destino_id ELSE r.origen_id END
            WHERE r.origen_id = :id OR r.destino_id = :id
            ORDER BY r.id
            """,
            p,
            (rs, n) ->
                new Relacion(
                    rs.getLong("id"),
                    TipoRelacion.valueOf(rs.getString("tipo")),
                    rs.getString("sentido"),
                    rs.getLong("otro_id"),
                    TipoCorrespondencia.valueOf(rs.getString("otro_tipo")),
                    rs.getString("otro_asunto"),
                    rs.getString("otro_referencia"),
                    instante(rs, "registrado_en")));
    return Optional.of(
        new Detalle(
            d.id(),
            d.tipo(),
            d.referenciaExterna(),
            d.asunto(),
            d.resumen(),
            d.remitente(),
            d.destinatario(),
            d.unidadRelacionada(),
            d.fechaDocumento(),
            d.fechaRecepcion(),
            d.fechaEmision(),
            d.fechaSeguimiento(),
            d.respuestaRegistradaEn(),
            d.alertaSeguimiento(),
            d.creadoEn(),
            d.creadoPor(),
            adjuntos,
            historial,
            relaciones));
  }

  Pagina<Resumen> buscar(Filtro f, LocalDate hoy, ZoneId zona) {
    MapSqlParameterSource p =
        new MapSqlParameterSource().addValue("hoy", hoy).addValue("zona", zona.getId());
    List<String> condiciones = new ArrayList<>();
    if (f.tipo() != null) {
      condiciones.add("c.tipo = :tipo");
      p.addValue("tipo", f.tipo().name());
    }
    if (f.texto() != null && !f.texto().isBlank()) {
      condiciones.add(
          """
          (c.asunto ILIKE :texto OR c.resumen ILIKE :texto OR c.remitente ILIKE :texto
            OR c.destinatario ILIKE :texto OR c.unidad_relacionada ILIKE :texto
            OR c.referencia_externa ILIKE :texto)
          """);
      p.addValue("texto", "%" + escaparLike(f.texto().strip()) + "%");
    }
    if (f.registradoDesde() != null) {
      condiciones.add("(c.creado_en AT TIME ZONE :zona)::date >= :desde");
      p.addValue("desde", f.registradoDesde());
    }
    if (f.registradoHasta() != null) {
      condiciones.add("(c.creado_en AT TIME ZONE :zona)::date <= :hasta");
      p.addValue("hasta", f.registradoHasta());
    }
    if (f.soloAlertas()) {
      condiciones.add(
          "c.fecha_seguimiento IS NOT NULL AND c.fecha_seguimiento <= :hoy"
              + " AND c.respuesta_registrada_en IS NULL");
    }
    if (f.soloSinRespuesta()) {
      condiciones.add("c.respuesta_registrada_en IS NULL");
    }
    String donde = condiciones.isEmpty() ? "" : " WHERE " + String.join(" AND ", condiciones);
    Long total =
        jdbc.queryForObject("SELECT count(*) FROM correspondencia c" + donde, p, Long.class);
    p.addValue("limite", f.tamano()).addValue("desplazamiento", (long) f.pagina() * f.tamano());
    List<Resumen> elementos =
        jdbc.query(
            "SELECT "
                + COLUMNAS_RESUMEN
                + " FROM correspondencia c"
                + donde
                + " ORDER BY c.id DESC LIMIT :limite OFFSET :desplazamiento",
            p,
            RESUMEN);
    return new Pagina<>(elementos, f.pagina(), f.tamano(), total == null ? 0 : total);
  }

  List<Resumen> alertas(LocalDate hoy) {
    return jdbc.query(
        "SELECT "
            + COLUMNAS_RESUMEN
            + """
             FROM correspondencia c
            WHERE c.fecha_seguimiento IS NOT NULL AND c.fecha_seguimiento <= :hoy
              AND c.respuesta_registrada_en IS NULL
            ORDER BY c.fecha_seguimiento, c.id
            """,
        new MapSqlParameterSource("hoy", hoy),
        RESUMEN);
  }

  private static final RowMapper<Resumen> RESUMEN =
      (rs, n) ->
          new Resumen(
              rs.getLong("id"),
              TipoCorrespondencia.valueOf(rs.getString("tipo")),
              rs.getString("referencia_externa"),
              rs.getString("asunto"),
              rs.getString("remitente"),
              rs.getString("destinatario"),
              rs.getObject("fecha_documento", LocalDate.class),
              rs.getObject("fecha_seguimiento", LocalDate.class),
              rs.getBoolean("respuesta_registrada"),
              rs.getBoolean("alerta"),
              instante(rs, "creado_en"),
              rs.getInt("adjuntos"));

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

  private static Instant instante(ResultSet rs, String columna) throws SQLException {
    Timestamp t = rs.getTimestamp(columna);
    return t == null ? null : t.toInstant();
  }

  /** Escapa los comodines de LIKE para buscar el texto literal. */
  private static String escaparLike(String texto) {
    return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
