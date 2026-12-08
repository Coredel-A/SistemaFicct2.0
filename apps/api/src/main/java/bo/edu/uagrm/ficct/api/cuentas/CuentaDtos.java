package bo.edu.uagrm.ficct.api.cuentas;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Contratos de la API de cuentas. No exponen la entidad ni el hash de la contraseña (ADR-004). */
public final class CuentaDtos {

  private CuentaDtos() {}

  /** Alta de cuenta por el Director. La contraseña inicial se comunica fuera del sistema. */
  public record SolicitudCrearCuenta(
      @NotBlank @Size(min = 3, max = 64) String nombreUsuario,
      @NotBlank @Size(max = 150) String nombreCompleto,
      @NotNull Perfil perfil,
      @NotBlank String contrasenaInicial) {

    @Override
    public String toString() {
      return "SolicitudCrearCuenta[nombreUsuario=" + nombreUsuario + ", perfil=" + perfil + "]";
    }
  }

  /** Vista de una cuenta para la administración. */
  public record CuentaResumen(
      long id,
      String nombreUsuario,
      String nombreCompleto,
      Perfil perfil,
      String perfilDescripcion,
      boolean activo,
      Instant creadoEn,
      Instant desactivadoEn) {

    static CuentaResumen de(Usuario u) {
      return new CuentaResumen(
          u.getId(),
          u.getNombreUsuario(),
          u.getNombreCompleto(),
          u.getPerfil(),
          u.getPerfil().descripcion(),
          u.isActivo(),
          u.getCreadoEn(),
          u.getDesactivadoEn());
    }
  }
}
