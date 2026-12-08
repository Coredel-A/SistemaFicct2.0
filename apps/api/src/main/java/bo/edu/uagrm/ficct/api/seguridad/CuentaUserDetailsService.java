package bo.edu.uagrm.ficct.api.seguridad;

import bo.edu.uagrm.ficct.api.cuentas.NombreUsuario;
import bo.edu.uagrm.ficct.api.cuentas.UsuarioRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Carga cuentas internas para autenticar. Las cuentas desactivadas no pueden iniciar sesión. */
@Service
public class CuentaUserDetailsService implements UserDetailsService {

  private final UsuarioRepository usuarios;

  public CuentaUserDetailsService(UsuarioRepository usuarios) {
    this.usuarios = usuarios;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String nombreUsuario) {
    return usuarios
        .findByNombreUsuario(NombreUsuario.normalizar(nombreUsuario))
        .map(u ->
            new UsuarioAutenticado(
                u.getId(),
                u.getNombreUsuario(),
                u.getNombreCompleto(),
                u.getPerfil(),
                u.isActivo(),
                u.getHashContrasena()))
        .orElseThrow(() -> new UsernameNotFoundException("Cuenta no encontrada"));
  }
}
