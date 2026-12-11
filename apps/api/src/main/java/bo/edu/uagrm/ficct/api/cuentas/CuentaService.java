package bo.edu.uagrm.ficct.api.cuentas;

import static bo.edu.uagrm.ficct.api.cuentas.CuentaException.Tipo.CONFLICTO;
import static bo.edu.uagrm.ficct.api.cuentas.CuentaException.Tipo.DATOS_INVALIDOS;
import static bo.edu.uagrm.ficct.api.cuentas.CuentaException.Tipo.NO_ENCONTRADA;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.cuentas.CuentaDtos.CuentaResumen;
import bo.edu.uagrm.ficct.api.cuentas.CuentaDtos.SolicitudCrearCuenta;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import java.time.Clock;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Alta, consulta y desactivación de cuentas por el Director (RF-02, CU-02).
 *
 * <p>La autorización se comprueba aquí además de en las reglas de URL. Cada cambio se audita en la
 * misma transacción. No existe autorregistro ni borrado de cuentas.
 */
@Service
public class CuentaService {

  private static final String ADMINISTRAR = "hasAuthority('PERM_ADMINISTRAR_CUENTAS')";

  private final UsuarioRepository usuarios;
  private final PasswordEncoder codificador;
  private final PoliticaContrasena politica;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;

  public CuentaService(
      UsuarioRepository usuarios,
      PasswordEncoder codificador,
      PoliticaContrasena politica,
      RegistroAuditoria auditoria,
      Clock reloj) {
    this.usuarios = usuarios;
    this.codificador = codificador;
    this.politica = politica;
    this.auditoria = auditoria;
    this.reloj = reloj;
  }

  @PreAuthorize(ADMINISTRAR)
  @Transactional(readOnly = true)
  public Pagina<CuentaResumen> listar(int pagina, int tamano) {
    Pagina.validar(pagina, tamano);
    Page<Usuario> resultado =
        usuarios.findAllByOrderByNombreUsuarioAsc(PageRequest.of(pagina, tamano));
    return new Pagina<>(
        resultado.map(CuentaResumen::de).getContent(),
        pagina,
        tamano,
        resultado.getTotalElements());
  }

  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public CuentaResumen crear(
      SolicitudCrearCuenta solicitud, UsuarioAutenticado actor, String direccionIp) {
    if (!MatrizPermisos.perfilesAsignablesPorDirector().contains(solicitud.perfil())) {
      throw new CuentaException(
          DATOS_INVALIDOS,
          "PERFIL_NO_ASIGNABLE",
          "Solo se pueden crear cuentas de Coordinación Académica o Secretaría/Auxiliar. "
              + "La cuenta Director se crea con el procedimiento de arranque.");
    }
    String nombreUsuario = NombreUsuario.normalizar(solicitud.nombreUsuario());
    if (!NombreUsuario.esValido(nombreUsuario)) {
      throw new CuentaException(
          DATOS_INVALIDOS,
          "NOMBRE_USUARIO_INVALIDO",
          "El nombre de usuario debe tener entre 3 y 64 caracteres: letras minúsculas sin acentos,"
              + " números, punto, guion o guion bajo.");
    }
    List<String> incumplimientos =
        politica.incumplimientos(solicitud.contrasenaInicial(), nombreUsuario);
    if (!incumplimientos.isEmpty()) {
      throw new CuentaException(
          DATOS_INVALIDOS,
          "CONTRASENA_NO_VALIDA",
          "La contraseña inicial no cumple la política.",
          incumplimientos);
    }
    if (usuarios.existsByNombreUsuario(nombreUsuario)) {
      throw new CuentaException(
          CONFLICTO, "NOMBRE_USUARIO_EN_USO", "Ya existe una cuenta con ese nombre de usuario.");
    }

    Usuario usuario =
        usuarios.save(
            Usuario.nuevo(
                nombreUsuario,
                solicitud.nombreCompleto().strip(),
                solicitud.perfil(),
                codificador.encode(solicitud.contrasenaInicial()),
                reloj.instant(),
                actor.id()));

    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.CUENTA_CREADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("usuario", usuario.getId())
            .ip(direccionIp)
            .detalle("nombreUsuario", usuario.getNombreUsuario())
            .detalle("perfil", usuario.getPerfil().name())
            .construir());
    return CuentaResumen.de(usuario);
  }

  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public CuentaResumen desactivar(long id, UsuarioAutenticado actor, String direccionIp) {
    Usuario usuario =
        usuarios
            .findById(id)
            .orElseThrow(() ->
                new CuentaException(NO_ENCONTRADA, "CUENTA_NO_ENCONTRADA", "No existe la cuenta."));
    if (usuario.getId() == actor.id()) {
      throw new CuentaException(
          CONFLICTO, "AUTODESACTIVACION", "No puede desactivar su propia cuenta.");
    }
    if (usuario.getPerfil() == Perfil.DIRECTOR) {
      throw new CuentaException(
          CONFLICTO,
          "CUENTA_DIRECTOR",
          "Las cuentas Director no se desactivan desde la administración de cuentas.");
    }
    if (!usuario.isActivo()) {
      throw new CuentaException(CONFLICTO, "CUENTA_YA_INACTIVA", "La cuenta ya está desactivada.");
    }

    usuario.desactivar(reloj.instant(), actor.id());
    usuarios.save(usuario);

    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.CUENTA_DESACTIVADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("usuario", usuario.getId())
            .ip(direccionIp)
            .detalle("nombreUsuario", usuario.getNombreUsuario())
            .detalle("perfil", usuario.getPerfil().name())
            .construir());
    return CuentaResumen.de(usuario);
  }
}
