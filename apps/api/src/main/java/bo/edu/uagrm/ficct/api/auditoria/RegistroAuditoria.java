package bo.edu.uagrm.ficct.api.auditoria;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escritura en la bitácora de auditoría (RF-03, RNF-06).
 *
 * <p>Solo inserta: este componente no ofrece operaciones de modificación ni borrado, y la base de
 * datos rechaza {@code UPDATE}, {@code DELETE} y {@code TRUNCATE} sobre la tabla mediante triggers
 * (migración V1). Si se llama dentro de una transacción, el evento se confirma o revierte junto con
 * el cambio que describe (RNF-07).
 */
@Component
public class RegistroAuditoria {

  private static final String INSERTAR =
      """
      INSERT INTO bitacora_auditoria
          (fecha_hora, actor_id, actor_nombre_usuario, accion, resultado,
           entidad, entidad_id, direccion_ip, detalle)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb))
      """;

  private final JdbcTemplate jdbc;
  private final JsonMapper json;
  private final Clock reloj;

  public RegistroAuditoria(JdbcTemplate jdbc, JsonMapper json, Clock reloj) {
    this.jdbc = jdbc;
    this.json = json;
    this.reloj = reloj;
  }

  public void registrar(EventoAuditoria evento) {
    String detalle = evento.detalle().isEmpty() ? null : json.writeValueAsString(evento.detalle());
    jdbc.update(
        INSERTAR,
        OffsetDateTime.ofInstant(reloj.instant(), ZoneOffset.UTC),
        evento.actorId(),
        evento.actorNombreUsuario(),
        evento.accion().name(),
        evento.resultado().name(),
        evento.entidad(),
        evento.entidadId(),
        evento.direccionIp(),
        detalle);
  }
}
