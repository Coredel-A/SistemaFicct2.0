package bo.edu.uagrm.ficct.api.alertas;

import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Alerta;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Atencion;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.EstadoAlerta;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.NuevaAtencion;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Regla;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Atenciones registradas por personas. Tabla de solo inserción. */
@Repository
class AlertasRepositorio {

  /** Identifica una alerta: la regla, el registro de origen y el hecho concreto. */
  record Clave(Regla regla, long entidadId, String condicion) {
    static Clave de(Alerta a) {
      return new Clave(a.regla(), a.entidadId(), a.condicion());
    }
  }

  private final NamedParameterJdbcTemplate jdbc;

  AlertasRepositorio(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Atenciones de los registros indicados, de la última a la primera. */
  Map<Clave, List<Atencion>> atenciones(Set<Long> entidades) {
    Map<Clave, List<Atencion>> resultado = new HashMap<>();
    if (entidades.isEmpty()) {
      return resultado;
    }
    jdbc.query(
        """
        SELECT a.*, u.nombre_completo FROM alerta_atencion a
        JOIN usuarios u ON u.id = a.registrado_por_id
        WHERE a.entidad_id IN (:entidades) ORDER BY a.id DESC
        """,
        new MapSqlParameterSource("entidades", entidades),
        rs -> {
          resultado
              .computeIfAbsent(
                  new Clave(
                      Regla.valueOf(rs.getString("regla")),
                      rs.getLong("entidad_id"),
                      rs.getString("condicion")),
                  k -> new ArrayList<>())
              .add(
                  new Atencion(
                      EstadoAlerta.valueOf(rs.getString("estado")),
                      rs.getString("nota"),
                      rs.getTimestamp("registrado_en").toInstant(),
                      new Persona(
                          rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
        });
    return resultado;
  }

  long insertar(NuevaAtencion s, String motivo, Instant ahora, long actorId) {
    return jdbc.queryForObject(
        """
        INSERT INTO alerta_atencion (regla, entidad_id, condicion, estado, motivo, nota,
          registrado_en, registrado_por_id)
        VALUES (:regla, :entidad, :condicion, :estado, :motivo, :nota, :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource("regla", s.regla().name())
            .addValue("entidad", s.entidadId())
            .addValue("condicion", s.condicion())
            .addValue("estado", s.estado().name())
            .addValue("motivo", motivo)
            .addValue("nota", s.nota().strip())
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId),
        Long.class);
  }
}
