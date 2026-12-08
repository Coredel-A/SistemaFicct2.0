package bo.edu.uagrm.ficct.api.seguridad;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Principal guardado en la sesión. El hash de la contraseña se borra tras autenticar ({@link
 * #eraseCredentials()}), por lo que la sesión no conserva secretos.
 */
public final class UsuarioAutenticado implements UserDetails, CredentialsContainer {

  @Serial private static final long serialVersionUID = 1L;

  private final long id;
  private final String nombreUsuario;
  private final String nombreCompleto;
  private final Perfil perfil;
  private final boolean activo;
  private String hashContrasena;

  public UsuarioAutenticado(
      long id,
      String nombreUsuario,
      String nombreCompleto,
      Perfil perfil,
      boolean activo,
      String hashContrasena) {
    this.id = id;
    this.nombreUsuario = nombreUsuario;
    this.nombreCompleto = nombreCompleto;
    this.perfil = perfil;
    this.activo = activo;
    this.hashContrasena = hashContrasena;
  }

  public long id() {
    return id;
  }

  public String nombreUsuario() {
    return nombreUsuario;
  }

  public String nombreCompleto() {
    return nombreCompleto;
  }

  public Perfil perfil() {
    return perfil;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    List<GrantedAuthority> autoridades = new ArrayList<>();
    autoridades.add(new SimpleGrantedAuthority(perfil.rol()));
    MatrizPermisos.permisosDe(perfil)
        .forEach(p -> autoridades.add(new SimpleGrantedAuthority(p.autoridad())));
    return autoridades;
  }

  @Override
  public String getPassword() {
    return hashContrasena;
  }

  @Override
  public String getUsername() {
    return nombreUsuario;
  }

  @Override
  public boolean isEnabled() {
    return activo;
  }

  @Override
  public void eraseCredentials() {
    hashContrasena = null;
  }

  @Override
  public String toString() {
    return "UsuarioAutenticado[id=" + id + ", perfil=" + perfil + "]";
  }
}
