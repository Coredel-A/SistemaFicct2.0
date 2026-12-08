package bo.edu.uagrm.ficct.api.auditoria;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Evento a registrar en la bitácora. El detalle solo admite datos descriptivos: se rechazan claves
 * que parezcan contraseñas, tokens o secretos para impedir que lleguen a la bitácora por error.
 */
public record EventoAuditoria(
    AccionAuditoria accion,
    ResultadoAuditoria resultado,
    Long actorId,
    String actorNombreUsuario,
    String entidad,
    String entidadId,
    String direccionIp,
    Map<String, String> detalle) {

  private static final Pattern CLAVE_PROHIBIDA =
      Pattern.compile(
          ".*(contrasena|contraseña|password|clave|hash|token|secret|secreto|credencial|cookie).*");

  public EventoAuditoria {
    Objects.requireNonNull(accion, "accion");
    Objects.requireNonNull(resultado, "resultado");
    detalle = detalle == null ? Map.of() : Map.copyOf(detalle);
    for (String clave : detalle.keySet()) {
      if (CLAVE_PROHIBIDA.matcher(clave.toLowerCase(Locale.ROOT)).matches()) {
        throw new IllegalArgumentException(
            "La bitácora no admite datos sensibles en el detalle: " + clave);
      }
    }
  }

  public static Builder de(AccionAuditoria accion, ResultadoAuditoria resultado) {
    return new Builder(accion, resultado);
  }

  /** Constructor fluido para eventos de auditoría. */
  public static final class Builder {
    private final AccionAuditoria accion;
    private final ResultadoAuditoria resultado;
    private Long actorId;
    private String actorNombreUsuario;
    private String entidad;
    private String entidadId;
    private String direccionIp;
    private final Map<String, String> detalle = new LinkedHashMap<>();

    private Builder(AccionAuditoria accion, ResultadoAuditoria resultado) {
      this.accion = accion;
      this.resultado = resultado;
    }

    public Builder actor(Long id, String nombreUsuario) {
      this.actorId = id;
      this.actorNombreUsuario = nombreUsuario;
      return this;
    }

    public Builder entidad(String entidad, Object entidadId) {
      this.entidad = entidad;
      this.entidadId = entidadId == null ? null : entidadId.toString();
      return this;
    }

    public Builder ip(String direccionIp) {
      this.direccionIp = direccionIp;
      return this;
    }

    public Builder detalle(String clave, String valor) {
      this.detalle.put(clave, valor);
      return this;
    }

    public EventoAuditoria construir() {
      return new EventoAuditoria(
          accion, resultado, actorId, actorNombreUsuario, entidad, entidadId, direccionIp, detalle);
    }
  }
}
