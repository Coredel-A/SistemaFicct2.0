package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Autoridad;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Cambio;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Determinacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaDeterminacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Persona;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ResultadoDeterminacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SituacionRequisito;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SituacionSolicitud;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.VerificacionRequisito;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos de requisitos verificados, determinaciones y correcciones. Los datos de una
 * solicitud solo cambian después de {@link #autorizarCambio(long)} en la misma transacción (la base
 * de datos lo exige).
 */
@Repository
class ResolucionRepositorio {

  /** Datos corregibles de una solicitud. */
  record Datos(
      String estudianteNombre,
      String estudianteRegistro,
      String periodo,
      LocalDate fechaRecepcion,
      String descripcion,
      BigDecimal ppa,
      String procedencia) {}

  private final NamedParameterJdbcTemplate jdbc;

  ResolucionRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private static MapSqlParameterSource id(long id) {
    return new MapSqlParameterSource("id", id);
  }

  // ---------- situación y requisitos ----------

  SituacionSolicitud situacion(long solicitudId) {
    return SituacionSolicitud.valueOf(
        jdbc.queryForObject(
            "SELECT " + SolicitudRepositorio.SITUACION + " FROM solicitud s WHERE s.id = :id",
            id(solicitudId),
            String.class));
  }

  /** Última situación de cada requisito verificado. */
  List<VerificacionRequisito> verificaciones(long solicitudId) {
    return jdbc.query(
        """
        SELECT DISTINCT ON (requisito_id) requisito_id, situacion FROM solicitud_requisito
        WHERE solicitud_id = :id ORDER BY requisito_id, id DESC
        """,
        id(solicitudId),
        (rs, n) ->
            new VerificacionRequisito(
                rs.getLong("requisito_id"), SituacionRequisito.valueOf(rs.getString("situacion"))));
  }

  void insertarVerificacion(long solicitudId, long actuacionId, VerificacionRequisito v) {
    jdbc.update(
        """
        INSERT INTO solicitud_requisito (solicitud_id, requisito_id, actuacion_id, situacion)
        VALUES (:id, :requisito, :actuacion, :situacion)
        """,
        id(solicitudId)
            .addValue("requisito", v.requisitoId())
            .addValue("actuacion", actuacionId)
            .addValue("situacion", v.situacion().name()));
  }

  // ---------- determinaciones ----------

  void insertarDeterminacion(
      long solicitudId, long actuacionId, NuevaDeterminacion d, String motivo) {
    jdbc.update(
        """
        INSERT INTO solicitud_determinacion (solicitud_id, actuacion_id, resultado, fecha, director,
          decano, vicedecano, motivo)
        VALUES (:id, :actuacion, :resultado, :fecha, :director, :decano, :vicedecano, :motivo)
        """,
        id(solicitudId)
            .addValue("actuacion", actuacionId)
            .addValue("resultado", d.resultado().name())
            .addValue("fecha", d.fecha())
            .addValue("director", d.autoridades().contains(Autoridad.DIRECTOR))
            .addValue("decano", d.autoridades().contains(Autoridad.DECANO))
            .addValue("vicedecano", d.autoridades().contains(Autoridad.VICEDECANO))
            .addValue("motivo", motivo));
  }

  List<Determinacion> determinaciones(long solicitudId) {
    return jdbc.query(
        """
        SELECT d.*, a.registrado_en, a.registrado_por_id, u.nombre_completo
        FROM solicitud_determinacion d
        JOIN solicitud_actuacion a ON a.id = d.actuacion_id
        JOIN usuarios u ON u.id = a.registrado_por_id
        WHERE d.solicitud_id = :id ORDER BY d.id DESC
        """,
        id(solicitudId),
        (rs, n) -> {
          List<Autoridad> autoridades = new ArrayList<>();
          for (Autoridad a : Autoridad.values()) {
            if (rs.getBoolean(a.name().toLowerCase(java.util.Locale.ROOT))) {
              autoridades.add(a);
            }
          }
          return new Determinacion(
              rs.getLong("id"),
              rs.getLong("actuacion_id"),
              ResultadoDeterminacion.valueOf(rs.getString("resultado")),
              rs.getObject("fecha", LocalDate.class),
              autoridades,
              rs.getString("motivo"),
              SolicitudRepositorio.instante(rs, "registrado_en"),
              persona(rs));
        });
  }

  // ---------- corrección y anulación ----------

  void autorizarCambio(long solicitudId) {
    jdbc.queryForObject(
        "SELECT set_config('ficct.solicitud_autorizada', :id, true)",
        new MapSqlParameterSource("id", String.valueOf(solicitudId)),
        String.class);
  }

  void insertarCorreccion(long solicitudId, long actuacionId, Cambio c) {
    jdbc.update(
        """
        INSERT INTO solicitud_correccion (solicitud_id, actuacion_id, campo, valor_anterior,
          valor_nuevo)
        VALUES (:id, :actuacion, :campo, :anterior, :nuevo)
        """,
        id(solicitudId)
            .addValue("actuacion", actuacionId)
            .addValue("campo", c.etiqueta())
            .addValue("anterior", c.valorAnterior())
            .addValue("nuevo", c.valorNuevo()));
  }

  void actualizar(long solicitudId, Datos d) {
    jdbc.update(
        """
        UPDATE solicitud SET estudiante_nombre = :nombre, estudiante_registro = :registro,
          periodo = :periodo, fecha_recepcion = :recepcion, descripcion = :descripcion, ppa = :ppa,
          procedencia = :procedencia, version = version + 1
        WHERE id = :id
        """,
        id(solicitudId)
            .addValue("nombre", d.estudianteNombre())
            .addValue("registro", d.estudianteRegistro())
            .addValue("periodo", d.periodo())
            .addValue("recepcion", d.fechaRecepcion())
            .addValue("descripcion", d.descripcion())
            .addValue("ppa", d.ppa())
            .addValue("procedencia", d.procedencia()));
  }

  void borrarMaterias(long solicitudId) {
    jdbc.update("DELETE FROM solicitud_materia WHERE solicitud_id = :id", id(solicitudId));
  }

  void anular(long solicitudId, Instant en, long porId, String motivo) {
    jdbc.update(
        """
        UPDATE solicitud SET anulada_en = :en, anulada_por_id = :por, motivo_anulacion = :motivo,
          version = version + 1
        WHERE id = :id
        """,
        id(solicitudId)
            .addValue("en", Timestamp.from(en))
            .addValue("por", porId)
            .addValue("motivo", motivo));
  }

  /** Campos corregidos y requisitos verificados, por actuación. */
  Map<Long, List<Cambio>> cambios(long solicitudId) {
    Map<Long, List<Cambio>> resultado = new HashMap<>();
    jdbc.query(
        """
        SELECT actuacion_id, campo, valor_anterior, valor_nuevo FROM solicitud_correccion
        WHERE solicitud_id = :id ORDER BY id
        """,
        id(solicitudId),
        rs -> {
          resultado
              .computeIfAbsent(rs.getLong("actuacion_id"), k -> new ArrayList<>())
              .add(
                  new Cambio(
                      rs.getString("campo"),
                      rs.getString("valor_anterior"),
                      rs.getString("valor_nuevo")));
        });
    jdbc.query(
        """
        SELECT v.actuacion_id, r.descripcion, v.situacion,
          lag(v.situacion) OVER (PARTITION BY v.requisito_id ORDER BY v.id) AS anterior
        FROM solicitud_requisito v JOIN requisito r ON r.id = v.requisito_id
        WHERE v.solicitud_id = :id ORDER BY v.id
        """,
        id(solicitudId),
        rs -> {
          resultado
              .computeIfAbsent(rs.getLong("actuacion_id"), k -> new ArrayList<>())
              .add(
                  new Cambio(
                      rs.getString("descripcion"),
                      etiquetaRequisito(rs.getString("anterior")),
                      etiquetaRequisito(rs.getString("situacion"))));
        });
    return resultado;
  }

  private static String etiquetaRequisito(String situacion) {
    return situacion == null ? null : SituacionRequisito.valueOf(situacion).etiqueta();
  }

  private static Persona persona(ResultSet rs) throws SQLException {
    return new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo"));
  }
}
