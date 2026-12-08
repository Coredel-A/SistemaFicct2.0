package bo.edu.uagrm.ficct.api.cuentas;

import static bo.edu.uagrm.ficct.api.cuentas.CuentaException.Tipo.CONFLICTO;
import static bo.edu.uagrm.ficct.api.cuentas.CuentaException.Tipo.DATOS_INVALIDOS;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.time.Clock;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea la primera cuenta Director (DEC-T-004). De un solo uso: se rechaza si ya existe alguna
 * cuenta Director. No hay contraseña predeterminada: la proporciona quien ejecuta el procedimiento.
 */
@Service
public class ArranqueDirectorService {

  /** Clave arbitraria del bloqueo consultivo que serializa ejecuciones simultáneas. */
  private static final long BLOQUEO_ARRANQUE = 4_210_001L;

  private final UsuarioRepository usuarios;
  private final PasswordEncoder codificador;
  private final PoliticaContrasena politica;
  private final RegistroAuditoria auditoria;
  private final JdbcTemplate jdbc;
  private final Clock reloj;

  public ArranqueDirectorService(
      UsuarioRepository usuarios,
      PasswordEncoder codificador,
      PoliticaContrasena politica,
      RegistroAuditoria auditoria,
      JdbcTemplate jdbc,
      Clock reloj) {
    this.usuarios = usuarios;
    this.codificador = codificador;
    this.politica = politica;
    this.auditoria = auditoria;
    this.jdbc = jdbc;
    this.reloj = reloj;
  }

  @Transactional
  public long crearPrimerDirector(String nombreUsuario, String nombreCompleto, String contrasena) {
    jdbc.queryForObject("SELECT pg_advisory_xact_lock(?)::text", String.class, BLOQUEO_ARRANQUE);

    if (usuarios.existsByPerfil(Perfil.DIRECTOR)) {
      throw new CuentaException(
          CONFLICTO,
          "DIRECTOR_YA_EXISTE",
          "Ya existe una cuenta Director: el procedimiento de arranque es de un solo uso.");
    }
    String normalizado = NombreUsuario.normalizar(nombreUsuario);
    if (!NombreUsuario.esValido(normalizado)) {
      throw new CuentaException(
          DATOS_INVALIDOS,
          "NOMBRE_USUARIO_INVALIDO",
          "Nombre de usuario no válido: 3 a 64 caracteres [a-z0-9._-].");
    }
    if (nombreCompleto == null || nombreCompleto.isBlank() || nombreCompleto.length() > 150) {
      throw new CuentaException(
          DATOS_INVALIDOS, "NOMBRE_COMPLETO_INVALIDO", "Indique un nombre completo (máx. 150).");
    }
    List<String> incumplimientos = politica.incumplimientos(contrasena, normalizado);
    if (!incumplimientos.isEmpty()) {
      throw new CuentaException(
          DATOS_INVALIDOS,
          "CONTRASENA_NO_VALIDA",
          "La contraseña no cumple la política.",
          incumplimientos);
    }
    if (usuarios.existsByNombreUsuario(normalizado)) {
      throw new CuentaException(
          CONFLICTO, "NOMBRE_USUARIO_EN_USO", "Ya existe una cuenta con ese nombre de usuario.");
    }

    Usuario director =
        usuarios.save(
            Usuario.nuevo(
                normalizado,
                nombreCompleto.strip(),
                Perfil.DIRECTOR,
                codificador.encode(contrasena),
                reloj.instant(),
                null));

    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.ARRANQUE_DIRECTOR, ResultadoAuditoria.EXITO)
            .entidad("usuario", director.getId())
            .detalle("nombreUsuario", director.getNombreUsuario())
            .detalle("procedimiento", "arranque-director")
            .construir());
    return director.getId();
  }
}
