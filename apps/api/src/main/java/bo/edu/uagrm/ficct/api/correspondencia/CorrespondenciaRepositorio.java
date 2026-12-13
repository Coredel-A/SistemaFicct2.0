package bo.edu.uagrm.ficct.api.correspondencia;

import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Actuacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Adjunto;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Anulacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.CambioCampo;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Coincidencia;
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
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos de correspondencia con SQL explícito. Historial, adjuntos, relaciones y
 * correcciones solo se insertan. Los metadatos, la anulación y el responsable solo cambian después
 * de {@link #autorizarCambio(long)} en la misma transacción (la base de datos lo exige).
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

  /**
   * Registro bloqueado para modificarlo, con sus metadatos corregibles actuales (texto o fecha ISO;
   * nulo si vacío).
   */
  record Bloqueo(
      long id,
      TipoCorrespondencia tipo,
      LocalDate fechaSeguimiento,
      long version,
      boolean anulada,
      Map<CampoCorrespondencia, String> valores) {}

  /** Metadatos de un adjunto con su clave de almacenamiento (uso interno, no se expone). */
  record AdjuntoAlmacenado(Adjunto adjunto, String claveAlmacenamiento) {}

  /** Seguimiento alcanzado sin respuesta en un registro no anulado (indicador derivado). */
  private static final String ALERTA =
      """
      (c.fecha_seguimiento IS NOT NULL AND c.fecha_seguimiento <= :hoy
        AND c.respuesta_registrada_en IS NULL AND c.anulada_en IS NULL)
      """;

  private static final String COLUMNAS_RESUMEN =
      """
      c.id, c.tipo, c.referencia_externa, c.asunto, c.remitente, c.destinatario,
      c.fecha_documento, c.fecha_recepcion, c.fecha_emision, c.fecha_seguimiento, c.creado_en,
      c.anulada_en, c.responsable_id, r.nombre_completo AS responsable_nombre,
      c.respuesta_registrada_en IS NOT NULL AS respuesta_registrada,
      """
          + ALERTA
          + """
           AS alerta,
          (SELECT count(*) FROM correspondencia_adjunto a WHERE a.correspondencia_id = c.id) AS adjuntos
          """;

  private static final String DESDE_RESUMEN =
      " FROM correspondencia c LEFT JOIN usuarios r ON r.id = c.responsable_id";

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
            "SELECT * FROM correspondencia WHERE id = :id FOR UPDATE",
            new MapSqlParameterSource("id", id),
            (rs, n) ->
                new Bloqueo(
                    rs.getLong("id"),
                    TipoCorrespondencia.valueOf(rs.getString("tipo")),
                    rs.getObject("fecha_seguimiento", LocalDate.class),
                    rs.getLong("version"),
                    rs.getTimestamp("anulada_en") != null,
                    valores(rs)))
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

  /**
   * Autoriza, solo para la transacción en curso, que cambien los metadatos, la anulación o el
   * responsable de este registro. El disparador de la base de datos rechaza esos cambios sin esta
   * marca.
   */
  void autorizarCambio(long id) {
    jdbc.queryForObject(
        "SELECT set_config('ficct.cambio_autorizado', :id, true)",
        new MapSqlParameterSource("id", String.valueOf(id)),
        String.class);
  }

  /** Aplica los valores nuevos (columnas de la lista cerrada {@link CampoCorrespondencia}). */
  void aplicarCorreccion(long id, Map<CampoCorrespondencia, String> nuevos) {
    MapSqlParameterSource p = new MapSqlParameterSource("id", id);
    List<String> asignaciones = new ArrayList<>();
    for (Map.Entry<CampoCorrespondencia, String> e : nuevos.entrySet()) {
      CampoCorrespondencia campo = e.getKey();
      String parametro = "v_" + campo.name();
      asignaciones.add(campo.columna() + " = :" + parametro);
      String valor = e.getValue();
      p.addValue(parametro, campo.esFecha() && valor != null ? LocalDate.parse(valor) : valor);
    }
    jdbc.update(
        "UPDATE correspondencia SET "
            + String.join(", ", asignaciones)
            + ", version = version + 1 WHERE id = :id",
        p);
  }

  void insertarCorreccion(
      long correspondenciaId,
      long actuacionId,
      CampoCorrespondencia campo,
      String anterior,
      String nuevo,
      String motivo,
      Instant en,
      long porId) {
    jdbc.update(
        """
        INSERT INTO correspondencia_correccion (correspondencia_id, actuacion_id, campo,
          valor_anterior, valor_nuevo, motivo, corregido_en, corregido_por_id)
        VALUES (:correspondencia, :actuacion, :campo, :anterior, :nuevo, :motivo, :en, :por)
        """,
        new MapSqlParameterSource()
            .addValue("correspondencia", correspondenciaId)
            .addValue("actuacion", actuacionId)
            .addValue("campo", campo.name())
            .addValue("anterior", anterior)
            .addValue("nuevo", nuevo)
            .addValue("motivo", motivo)
            .addValue("en", Timestamp.from(en))
            .addValue("por", porId));
  }

  void anular(long id, Instant en, long porId, String motivo) {
    jdbc.update(
        """
        UPDATE correspondencia SET anulada_en = :en, anulada_por_id = :por,
          motivo_anulacion = :motivo, version = version + 1
        WHERE id = :id AND anulada_en IS NULL
        """,
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("en", Timestamp.from(en))
            .addValue("por", porId)
            .addValue("motivo", motivo));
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
            "SELECT c.*, u.nombre_completo AS creado_por_nombre,"
                + " r.nombre_completo AS responsable_nombre,"
                + " an.nombre_completo AS anulada_por_nombre, "
                + ALERTA
                + """
                 AS alerta
                FROM correspondencia c
                JOIN usuarios u ON u.id = c.creado_por_id
                LEFT JOIN usuarios r ON r.id = c.responsable_id
                LEFT JOIN usuarios an ON an.id = c.anulada_por_id
                WHERE c.id = :id
                """,
            p,
            (rs, n) -> {
              TipoCorrespondencia tipo = TipoCorrespondencia.valueOf(rs.getString("tipo"));
              Instant anuladaEn = instante(rs, "anulada_en");
              return new Detalle(
                  rs.getLong("id"),
                  tipo,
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
                  List.of(),
                  rs.getLong("version"),
                  persona(rs, "responsable_id", "responsable_nombre"),
                  anuladaEn == null
                      ? null
                      : new Anulacion(
                          anuladaEn,
                          persona(rs, "anulada_por_id", "anulada_por_nombre"),
                          rs.getString("motivo_anulacion")),
                  CamposMinimos.nombres(CamposMinimos.faltantes(tipo, valores(rs))));
            });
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
    Map<Long, List<CambioCampo>> cambiosPorActuacion =
        jdbc
            .query(
                """
                SELECT actuacion_id, campo, valor_anterior, valor_nuevo
                FROM correspondencia_correccion WHERE correspondencia_id = :id ORDER BY id
                """,
                p,
                (rs, n) -> {
                  CampoCorrespondencia campo = CampoCorrespondencia.valueOf(rs.getString("campo"));
                  return Map.entry(
                      rs.getLong("actuacion_id"),
                      new CambioCampo(
                          campo.nombre(),
                          campo.etiqueta(),
                          rs.getString("valor_anterior"),
                          rs.getString("valor_nuevo")));
                })
            .stream()
            .collect(
                Collectors.groupingBy(
                    Map.Entry::getKey,
                    HashMap::new,
                    Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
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
              long actuacionId = rs.getLong("id");
              return new Actuacion(
                  actuacionId,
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
                  new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")),
                  cambiosPorActuacion.getOrDefault(actuacionId, List.of()));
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
            relaciones,
            d.version(),
            d.responsable(),
            d.anulacion(),
            d.camposMinimosFaltantes()));
  }

  /**
   * Con {@code enDocumentos}, el texto también se busca en el contenido validado de los adjuntos
   * (CU-26). Solo se consulta {@code texto_documental_validado}: el texto pendiente, fallido o sin
   * validar no está en esa tabla.
   */
  Pagina<Resumen> buscar(Filtro f, boolean enDocumentos, LocalDate hoy, ZoneId zona) {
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
            OR c.referencia_externa ILIKE :texto
          """
              + (enDocumentos
                  ? """
                   OR EXISTS (SELECT 1 FROM texto_documental_validado t
                     WHERE t.correspondencia_id = c.id
                       AND t.documento @@ websearch_to_tsquery('spanish', unaccent(:palabras)))
                  """
                  : "")
              + ")");
      p.addValue("texto", "%" + escaparLike(f.texto().strip()) + "%");
      p.addValue("palabras", f.texto().strip());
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
      condiciones.add(ALERTA);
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
                + DESDE_RESUMEN
                + donde
                + " ORDER BY c.id DESC LIMIT :limite OFFSET :desplazamiento",
            p,
            RESUMEN);
    if (enDocumentos && !elementos.isEmpty()) {
      Map<Long, Coincidencia> halladas =
          coincidencias(f.texto().strip(), elementos.stream().map(Resumen::id).toList());
      elementos = elementos.stream().map(r -> r.con(halladas.get(r.id()))).toList();
    }
    return new Pagina<>(elementos, f.pagina(), f.tamano(), total == null ? 0 : total);
  }

  /** El documento que mejor coincide de cada oficio, con el fragmento donde aparece lo buscado. */
  private Map<Long, Coincidencia> coincidencias(String palabras, List<Long> oficios) {
    Map<Long, Coincidencia> halladas = new HashMap<>();
    jdbc.query(
        """
        SELECT m.correspondencia_id, m.procesamiento_id, a.nombre_original,
               ts_headline('spanish', m.texto, m.consulta,
                   'StartSel=⟦, StopSel=⟧, MaxWords=35, MinWords=12, MaxFragments=2, FragmentDelimiter=" … "')
                   AS fragmento
        FROM (
          SELECT DISTINCT ON (t.correspondencia_id)
                 t.correspondencia_id, t.procesamiento_id, t.adjunto_id, t.texto, q.consulta
          FROM texto_documental_validado t
          CROSS JOIN (SELECT websearch_to_tsquery('spanish', unaccent(:palabras)) AS consulta) q
          WHERE t.correspondencia_id IN (:oficios) AND t.documento @@ q.consulta
          ORDER BY t.correspondencia_id, ts_rank(t.documento, q.consulta) DESC, t.id DESC
        ) m
        JOIN correspondencia_adjunto a ON a.id = m.adjunto_id
        """,
        new MapSqlParameterSource("palabras", palabras).addValue("oficios", oficios),
        rs -> {
          halladas.put(
              rs.getLong("correspondencia_id"),
              new Coincidencia(
                  rs.getLong("procesamiento_id"),
                  rs.getString("nombre_original"),
                  rs.getString("fragmento")));
        });
    return halladas;
  }

  /**
   * Bandeja compartida de avisos: seguimiento alcanzado sin respuesta y no anulado. Con {@code
   * responsableId}, solo los asignados a esa persona.
   */
  List<Resumen> alertas(LocalDate hoy, Long responsableId) {
    MapSqlParameterSource p = new MapSqlParameterSource("hoy", hoy);
    String filtroResponsable = "";
    if (responsableId != null) {
      filtroResponsable = " AND c.responsable_id = :responsable";
      p.addValue("responsable", responsableId);
    }
    return jdbc.query(
        "SELECT "
            + COLUMNAS_RESUMEN
            + DESDE_RESUMEN
            + " WHERE "
            + ALERTA
            + filtroResponsable
            + " ORDER BY c.fecha_seguimiento, c.id",
        p,
        RESUMEN);
  }

  private static final RowMapper<Resumen> RESUMEN =
      (rs, n) -> {
        TipoCorrespondencia tipo = TipoCorrespondencia.valueOf(rs.getString("tipo"));
        return new Resumen(
            rs.getLong("id"),
            tipo,
            rs.getString("referencia_externa"),
            rs.getString("asunto"),
            rs.getString("remitente"),
            rs.getString("destinatario"),
            rs.getObject("fecha_documento", LocalDate.class),
            rs.getObject("fecha_seguimiento", LocalDate.class),
            rs.getBoolean("respuesta_registrada"),
            rs.getBoolean("alerta"),
            instante(rs, "creado_en"),
            rs.getInt("adjuntos"),
            rs.getTimestamp("anulada_en") != null,
            persona(rs, "responsable_id", "responsable_nombre"),
            CamposMinimos.nombres(CamposMinimos.faltantes(tipo, valores(rs))),
            null);
      };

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

  /**
   * Valores de los campos corregibles presentes en la fila (texto o fecha ISO). Las columnas que la
   * consulta no trae se omiten.
   */
  private static Map<CampoCorrespondencia, String> valores(ResultSet rs) throws SQLException {
    Map<CampoCorrespondencia, String> valores = new EnumMap<>(CampoCorrespondencia.class);
    java.sql.ResultSetMetaData meta = rs.getMetaData();
    List<String> columnas = new ArrayList<>();
    for (int i = 1; i <= meta.getColumnCount(); i++) {
      columnas.add(meta.getColumnLabel(i).toLowerCase());
    }
    for (CampoCorrespondencia campo : CampoCorrespondencia.values()) {
      if (!columnas.contains(campo.columna())) {
        continue;
      }
      if (campo.esFecha()) {
        LocalDate fecha = rs.getObject(campo.columna(), LocalDate.class);
        valores.put(campo, fecha == null ? null : fecha.toString());
      } else {
        valores.put(campo, rs.getString(campo.columna()));
      }
    }
    return valores;
  }

  private static Persona persona(ResultSet rs, String columnaId, String columnaNombre)
      throws SQLException {
    long id = rs.getLong(columnaId);
    return rs.wasNull() ? null : new Persona(id, rs.getString(columnaNombre));
  }

  private static Instant instante(ResultSet rs, String columna) throws SQLException {
    Timestamp t = rs.getTimestamp(columna);
    return t == null ? null : t.toInstant();
  }

  /** Escapa los comodines de LIKE para buscar el texto literal. */
  private static String escaparLike(String texto) {
    return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
