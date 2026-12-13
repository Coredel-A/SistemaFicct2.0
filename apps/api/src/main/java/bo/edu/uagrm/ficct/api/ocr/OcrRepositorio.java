package bo.edu.uagrm.ficct.api.ocr;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.AdjuntoProcesable;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Estado;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.OrigenTexto;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Persona;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Resumen;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Segmento;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Version;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos del OCR con SQL explícito. Solo <strong>lee</strong> los adjuntos de
 * correspondencia; el texto, los segmentos y el índice de texto validado solo se insertan.
 */
@Repository
public class OcrRepositorio {

  /** Datos del original que el ejecutor necesita para preparar la copia de trabajo. */
  record Trabajo(
      long id,
      long correspondenciaId,
      long adjuntoId,
      String clave,
      String formato,
      String sha256) {}

  /** Adjunto de correspondencia (solo lectura). */
  record AdjuntoOrigen(long id, String formato, String sha256) {}

  /** Estado bloqueado de un procesamiento para revisarlo en una transacción. */
  record Bloqueo(
      long id, Estado estado, long correspondenciaId, long adjuntoId, int versionActual) {}

  private static final String RESUMEN_SQL =
      """
      SELECT p.id, p.estado, p.correspondencia_id, c.asunto, c.referencia_externa, p.adjunto_id,
             a.nombre_original, a.formato, p.solicitado_en, p.solicitado_por_id,
             us.nombre_completo AS solicitado_por_nombre, p.codigo_error
      FROM ocr_procesamiento p
      JOIN correspondencia c ON c.id = p.correspondencia_id
      JOIN correspondencia_adjunto a ON a.id = p.adjunto_id
      JOIN usuarios us ON us.id = p.solicitado_por_id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public OcrRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  Optional<AdjuntoOrigen> adjunto(long correspondenciaId, long adjuntoId) {
    return jdbc
        .query(
            """
            SELECT id, formato, sha256 FROM correspondencia_adjunto
            WHERE id = :adjunto AND correspondencia_id = :correspondencia
            """,
            new MapSqlParameterSource()
                .addValue("adjunto", adjuntoId)
                .addValue("correspondencia", correspondenciaId),
            (rs, n) ->
                new AdjuntoOrigen(
                    rs.getLong("id"), rs.getString("formato"), rs.getString("sha256")))
        .stream()
        .findFirst();
  }

  /** Procesamiento vigente (no fallido) de un adjunto, si existe. */
  Optional<Long> vigenteDe(long adjuntoId) {
    return jdbc
        .queryForList(
            "SELECT id FROM ocr_procesamiento WHERE adjunto_id = :adjunto AND estado <> 'FALLIDO'",
            new MapSqlParameterSource("adjunto", adjuntoId),
            Long.class)
        .stream()
        .findFirst();
  }

  long insertar(
      long correspondenciaId, long adjuntoId, String sha256, Instant ahora, long actorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO ocr_procesamiento (origen, correspondencia_id, adjunto_id, sha256_original,
            estado, solicitado_en, solicitado_por_id)
        VALUES ('CORRESPONDENCIA_ADJUNTO', :correspondencia, :adjunto, :sha256, 'PENDIENTE',
            :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("correspondencia", correspondenciaId)
            .addValue("adjunto", adjuntoId)
            .addValue("sha256", sha256)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId),
        Long.class);
  }

  /** Pasa de PENDIENTE a EN_PROCESO y devuelve lo necesario para procesar; vacío si no aplica. */
  Optional<Trabajo> iniciar(long id, Instant ahora) {
    return jdbc
        .query(
            """
            WITH iniciado AS (
                UPDATE ocr_procesamiento SET estado = 'EN_PROCESO', iniciado_en = :ahora
                WHERE id = :id AND estado = 'PENDIENTE'
                RETURNING id, correspondencia_id, adjunto_id, sha256_original)
            SELECT i.id, i.correspondencia_id, i.adjunto_id, i.sha256_original,
                   a.clave_almacenamiento, a.formato
            FROM iniciado i JOIN correspondencia_adjunto a ON a.id = i.adjunto_id
            """,
            new MapSqlParameterSource().addValue("id", id).addValue("ahora", Timestamp.from(ahora)),
            (rs, n) ->
                new Trabajo(
                    rs.getLong("id"),
                    rs.getLong("correspondencia_id"),
                    rs.getLong("adjunto_id"),
                    rs.getString("clave_almacenamiento"),
                    rs.getString("formato"),
                    rs.getString("sha256_original")))
        .stream()
        .findFirst();
  }

  /** Registra el texto del motor (versión 1) y sus segmentos, y deja el procesamiento EXTRAIDO. */
  boolean registrarExtraccion(long id, MotorOcr.Resultado resultado, Instant ahora) {
    int actualizados =
        jdbc.update(
            """
            UPDATE ocr_procesamiento
            SET estado = 'EXTRAIDO', motor = :motor, paginas = :paginas, finalizado_en = :ahora
            WHERE id = :id AND estado = 'EN_PROCESO'
            """,
            new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("motor", recortar(resultado.motor(), 120))
                .addValue("paginas", resultado.paginas() > 0 ? resultado.paginas() : null)
                .addValue("ahora", Timestamp.from(ahora)));
    if (actualizados == 0) {
      return false;
    }
    jdbc.update(
        """
        INSERT INTO ocr_texto (procesamiento_id, numero, origen, texto, registrado_en)
        VALUES (:id, 1, 'MOTOR', :texto, :ahora)
        """,
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("texto", resultado.texto())
            .addValue("ahora", Timestamp.from(ahora)));
    MapSqlParameterSource[] segmentos =
        resultado.segmentos().stream()
            .filter(s -> s.texto() != null && !s.texto().isBlank())
            .map(s ->
                new MapSqlParameterSource()
                    .addValue("id", id)
                    .addValue("pagina", Math.max(1, s.pagina()))
                    .addValue("orden", Math.max(1, s.orden()))
                    .addValue("texto", recortar(s.texto(), 2000))
                    .addValue("confianza", s.confianza()))
            .toArray(MapSqlParameterSource[]::new);
    if (segmentos.length > 0) {
      jdbc.batchUpdate(
          """
          INSERT INTO ocr_segmento (procesamiento_id, pagina, orden, texto, confianza)
          VALUES (:id, :pagina, :orden, :texto, :confianza)
          """,
          segmentos);
    }
    return true;
  }

  /** Marca el procesamiento como fallido si aún no terminó. */
  boolean fallar(long id, String codigo, String mensaje, Instant ahora) {
    return jdbc.update(
            """
            UPDATE ocr_procesamiento
            SET estado = 'FALLIDO', codigo_error = :codigo, mensaje_error = :mensaje,
                finalizado_en = :ahora
            WHERE id = :id AND estado IN ('PENDIENTE', 'EN_PROCESO')
            """,
            new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("codigo", recortar(codigo, 60))
                .addValue("mensaje", recortar(mensaje, 500))
                .addValue("ahora", Timestamp.from(ahora)))
        > 0;
  }

  /** Al arrancar: los trabajos sin terminar quedan interrumpidos (no hay cola durable). */
  List<Long> interrumpirPendientes(String mensaje, Instant ahora) {
    return jdbc.queryForList(
        """
        UPDATE ocr_procesamiento
        SET estado = 'FALLIDO', codigo_error = 'INTERRUMPIDO', mensaje_error = :mensaje,
            finalizado_en = :ahora
        WHERE estado IN ('PENDIENTE', 'EN_PROCESO')
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("mensaje", mensaje)
            .addValue("ahora", Timestamp.from(ahora)),
        Long.class);
  }

  Pagina<Resumen> listar(Estado estado, Long correspondenciaId, int pagina, int tamano) {
    StringBuilder sql = new StringBuilder(RESUMEN_SQL).append(" WHERE TRUE");
    MapSqlParameterSource parametros = new MapSqlParameterSource();
    if (estado != null) {
      sql.append(" AND p.estado = :estado");
      parametros.addValue("estado", estado.name());
    }
    if (correspondenciaId != null) {
      sql.append(" AND p.correspondencia_id = :correspondencia");
      parametros.addValue("correspondencia", correspondenciaId);
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY p.solicitado_en DESC, p.id DESC",
        parametros,
        RESUMEN,
        pagina,
        tamano);
  }

  Optional<Resumen> resumen(long id) {
    return jdbc
        .query(RESUMEN_SQL + " WHERE p.id = :id", new MapSqlParameterSource("id", id), RESUMEN)
        .stream()
        .findFirst();
  }

  /** Columnas propias del procesamiento para el detalle. */
  record Extra(
      String mensajeError,
      String motor,
      Integer paginas,
      Instant iniciadoEn,
      Instant finalizadoEn,
      Instant validadoEn,
      Persona validadoPor) {}

  Extra extra(long id) {
    return jdbc.queryForObject(
        """
        SELECT p.mensaje_error, p.motor, p.paginas, p.iniciado_en, p.finalizado_en, p.validado_en,
               p.validado_por_id, uv.nombre_completo AS validado_por_nombre
        FROM ocr_procesamiento p LEFT JOIN usuarios uv ON uv.id = p.validado_por_id
        WHERE p.id = :id
        """,
        new MapSqlParameterSource("id", id),
        (rs, n) ->
            new Extra(
                rs.getString("mensaje_error"),
                rs.getString("motor"),
                rs.getObject("paginas", Integer.class),
                instante(rs, "iniciado_en"),
                instante(rs, "finalizado_en"),
                instante(rs, "validado_en"),
                persona(rs, "validado_por_id", "validado_por_nombre")));
  }

  List<Version> versiones(long id) {
    return jdbc.query(
        """
        SELECT t.numero, t.origen, t.registrado_en, t.registrado_por_id,
               u.nombre_completo AS registrado_por_nombre
        FROM ocr_texto t LEFT JOIN usuarios u ON u.id = t.registrado_por_id
        WHERE t.procesamiento_id = :id ORDER BY t.numero
        """,
        new MapSqlParameterSource("id", id),
        (rs, n) ->
            new Version(
                rs.getInt("numero"),
                OrigenTexto.valueOf(rs.getString("origen")),
                instante(rs, "registrado_en"),
                persona(rs, "registrado_por_id", "registrado_por_nombre")));
  }

  Optional<String> textoVersion(long id, int numero) {
    return jdbc
        .queryForList(
            "SELECT texto FROM ocr_texto WHERE procesamiento_id = :id AND numero = :numero",
            new MapSqlParameterSource().addValue("id", id).addValue("numero", numero),
            String.class)
        .stream()
        .findFirst();
  }

  /** Segmentos de menor confianza primero (los que no la informan, al principio). */
  List<Segmento> segmentosMenorConfianza(long id, int limite) {
    return jdbc.query(
        """
        SELECT pagina, orden, texto, confianza FROM ocr_segmento
        WHERE procesamiento_id = :id
        ORDER BY confianza ASC NULLS FIRST, pagina, orden
        LIMIT :limite
        """,
        new MapSqlParameterSource().addValue("id", id).addValue("limite", limite),
        (rs, n) ->
            new Segmento(
                rs.getInt("pagina"),
                rs.getInt("orden"),
                rs.getString("texto"),
                rs.getBigDecimal("confianza")));
  }

  int totalSegmentos(long id) {
    Integer total =
        jdbc.queryForObject(
            "SELECT count(*) FROM ocr_segmento WHERE procesamiento_id = :id",
            new MapSqlParameterSource("id", id),
            Integer.class);
    return total == null ? 0 : total;
  }

  Optional<Bloqueo> bloquear(long id) {
    return jdbc
        .query(
            """
            SELECT p.id, p.estado, p.correspondencia_id, p.adjunto_id,
                   COALESCE((SELECT max(numero) FROM ocr_texto t WHERE t.procesamiento_id = p.id), 0)
                       AS version_actual
            FROM ocr_procesamiento p WHERE p.id = :id FOR UPDATE OF p
            """,
            new MapSqlParameterSource("id", id),
            (rs, n) ->
                new Bloqueo(
                    rs.getLong("id"),
                    Estado.valueOf(rs.getString("estado")),
                    rs.getLong("correspondencia_id"),
                    rs.getLong("adjunto_id"),
                    rs.getInt("version_actual")))
        .stream()
        .findFirst();
  }

  void insertarCorreccion(long id, int numero, String texto, Instant ahora, long actorId) {
    jdbc.update(
        """
        INSERT INTO ocr_texto (procesamiento_id, numero, origen, texto, registrado_en,
            registrado_por_id)
        VALUES (:id, :numero, 'CORRECCION', :texto, :ahora, :actor)
        """,
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("numero", numero)
            .addValue("texto", texto)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId));
  }

  /** Marca VALIDADO y copia la versión validada al índice de búsqueda (sin tildes). */
  void validar(Bloqueo bloqueo, int numero, Instant ahora, long actorId) {
    MapSqlParameterSource parametros =
        new MapSqlParameterSource()
            .addValue("id", bloqueo.id())
            .addValue("numero", numero)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId);
    jdbc.update(
        """
        UPDATE ocr_procesamiento SET estado = 'VALIDADO', validado_en = :ahora,
            validado_por_id = :actor
        WHERE id = :id AND estado = 'EXTRAIDO'
        """,
        parametros);
    jdbc.update(
        """
        INSERT INTO texto_documental_validado (procesamiento_id, texto_id, correspondencia_id,
            adjunto_id, texto, documento, validado_en, validado_por_id)
        SELECT p.id, t.id, p.correspondencia_id, p.adjunto_id, t.texto,
               to_tsvector('spanish', unaccent(t.texto)), :ahora, :actor
        FROM ocr_procesamiento p JOIN ocr_texto t ON t.procesamiento_id = p.id
        WHERE p.id = :id AND t.numero = :numero
        """,
        parametros);
  }

  /** Adjuntos de un oficio con su procesamiento vigente o, si no hay, el último fallido. */
  List<AdjuntoProcesable> adjuntosDe(long correspondenciaId) {
    return jdbc.query(
        """
        SELECT a.id, a.nombre_original, a.formato, a.tamano_bytes, p.id AS procesamiento_id,
               p.estado
        FROM correspondencia_adjunto a
        LEFT JOIN LATERAL (
            SELECT id, estado FROM ocr_procesamiento x
            WHERE x.adjunto_id = a.id
            ORDER BY (x.estado <> 'FALLIDO') DESC, x.id DESC LIMIT 1) p ON TRUE
        WHERE a.correspondencia_id = :correspondencia
        ORDER BY a.id
        """,
        new MapSqlParameterSource("correspondencia", correspondenciaId),
        (rs, n) -> {
          String formato = rs.getString("formato");
          String estado = rs.getString("estado");
          return new AdjuntoProcesable(
              rs.getLong("id"),
              rs.getString("nombre_original"),
              formato,
              rs.getLong("tamano_bytes"),
              MotorOcr.FORMATOS_ADMITIDOS.contains(FormatoDocumento.valueOf(formato)),
              rs.getObject("procesamiento_id", Long.class),
              estado == null ? null : Estado.valueOf(estado));
        });
  }

  boolean correspondenciaExiste(long id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM correspondencia WHERE id = :id)",
            new MapSqlParameterSource("id", id),
            Boolean.class));
  }

  private static final RowMapper<Resumen> RESUMEN =
      (rs, n) ->
          new Resumen(
              rs.getLong("id"),
              Estado.valueOf(rs.getString("estado")),
              rs.getLong("correspondencia_id"),
              rs.getString("asunto"),
              rs.getString("referencia_externa"),
              rs.getLong("adjunto_id"),
              rs.getString("nombre_original"),
              rs.getString("formato"),
              instante(rs, "solicitado_en"),
              persona(rs, "solicitado_por_id", "solicitado_por_nombre"),
              rs.getString("codigo_error"));

  private static Instant instante(ResultSet rs, String columna) throws SQLException {
    Timestamp valor = rs.getTimestamp(columna);
    return valor == null ? null : valor.toInstant();
  }

  private static Persona persona(ResultSet rs, String id, String nombre) throws SQLException {
    Long valor = rs.getObject(id, Long.class);
    return valor == null ? null : new Persona(valor, rs.getString(nombre));
  }

  private static String recortar(String texto, int maximo) {
    if (texto == null) {
      return null;
    }
    return texto.length() <= maximo ? texto : texto.substring(0, maximo);
  }
}
