package bo.edu.uagrm.ficct.api.memoria;

import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.DocumentoEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Evento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.EventosDelMes;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoParticipante;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Participante;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.TipoDocumentoEvento;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL explícito de eventos, asistentes y sus documentos. Tablas de solo inserción. */
@Repository
public class EventosRepositorio {

  private static final String EVENTO =
      """
      SELECT v.*, u.nombre_completo AS registrado_por_nombre,
        (SELECT count(*) FROM evento_participante p WHERE p.evento_id = v.id) AS asistentes
      FROM evento v JOIN usuarios u ON u.id = v.registrado_por_id
      WHERE 1 = 1
      """;

  private final NamedParameterJdbcTemplate jdbc;

  EventosRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  Pagina<Evento> eventos(String texto, Integer anio, int pagina, int tamano) {
    StringBuilder sql = new StringBuilder(EVENTO);
    MapSqlParameterSource p = new MapSqlParameterSource();
    if (texto != null) {
      sql.append(
          " AND (v.nombre ILIKE :texto ESCAPE '\\' OR v.tipo ILIKE :texto ESCAPE '\\'"
              + " OR v.expositor ILIKE :texto ESCAPE '\\')");
      p.addValue("texto", MemoriaRepositorio.patron(texto));
    }
    if (anio != null) {
      sql.append(" AND extract(year FROM v.fecha_inicio) = :anio");
      p.addValue("anio", anio);
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY v.fecha_inicio DESC, v.id DESC",
        p,
        (rs, n) -> evento(rs),
        pagina,
        tamano);
  }

  Optional<Evento> evento(long id) {
    return jdbc
        .query(
            EVENTO + " AND v.id = :id", new MapSqlParameterSource("id", id), (rs, n) -> evento(rs))
        .stream()
        .findFirst();
  }

  long insertarEvento(NuevoEvento s, Instant ahora, long actor) {
    return jdbc.queryForObject(
        """
        INSERT INTO evento (nombre, tipo, fecha_inicio, fecha_fin, lugar_o_enlace, expositor,
          participantes_estimados, registrado_en, registrado_por_id)
        VALUES (:nombre, :tipo, :inicio, :fin, :lugar, :expositor, :estimados, :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource("nombre", s.nombre().strip())
            .addValue("tipo", s.tipo().strip())
            .addValue("inicio", s.fechaInicio())
            .addValue("fin", s.fechaFin())
            .addValue("lugar", s.lugarOEnlace().strip())
            .addValue("expositor", s.expositor().strip())
            .addValue("estimados", s.participantesEstimados())
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor),
        Long.class);
  }

  List<EventosDelMes> porMes(int anio) {
    return jdbc.query(
        """
        SELECT m AS mes, (SELECT count(*) FROM evento
          WHERE extract(year FROM fecha_inicio) = :anio AND extract(month FROM fecha_inicio) = m)
          AS eventos
        FROM generate_series(1, 12) AS m ORDER BY m
        """,
        new MapSqlParameterSource("anio", anio),
        (rs, n) -> new EventosDelMes(rs.getInt("mes"), rs.getLong("eventos")));
  }

  Pagina<Participante> participantes(long eventoId, String texto, int pagina, int tamano) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT p.*, (SELECT count(*) FROM evento_documento d WHERE d.participante_id = p.id)
              AS certificados
            FROM evento_participante p WHERE p.evento_id = :evento
            """);
    MapSqlParameterSource params = new MapSqlParameterSource("evento", eventoId);
    if (texto != null) {
      sql.append(
          " AND (p.nombre_completo ILIKE :texto ESCAPE '\\' OR p.correo ILIKE :texto ESCAPE '\\'"
              + " OR p.registro_universitario ILIKE :texto ESCAPE '\\')");
      params.addValue("texto", MemoriaRepositorio.patron(texto));
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY p.nombre_completo, p.id",
        params,
        (rs, n) -> participante(rs),
        pagina,
        tamano);
  }

  void bloquearEvento(long id) {
    jdbc.query(
        "SELECT id FROM evento WHERE id = :id FOR UPDATE",
        new MapSqlParameterSource("id", id),
        (rs, n) -> rs.getLong(1));
  }

  Participante participante(long id) {
    return jdbc.queryForObject(
        "SELECT p.*, (SELECT count(*) FROM evento_documento d WHERE d.participante_id = p.id)"
            + " AS certificados FROM evento_participante p WHERE p.id = :id",
        new MapSqlParameterSource("id", id),
        (rs, n) -> participante(rs));
  }

  boolean existeCorreo(long eventoId, String correo) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM evento_participante WHERE evento_id = :e"
                + " AND lower(correo) = lower(:c))",
            new MapSqlParameterSource("e", eventoId).addValue("c", correo),
            Boolean.class));
  }

  boolean participanteDelEvento(long eventoId, long participanteId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM evento_participante WHERE evento_id = :e AND id = :p)",
            new MapSqlParameterSource("e", eventoId).addValue("p", participanteId),
            Boolean.class));
  }

  long insertarParticipante(long eventoId, NuevoParticipante s, Instant ahora, long actor) {
    return jdbc.queryForObject(
        """
        INSERT INTO evento_participante (evento_id, nombre_completo, registro_universitario,
          correo, celular, registrado_en, registrado_por_id)
        VALUES (:evento, :nombre, :registro, :correo, :celular, :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource("evento", eventoId)
            .addValue("nombre", s.nombreCompleto().strip())
            .addValue("registro", texto(s.registroUniversitario()))
            .addValue("correo", s.correo().strip().toLowerCase(Locale.ROOT))
            .addValue("celular", texto(s.celular()))
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor),
        Long.class);
  }

  void insertarDocumento(
      long eventoId,
      TipoDocumentoEvento tipo,
      Long participanteId,
      long documentoId,
      Instant ahora,
      long actor) {
    jdbc.update(
        """
        INSERT INTO evento_documento (evento_id, tipo, participante_id, documento_id,
          registrado_en, registrado_por_id)
        VALUES (:evento, :tipo, :participante, :documento, :ahora, :actor)
        """,
        new MapSqlParameterSource("evento", eventoId)
            .addValue("tipo", tipo.name())
            .addValue("participante", participanteId)
            .addValue("documento", documentoId)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actor));
  }

  List<DocumentoEvento> documentos(long eventoId) {
    return jdbc.query(
        """
        SELECT e.id, e.tipo, e.participante_id, p.nombre_completo AS participante_nombre,
          e.documento_id, d.nombre_original, d.tamano_bytes, e.registrado_en,
          e.registrado_por_id, u.nombre_completo AS registrado_por_nombre
        FROM evento_documento e
        JOIN planificacion_documento d ON d.id = e.documento_id
        JOIN usuarios u ON u.id = e.registrado_por_id
        LEFT JOIN evento_participante p ON p.id = e.participante_id
        WHERE e.evento_id = :id ORDER BY e.id DESC
        """,
        new MapSqlParameterSource("id", eventoId),
        (rs, n) ->
            new DocumentoEvento(
                rs.getLong("id"),
                TipoDocumentoEvento.valueOf(rs.getString("tipo")),
                rs.getObject("participante_id", Long.class),
                rs.getString("participante_nombre"),
                DocumentosPlanificacion.documentoDe(rs),
                rs.getTimestamp("registrado_en").toInstant(),
                new Persona(
                    rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre"))));
  }

  boolean documentoDelEvento(long eventoId, long documentoId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM evento_documento WHERE evento_id = :e"
                + " AND documento_id = :d)",
            new MapSqlParameterSource("e", eventoId).addValue("d", documentoId),
            Boolean.class));
  }

  private static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }

  private static Participante participante(ResultSet rs) throws SQLException {
    return new Participante(
        rs.getLong("id"),
        rs.getString("nombre_completo"),
        rs.getString("registro_universitario"),
        rs.getString("correo"),
        rs.getString("celular"),
        rs.getLong("certificados"),
        rs.getTimestamp("registrado_en").toInstant());
  }

  private static Evento evento(ResultSet rs) throws SQLException {
    return new Evento(
        rs.getLong("id"),
        rs.getString("nombre"),
        rs.getString("tipo"),
        rs.getObject("fecha_inicio", LocalDate.class),
        rs.getObject("fecha_fin", LocalDate.class),
        rs.getString("lugar_o_enlace"),
        rs.getString("expositor"),
        rs.getObject("participantes_estimados", Integer.class),
        rs.getLong("asistentes"),
        rs.getTimestamp("registrado_en").toInstant(),
        new Persona(rs.getLong("registrado_por_id"), rs.getString("registrado_por_nombre")));
  }
}
