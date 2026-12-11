package bo.edu.uagrm.ficct.api.oferta;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.EstadoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteRepositorio;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.DetalleOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.DocumentoOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Grupo;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Modalidad;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.NuevaOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.NuevaSesion;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.NuevoGrupo;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.ResumenOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.TipoDocumentoOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaRepositorio.MallaBase;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.Contenido;
import bo.edu.uagrm.ficct.api.planificacion.EstadosPlan;
import bo.edu.uagrm.ficct.api.planificacion.EstadosPlan.Sujeto;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.CambioEstado;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.NuevoEstado;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Oferta académica por periodo (Incremento 4, MOD-06; FEAT-ACAD-001 etapa C; RF-17 y RF-18
 * parciales; CU-17 y CU-18 parciales).
 *
 * <p>Sin decisiones pendientes codificadas: el periodo es el identificador que indica la persona y
 * no se deduce de la fecha; los estados registran la respuesta recibida y no hay estado "publicada"
 * ni "oficial"; la capacidad no tiene tope y siempre lleva su origen; la oferta virtual no está
 * habilitada (DEC-F-010). Las advertencias de cruces y datos incompletos son consultivas.
 */
@Service
public class OfertaService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_OFERTA')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_OFERTA')";

  static final String AVISO =
      "Oferta registrada por el personal con la fuente indicada; el registro no la convierte en la"
          + " oferta oficial publicada. Las advertencias son informativas: el sistema no cambia"
          + " horarios, docentes, capacidades ni la apertura de grupos.";

  private final OfertaRepositorio repositorio;
  private final DocenteRepositorio docentes;
  private final RegistroAuditoria auditoria;
  private final EstadosPlan estados;
  private final DocumentosPlanificacion documentos;
  private final TransactionTemplate transaccion;
  private final Clock reloj;
  private final int freno;

  OfertaService(
      OfertaRepositorio repositorio,
      DocenteRepositorio docentes,
      RegistroAuditoria auditoria,
      EstadosPlan estados,
      DocumentosPlanificacion documentos,
      TransactionTemplate transaccion,
      Clock reloj,
      @Value("${ficct.oferta.capacidad-freno:100}") int freno) {
    this.freno = freno;
    this.repositorio = repositorio;
    this.docentes = docentes;
    this.auditoria = auditoria;
    this.estados = estados;
    this.documentos = documentos;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<Modalidad> modalidades() {
    return repositorio.modalidades();
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<ResumenOferta> listar(String carrera, String periodo, int pagina, int tamano) {
    return repositorio.listar(normalizar(carrera), normalizar(periodo), pagina, tamano);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleOferta detalle(long id) {
    ResumenOferta oferta = buscar(id);
    List<Grupo> grupos = repositorio.grupos(id);
    List<DocumentoOferta> documentosOferta = repositorio.documentos(id);
    boolean conAprobacion =
        documentosOferta.stream()
            .anyMatch(d -> d.tipo() == TipoDocumentoOferta.APROBACION_VICEDECANO);
    return new DetalleOferta(
        oferta,
        grupos,
        AdvertenciasOferta.de(grupos, freno, conAprobacion),
        estados.cambios(Sujeto.OFERTA, id),
        documentosOferta,
        AVISO);
  }

  private ResumenOferta buscar(long id) {
    return repositorio
        .oferta(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado("OFERTA_NO_ENCONTRADA", "No existe la oferta indicada."));
  }

  /**
   * Con el periodo en curso, una versión nueva es una corrección: solo el Director la registra y
   * debe indicar el oficio al CPD. Con el periodo cerrado no se registran versiones nuevas
   * (definición del 2026-12-11). Devuelve el código del oficio, o nulo si no es una corrección.
   */
  private String exigirCorreccionAutorizada(
      String carrera, String periodo, NuevaOferta s, UsuarioAutenticado actor) {
    EstadoPlan ultima = repositorio.estadoUltima(carrera, periodo).orElse(null);
    if (ultima == EstadoPlan.CERRADO) {
      throw ErrorOperacion.conflicto(
          "PERIODO_CERRADO", "La oferta del periodo " + periodo + " está cerrada.");
    }
    if (ultima != EstadoPlan.EN_CURSO) {
      return null;
    }
    if (!MatrizPermisos.tienePermiso(actor.perfil(), Permiso.CORREGIR_OFERTA_EN_CURSO)) {
      throw new ErrorOperacion(
          HttpStatus.FORBIDDEN,
          "CORRECCION_SOLO_DIRECTOR",
          "La oferta del periodo está en curso: solo el Director registra una corrección.");
    }
    String oficio = texto(s.oficioCorreccion());
    if (oficio == null) {
      throw ErrorOperacion.datosInvalidos(
          "OFICIO_CPD_REQUERIDO",
          "Indique el código del oficio al CPD que autoriza corregir la oferta en curso.");
    }
    return oficio;
  }

  /** Envía la oferta a aprobación o registra la respuesta de las autoridades. */
  @PreAuthorize(REGISTRAR)
  public DetalleOferta cambiarEstado(
      long id, NuevoEstado s, MultipartFile respuesta, UsuarioAutenticado actor, String ip) {
    buscar(id);
    estados.cambiar(Sujeto.OFERTA, id, s, respuesta, actor, ip, () -> {});
    return detalle(id);
  }

  /** Adjunta el cronograma o la autorización. Los anteriores se conservan. */
  @PreAuthorize(REGISTRAR)
  public DetalleOferta agregarDocumento(
      long id,
      TipoDocumentoOferta tipo,
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip) {
    buscar(id);
    ArchivoValidado archivo =
        documentos.validar(documento, "Adjunte el documento en PDF.", actor, ip);
    try {
      transaccion.executeWithoutResult(tx -> {
        long documentoId = documentos.guardar(archivo, reloj.instant(), actor.id());
        repositorio.insertarDocumento(id, tipo, documentoId);
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.OFERTA_DOCUMENTO_AGREGADO, ResultadoAuditoria.EXITO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("oferta_version", id)
                .ip(ip)
                .detalle("tipo", tipo.name())
                .detalle("documentoId", String.valueOf(documentoId))
                .construir());
      });
    } finally {
      documentos.descartar(archivo);
    }
    return detalle(id);
  }

  /** Abre un cronograma, autorización o respuesta de la oferta. */
  @PreAuthorize(CONSULTAR)
  public Contenido documento(long id, long documentoId, UsuarioAutenticado actor, String ip) {
    boolean suyo =
        repositorio.documentos(id).stream()
                .map(DocumentoOferta::documento)
                .anyMatch(d -> d.id() == documentoId)
            || estados.cambios(Sujeto.OFERTA, id).stream()
                .map(CambioEstado::documento)
                .anyMatch(d -> d != null && d.id() == documentoId);
    if (!suyo) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    return documentos.abrir(documentoId, "oferta_version", id, actor, ip);
  }

  /**
   * Registra una versión completa de la oferta de un periodo. No modifica ofertas anteriores; la
   * oferta en la que se basa solo queda referenciada.
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public DetalleOferta registrar(NuevaOferta s, UsuarioAutenticado actor, String ip) {
    MallaBase malla =
        repositorio
            .malla(s.mallaVersionId())
            .orElseThrow(() ->
                ErrorOperacion.datosInvalidos(
                    "MALLA_INEXISTENTE", "La versión de malla indicada no existe."));
    if (s.basadaEnId() != null) {
      OfertaRepositorio.OfertaBase base =
          repositorio
              .ofertaBase(s.basadaEnId())
              .orElseThrow(() ->
                  ErrorOperacion.datosInvalidos(
                      "BASE_INEXISTENTE", "La oferta en la que se basa no existe."));
      if (!base.carreraCodigo().equals(malla.carreraCodigo())) {
        throw ErrorOperacion.datosInvalidos(
            "BASE_DE_OTRA_CARRERA", "La oferta en la que se basa es de otra carrera.");
      }
    }
    validarGrupos(s.grupos(), malla);

    String periodo = normalizar(s.periodo());
    repositorio.bloquear(malla.carreraCodigo(), periodo);
    String oficio = exigirCorreccionAutorizada(malla.carreraCodigo(), periodo, s, actor);
    int numero = repositorio.siguienteNumero(malla.carreraCodigo(), periodo);
    Instant ahora = reloj.instant();
    long id =
        repositorio.insertarOferta(
            malla.carreraCodigo(),
            periodo,
            numero,
            s.mallaVersionId(),
            s.basadaEnId(),
            s.fuente().strip(),
            oficio,
            ahora,
            actor.id());
    int orden = 1;
    int sesiones = 0;
    for (NuevoGrupo g : s.grupos()) {
      long grupoId =
          repositorio.insertarGrupo(
              id,
              s.mallaVersionId(),
              malla.materiasPorSigla().get(clave(g.materiaSigla())),
              orden++,
              g.codigo().strip(),
              clave(g.modalidad()),
              g.capacidad(),
              texto(g.capacidadOrigen()),
              g.docenteId());
      if (g.compartido() != null) {
        repositorio.insertarCompartido(grupoId, g.compartido());
      }
      for (NuevaSesion ses : sesionesDe(g)) {
        repositorio.insertarSesion(id, grupoId, ses.dia(), ses.horaInicio(), ses.horaFin());
        sesiones++;
      }
    }
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.OFERTA_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("oferta_version", id)
            .ip(ip)
            .detalle("carrera", malla.carreraCodigo())
            .detalle("periodo", periodo)
            .detalle("numero", String.valueOf(numero))
            .detalle("grupos", String.valueOf(s.grupos().size()))
            .detalle("sesiones", String.valueOf(sesiones))
            .construir());
    return detalle(id);
  }

  private void validarGrupos(List<NuevoGrupo> grupos, MallaBase malla) {
    Map<String, Modalidad> modalidades =
        repositorio.modalidades().stream()
            .collect(Collectors.toMap(Modalidad::codigo, Function.identity()));
    Set<String> fueraDeMalla = new LinkedHashSet<>();
    Set<String> duplicados = new LinkedHashSet<>();
    Set<String> horariosInvalidos = new LinkedHashSet<>();
    Set<String> claves = new HashSet<>();
    for (NuevoGrupo g : grupos) {
      String sigla = g.materiaSigla().strip();
      String nombre = sigla + " grupo " + g.codigo().strip();
      if (!malla.materiasPorSigla().containsKey(clave(sigla))) {
        fueraDeMalla.add(sigla);
      }
      if (!claves.add(clave(sigla) + "|" + clave(g.codigo()))) {
        duplicados.add(nombre);
      }
      Modalidad modalidad = modalidades.get(clave(g.modalidad()));
      if (modalidad == null) {
        throw ErrorOperacion.datosInvalidos(
            "MODALIDAD_INEXISTENTE", "La modalidad " + g.modalidad().strip() + " no existe.");
      }
      if (!modalidad.habilitada()) {
        throw ErrorOperacion.datosInvalidos(
            "MODALIDAD_NO_HABILITADA",
            "La modalidad "
                + modalidad.nombre()
                + " no está habilitada: su alcance está pendiente de decisión (DEC-F-010).");
      }
      if (g.capacidad() != null && texto(g.capacidadOrigen()) == null) {
        throw ErrorOperacion.datosInvalidos(
            "CAPACIDAD_SIN_ORIGEN",
            "Indique el origen de la capacidad de " + nombre + " (DEC-F-004).");
      }
      for (NuevaSesion ses : sesionesDe(g)) {
        if (!ses.horaFin().isAfter(ses.horaInicio())) {
          horariosInvalidos.add(nombre);
        }
      }
    }
    exigirVacio(
        fueraDeMalla,
        "MATERIA_NO_EN_MALLA",
        "Estas materias no pertenecen a la versión de malla elegida.");
    exigirVacio(
        duplicados, "GRUPO_DUPLICADO", "Cada grupo debe aparecer una sola vez por materia.");
    exigirVacio(
        horariosInvalidos,
        "HORARIO_INVALIDO",
        "La hora de fin de cada sesión debe ser posterior a la de inicio.");
    validarDocentes(grupos);
  }

  /** Solo se asignan docentes que el directorio registra como activos al momento de registrar. */
  private void validarDocentes(List<NuevoGrupo> grupos) {
    Set<Long> ids =
        grupos.stream()
            .map(NuevoGrupo::docenteId)
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(LinkedHashSet::new));
    Map<Long, EstadoDocente> estados = docentes.estados(ids);
    List<String> inexistentes = new ArrayList<>();
    List<String> inactivos = new ArrayList<>();
    for (Long id : ids) {
      EstadoDocente estado = estados.get(id);
      if (estado == null) inexistentes.add("Docente " + id);
      else if (estado != EstadoDocente.ACTIVO) inactivos.add("Docente " + id);
    }
    exigirVacio(inexistentes, "DOCENTE_INEXISTENTE", "Estos docentes no existen en el directorio.");
    exigirVacio(
        inactivos, "DOCENTE_NO_ACTIVO", "Estos docentes no figuran como activos en el directorio.");
  }

  private static List<NuevaSesion> sesionesDe(NuevoGrupo g) {
    return g.sesiones() == null ? List.of() : g.sesiones();
  }

  private static void exigirVacio(Collection<String> valores, String codigo, String msg) {
    if (!valores.isEmpty()) {
      throw new ErrorOperacion(HttpStatus.BAD_REQUEST, codigo, msg, List.copyOf(valores));
    }
  }

  private static String clave(String valor) {
    return valor.strip().toUpperCase(Locale.ROOT);
  }

  private static String normalizar(String valor) {
    String t = texto(valor);
    return t == null ? null : t.toUpperCase(Locale.ROOT);
  }

  private static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}
