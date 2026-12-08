package bo.edu.uagrm.ficct.api.autenticacion;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.Set;

/** Contratos de inicio de sesión y consulta de sesión. */
public final class SesionDtos {

  private SesionDtos() {}

  /** Credenciales de inicio de sesión. {@link #toString()} no incluye la contraseña. */
  public record SolicitudInicioSesion(@NotBlank String nombreUsuario, @NotBlank String contrasena) {
    @Override
    public String toString() {
      return "SolicitudInicioSesion[nombreUsuario=" + nombreUsuario + "]";
    }
  }

  /**
   * Sesión vigente. Los permisos permiten a la interfaz ocultar acciones, pero la autorización se
   * aplica siempre en el backend.
   */
  public record SesionVigente(
      long id,
      String nombreUsuario,
      String nombreCompleto,
      Perfil perfil,
      String perfilDescripcion,
      Set<Permiso> permisos,
      long inactividadMaximaSegundos,
      Instant expiraComoMaximoEn) {}
}
