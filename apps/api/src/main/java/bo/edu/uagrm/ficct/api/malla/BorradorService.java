package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.Borrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.CambioBorrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.Contenido;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.MateriaBorrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.NuevoBorrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.Prerrequisito;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.ResumenBorrador;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.DetalleVersion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaMateria;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaRelacion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaVersionMalla;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Borradores de la malla (CU-18): el Director planifica por partes y, cuando el plan está aprobado
 * fuera del sistema, lo registra como versión con su documento. Guardar un borrador incompleto es
 * válido; las reglas de la malla se comprueban al registrar.
 */
@Service
@PreAuthorize(MallaService.ADMINISTRAR)
public class BorradorService {

  private final BorradorRepositorio borradores;
  private final MallaRepositorio mallas;
  private final MallaService versiones;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;

  BorradorService(
      BorradorRepositorio borradores,
      MallaRepositorio mallas,
      MallaService versiones,
      RegistroAuditoria auditoria,
      Clock reloj) {
    this.borradores = borradores;
    this.mallas = mallas;
    this.versiones = versiones;
    this.auditoria = auditoria;
    this.reloj = reloj;
  }

  public List<ResumenBorrador> listar() {
    return borradores.abiertos().stream().map(Borrador::resumen).toList();
  }

  public Borrador detalle(long id) {
    return borradores
        .abierto(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "BORRADOR_NO_ENCONTRADO",
                "No existe el borrador, o ya se registró o se descartó."));
  }

  @Transactional
  public Borrador crear(NuevoBorrador s, UsuarioAutenticado actor, String ip) {
    if (s.basadaEnId() != null && !mallas.existe(s.basadaEnId())) {
      throw ErrorOperacion.datosInvalidos(
          "BASE_INEXISTENTE", "La versión de malla en la que se basa no existe.");
    }
    exigirClaves(s.contenido());
    long id = borradores.insertar(s.contenido(), s.basadaEnId(), reloj.instant(), actor.id());
    auditar(AccionAuditoria.MALLA_BORRADOR_CREADO, id, actor, ip);
    return detalle(id);
  }

  @Transactional
  public Borrador guardar(long id, CambioBorrador s, UsuarioAutenticado actor) {
    exigirClaves(s.contenido());
    if (!borradores.actualizar(id, s.version(), s.contenido(), reloj.instant(), actor.id())) {
      detalle(id);
      throw cambiado();
    }
    return detalle(id);
  }

  @Transactional
  public void descartar(long id, UsuarioAutenticado actor, String ip) {
    detalle(id);
    borradores.descartar(id, reloj.instant());
    auditar(AccionAuditoria.MALLA_BORRADOR_DESCARTADO, id, actor, ip);
  }

  /** Registra el borrador como versión inmutable con su documento fuente. */
  public DetalleVersion registrar(
      long id, int version, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    Borrador b = detalle(id);
    if (b.resumen().version() != version) {
      throw cambiado();
    }
    return versiones.registrar(
        comoVersion(b),
        documento,
        actor,
        ip,
        // En la misma transacción: si alguien lo cambió mientras tanto, no se registra nada.
        versionId -> {
          if (!borradores.registrada(id, version, versionId)) {
            throw cambiado();
          }
        });
  }

  private static NuevaVersionMalla comoVersion(Borrador b) {
    Contenido c = b.contenido();
    exigirCompleto(c);
    Map<String, String> siglas = new HashMap<>();
    c.materias().forEach(m -> siglas.put(m.clave(), m.sigla().strip()));
    List<NuevaRelacion> relaciones = new ArrayList<>();
    for (MateriaBorrador m : c.materias()) {
      for (Prerrequisito p : m.prerrequisitos()) {
        relaciones.add(new NuevaRelacion(siglas.get(p.clave()), m.sigla().strip(), p.nota()));
      }
    }
    return new NuevaVersionMalla(
        c.carreraCodigo(),
        c.carreraNombre(),
        c.planCodigo(),
        c.vigenteDesde(),
        c.duracionAnios(),
        c.cantidadSemestres(),
        b.resumen().basadaEnId(),
        c.materias().stream()
            .map(m ->
                new NuevaMateria(
                    m.sigla(),
                    m.nombre(),
                    m.semestre(),
                    m.electiva(),
                    m.grupoElectivo(),
                    m.area(),
                    m.mencion()))
            .toList(),
        relaciones);
  }

  /** Lo que un borrador puede omitir y una versión no. */
  private static void exigirCompleto(Contenido c) {
    List<String> faltas = new ArrayList<>();
    if (vacio(c.carreraCodigo()) || vacio(c.carreraNombre())) {
      faltas.add("Falta la carrera.");
    }
    if (c.duracionAnios() == null) {
      faltas.add("Falta la duración en años.");
    }
    if (c.cantidadSemestres() == null) {
      faltas.add("Falta la cantidad de semestres.");
    }
    if (c.materias().isEmpty()) {
      faltas.add("Agregue al menos una materia.");
    }
    contar(faltas, c, m -> vacio(m.sigla()), "sin sigla");
    contar(faltas, c, m -> vacio(m.nombre()), "sin nombre");
    contar(faltas, c, MateriaBorrador::porComprobar, "por comprobar");
    if (!faltas.isEmpty()) {
      throw new ErrorOperacion(
          HttpStatus.BAD_REQUEST,
          "BORRADOR_INCOMPLETO",
          "Complete el borrador antes de registrarlo.",
          faltas);
    }
  }

  private static void contar(
      List<String> faltas, Contenido c, Predicate<MateriaBorrador> falta, String texto) {
    long n = c.materias().stream().filter(falta).count();
    if (n > 0) {
      faltas.add("Hay " + n + (n == 1 ? " materia " : " materias ") + texto + ".");
    }
  }

  /** Cada clave es única y los prerrequisitos apuntan a otra materia del borrador, sin repetir. */
  private static void exigirClaves(Contenido c) {
    Set<String> claves = new HashSet<>();
    boolean validas = c.materias().stream().allMatch(m -> claves.add(m.clave()));
    for (MateriaBorrador m : c.materias()) {
      Set<String> previos = new HashSet<>(Set.of(m.clave()));
      validas =
          validas
              && m.prerrequisitos().stream()
                  .allMatch(p -> claves.contains(p.clave()) && previos.add(p.clave()));
    }
    if (!validas) {
      throw ErrorOperacion.datosInvalidos(
          "BORRADOR_NO_VALIDO", "Las materias o sus prerrequisitos no son coherentes entre sí.");
    }
  }

  private static ErrorOperacion cambiado() {
    return ErrorOperacion.conflicto(
        "BORRADOR_CAMBIADO",
        "El borrador cambió en otra ventana o sesión. Vuelva a abrirlo para ver lo último.");
  }

  private static boolean vacio(String s) {
    return s == null || s.isBlank();
  }

  private void auditar(AccionAuditoria accion, long id, UsuarioAutenticado actor, String ip) {
    auditoria.registrar(
        EventoAuditoria.de(accion, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("malla_borrador", id)
            .ip(ip)
            .construir());
  }
}
