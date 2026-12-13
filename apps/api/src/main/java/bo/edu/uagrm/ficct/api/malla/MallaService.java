package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.malla.DocumentoFuenteMalla.ArchivoValidado;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.AlcanceMalla;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Anulacion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.ConfiguracionDocumento;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.DetalleVersion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Documento;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Equivalencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaEquivalencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaMateria;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaRelacion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaVersionMalla;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaVigencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.ResumenVersion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.TipoRelacion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.LongConsumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Malla curricular versionada (Incremento 4, MOD-08; FEAT-ACAD-001; RF-20 parcial; CU-18 parcial,
 * CU-20 parcial).
 *
 * <p>Cada versión se registra completa con su fuente y es inmutable; los cambios se registran como
 * versión nueva. Validado el 2026-12-11 (DEC-F-023): las flechas son prerrequisitos estrictos, no
 * hay correquisitos ni reglas especiales de electivas, solo el Director marca la versión vigente de
 * cada plan y las equivalencias entre planes se registran con su resolución. El sistema no aplica
 * prerrequisitos ni equivalencias a estudiantes ni a la oferta, y no carga ninguna malla oficial.
 */
@Service
public class MallaService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_MALLA')";
  static final String ADMINISTRAR = "hasAuthority('PERM_ADMINISTRAR_MALLA')";

  /** Aclaración que acompaña cada malla consultada. */
  static final String AVISO =
      "Versión registrada por el personal con la fuente indicada; el registro no acredita que sea"
          + " la malla oficial vigente. Cada flecha es un prerrequisito: la materia de origen debe"
          + " estar aprobada para cursar la de destino. El sistema no aplica los prerrequisitos a"
          + " inscripciones ni a la oferta.";

  /** Documento fuente listo para enviarse; quien lo recibe debe cerrar el flujo. */
  public record ContenidoDocumento(Documento documento, String tipoContenido, InputStream flujo) {}

  private final MallaRepositorio repositorio;
  private final DocumentoFuenteMalla documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;
  private final AlcanceMalla alcance;

  MallaService(
      MallaRepositorio repositorio,
      DocumentoFuenteMalla documentos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj,
      @Value("${ficct.malla.carrera-codigo:}") String carreraCodigo,
      @Value("${ficct.malla.carrera-nombre:}") String carreraNombre,
      @Value("${ficct.malla.planes:}") List<String> planes) {
    String carrera = texto(carreraCodigo);
    this.alcance =
        carrera == null
            ? new AlcanceMalla(false, null, null, List.of())
            : new AlcanceMalla(
                true,
                carrera.toUpperCase(Locale.ROOT),
                texto(carreraNombre),
                planes.stream().map(MallaService::texto).filter(x -> x != null).toList());
    this.repositorio = repositorio;
    this.documentos = documentos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  /** Formatos y tamaño admitidos para el documento fuente, y si la carga está habilitada. */
  @PreAuthorize(ADMINISTRAR)
  public ConfiguracionDocumento configuracionDocumento() {
    return documentos.configuracion();
  }

  /** Carrera y planes admitidos al registrar una versión. */
  @PreAuthorize(CONSULTAR)
  public AlcanceMalla alcance() {
    return alcance;
  }

  private void exigirAlcance(NuevaVersionMalla s) {
    if (!alcance.restringido()) {
      return;
    }
    if (!alcance.carreraCodigo().equalsIgnoreCase(s.carreraCodigo().strip())) {
      throw ErrorOperacion.datosInvalidos(
          "CARRERA_NO_HABILITADA",
          "La malla solo admite la carrera " + alcance.carreraCodigo() + ".");
    }
    String plan = texto(s.planCodigo());
    if (plan == null || alcance.planes().stream().noneMatch(plan::equalsIgnoreCase)) {
      throw ErrorOperacion.datosInvalidos(
          "PLAN_NO_HABILITADO",
          "Indique uno de los planes admitidos: " + String.join(", ", alcance.planes()) + ".");
    }
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<ResumenVersion> versiones(String carreraCodigo, int pagina, int tamano) {
    String carrera = texto(carreraCodigo);
    return repositorio.versiones(
        carrera == null ? null : carrera.toUpperCase(Locale.ROOT), pagina, tamano);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleVersion detalle(long id) {
    ResumenVersion version =
        repositorio
            .version(id)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "MALLA_NO_ENCONTRADA", "No existe la versión de malla indicada."));
    return new DetalleVersion(
        version,
        repositorio.materias(id),
        repositorio.relaciones(id),
        repositorio.vigencias(version.carreraCodigo(), version.planCodigo()),
        AVISO);
  }

  private ResumenVersion buscar(long id) {
    return repositorio
        .version(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "MALLA_NO_ENCONTRADA", "No existe la versión de malla indicada."));
  }

  // ---------- vigencia (solo Director) ----------

  /**
   * Marca la versión como vigente de su plan. La versión vigente anterior del mismo plan deja de
   * serlo; los demás planes de la carrera no cambian (pueden convivir durante la migración).
   */
  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public DetalleVersion marcarVigente(
      long id, NuevaVigencia s, UsuarioAutenticado actor, String ip) {
    ResumenVersion version = buscar(id);
    if (version.planCodigo() == null) {
      throw ErrorOperacion.datosInvalidos(
          "PLAN_REQUERIDO",
          "La versión no indica su código de plan; registre una versión con el código del plan.");
    }
    repositorio.bloquearPlan(version.carreraCodigo(), version.planCodigo());
    if (repositorio
        .vigenteDe(version.carreraCodigo(), version.planCodigo())
        .filter(v -> v == id)
        .isPresent()) {
      throw ErrorOperacion.conflicto(
          "YA_VIGENTE", "La versión ya es la vigente del plan " + version.planCodigo() + ".");
    }
    registrarVigencia(version, id, s.motivo(), actor, ip);
    return detalle(id);
  }

  /** Deja el plan de esta versión sin versión vigente (p. ej., plan extinguido). */
  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public DetalleVersion retirarVigencia(
      long id, NuevaVigencia s, UsuarioAutenticado actor, String ip) {
    ResumenVersion version = buscar(id);
    if (version.planCodigo() != null) {
      repositorio.bloquearPlan(version.carreraCodigo(), version.planCodigo());
    }
    if (version.planCodigo() == null
        || repositorio
            .vigenteDe(version.carreraCodigo(), version.planCodigo())
            .filter(v -> v == id)
            .isEmpty()) {
      throw ErrorOperacion.conflicto("NO_ES_VIGENTE", "La versión no es la vigente de su plan.");
    }
    registrarVigencia(version, null, s.motivo(), actor, ip);
    return detalle(id);
  }

  private void registrarVigencia(
      ResumenVersion version, Long vigenteId, String motivo, UsuarioAutenticado actor, String ip) {
    repositorio.insertarVigencia(
        version.carreraCodigo(),
        version.planCodigo(),
        vigenteId,
        motivo.strip(),
        reloj.instant(),
        actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.MALLA_VIGENCIA_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("malla_version", version.id())
            .ip(ip)
            .detalle("plan", version.planCodigo())
            .detalle("vigente", String.valueOf(vigenteId != null))
            .construir());
  }

  // ---------- equivalencias entre planes (RF-20, CU-20) ----------

  /** Equivalencias (incluidas las anuladas) en que participa alguna materia de la versión. */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<Equivalencia> equivalencias(long versionId) {
    buscar(versionId);
    return repositorio.equivalencias(versionId);
  }

  /**
   * Registra una equivalencia directa entre materias de dos planes distintos de la misma carrera.
   * No se repite una equivalencia vigente entre las mismas materias.
   */
  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public Equivalencia registrarEquivalencia(
      NuevaEquivalencia s, UsuarioAutenticado actor, String ip) {
    MallaRepositorio.MateriaConCarrera origen = materia(s.materiaOrigenId());
    MallaRepositorio.MateriaConCarrera destino = materia(s.materiaDestinoId());
    if (!origen.carreraCodigo().equals(destino.carreraCodigo())) {
      throw ErrorOperacion.datosInvalidos(
          "CARRERA_DISTINTA", "Las dos materias deben pertenecer a planes de la misma carrera.");
    }
    String planOrigen = origen.materia().planCodigo();
    String planDestino = destino.materia().planCodigo();
    if (planOrigen == null || planDestino == null) {
      throw ErrorOperacion.datosInvalidos(
          "PLAN_REQUERIDO", "Las dos versiones de malla deben indicar su código de plan.");
    }
    if (planOrigen.equalsIgnoreCase(planDestino)) {
      throw ErrorOperacion.datosInvalidos(
          "MISMO_PLAN", "La equivalencia debe relacionar materias de planes distintos.");
    }
    repositorio.bloquearEquivalencia(s.materiaOrigenId(), s.materiaDestinoId());
    if (repositorio.existeEquivalenciaActiva(s.materiaOrigenId(), s.materiaDestinoId())) {
      throw ErrorOperacion.conflicto(
          "EQUIVALENCIA_DUPLICADA",
          "Ya está registrada la equivalencia "
              + origen.materia().sigla()
              + " → "
              + destino.materia().sigla()
              + ".");
    }
    long id =
        repositorio.insertarEquivalencia(
            s.materiaOrigenId(),
            s.materiaDestinoId(),
            s.resolucion().strip(),
            texto(s.observacion()),
            reloj.instant(),
            actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.MALLA_EQUIVALENCIA_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("malla_equivalencia", id)
            .ip(ip)
            .detalle("planOrigen", planOrigen)
            .detalle("planDestino", planDestino)
            .construir());
    return repositorio.equivalencia(id).orElseThrow();
  }

  /** Anula una equivalencia registrada por error. Se conserva con el motivo de la anulación. */
  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public Equivalencia anularEquivalencia(
      long id, Anulacion s, UsuarioAutenticado actor, String ip) {
    Equivalencia actual =
        repositorio
            .equivalencia(id)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "EQUIVALENCIA_NO_ENCONTRADA", "No existe la equivalencia indicada."));
    repositorio.bloquearEquivalencia(actual.origen().id(), actual.destino().id());
    if (repositorio.equivalencia(id).orElseThrow().anulacion() != null) {
      throw ErrorOperacion.conflicto("YA_ANULADA", "La equivalencia ya fue anulada.");
    }
    repositorio.insertarAnulacion(id, s.motivo().strip(), reloj.instant(), actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.MALLA_EQUIVALENCIA_ANULADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("malla_equivalencia", id)
            .ip(ip)
            .construir());
    return repositorio.equivalencia(id).orElseThrow();
  }

  private MallaRepositorio.MateriaConCarrera materia(long id) {
    return repositorio
        .materiaDePlan(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "MATERIA_NO_ENCONTRADA", "No existe la materia " + id + " en ninguna malla."));
  }

  /**
   * Registra una versión completa (materias y relaciones) de la malla de una carrera junto con su
   * documento fuente, en una sola transacción. No modifica versiones anteriores; la versión en la
   * que se basa solo queda referenciada.
   */
  @PreAuthorize(ADMINISTRAR)
  public DetalleVersion registrar(
      NuevaVersionMalla s, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    return registrar(s, documento, actor, ip, id -> {});
  }

  /** {@code alGuardar} recibe el id de la versión dentro de la misma transacción. */
  @PreAuthorize(ADMINISTRAR)
  public DetalleVersion registrar(
      NuevaVersionMalla s,
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip,
      LongConsumer alGuardar) {
    documentos.exigirCargaHabilitada();
    exigirAlcance(s);
    Map<String, NuevaMateria> materias = validarMaterias(s.materias(), s.cantidadSemestres());
    List<NuevaRelacion> relaciones = s.relaciones() == null ? List.of() : s.relaciones();
    validarRelaciones(relaciones, materias);
    if (s.basadaEnId() != null && !repositorio.existe(s.basadaEnId())) {
      throw ErrorOperacion.datosInvalidos(
          "BASE_INEXISTENTE", "La versión de malla en la que se basa no existe.");
    }

    String carrera = s.carreraCodigo().strip().toUpperCase(Locale.ROOT);
    ArchivoValidado archivo = null;
    try {
      try {
        archivo = documentos.validar(documento);
      } catch (ErrorOperacion e) {
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.MALLA_DOCUMENTO_RECHAZADO, ResultadoAuditoria.FALLO)
                .actor(actor.id(), actor.nombreUsuario())
                .ip(ip)
                .detalle("carrera", carrera)
                .detalle("motivo", e.codigo())
                .construir());
        throw e;
      }
      ArchivoValidado validado = archivo;
      return transaccion.execute(estado -> {
        DetalleVersion detalle = guardar(s, carrera, relaciones, validado, actor, ip);
        alGuardar.accept(detalle.version().id());
        return detalle;
      });
    } finally {
      documentos.descartar(archivo);
    }
  }

  private DetalleVersion guardar(
      NuevaVersionMalla s,
      String carrera,
      List<NuevaRelacion> relaciones,
      ArchivoValidado archivo,
      UsuarioAutenticado actor,
      String ip) {
    repositorio.bloquearCarrera(carrera);
    int numero = repositorio.siguienteNumero(carrera);
    Instant ahora = reloj.instant();
    long id =
        repositorio.insertarVersion(
            carrera,
            s.carreraNombre().strip(),
            texto(s.planCodigo()),
            numero,
            fuenteDesde(archivo.nombre()),
            s.vigenteDesde(),
            s.duracionAnios(),
            s.cantidadSemestres(),
            s.basadaEnId(),
            ahora,
            actor.id());

    Map<String, Long> ids = new HashMap<>();
    int orden = 1;
    for (NuevaMateria m : s.materias()) {
      long materiaId =
          repositorio.insertarMateria(
              id,
              orden++,
              m.sigla().strip(),
              m.nombre().strip(),
              m.semestre(),
              m.electiva(),
              texto(m.grupoElectivo()),
              texto(m.area()),
              texto(m.mencion()));
      ids.put(clave(m.sigla()), materiaId);
    }
    for (NuevaRelacion r : relaciones) {
      repositorio.insertarRelacion(
          id,
          TipoRelacion.PRERREQUISITO,
          ids.get(clave(r.origen())),
          ids.get(clave(r.destino())),
          texto(r.nota()));
    }

    String claveArchivo = documentos.guardar(archivo);
    repositorio.insertarDocumento(
        id,
        archivo.nombre(),
        archivo.formato().name(),
        archivo.formato().tipoContenido(),
        archivo.tamano(),
        archivo.sha256(),
        claveArchivo,
        ahora,
        actor.id());

    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.MALLA_VERSION_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("malla_version", id)
            .ip(ip)
            .detalle("carrera", carrera)
            .detalle("numero", String.valueOf(numero))
            .detalle("materias", String.valueOf(s.materias().size()))
            .detalle("relaciones", String.valueOf(relaciones.size()))
            .detalle("documentoFormato", archivo.formato().name())
            .detalle("documentoTamanoBytes", String.valueOf(archivo.tamano()))
            .construir());
    return detalle(id);
  }

  /** Abre el documento fuente de una versión para descargarlo. La descarga se audita. */
  @PreAuthorize(CONSULTAR)
  public ContenidoDocumento documento(long id, UsuarioAutenticado actor, String ip) {
    MallaRepositorio.DocumentoAlmacenado almacenado =
        repositorio
            .documento(id)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "DOCUMENTO_NO_ENCONTRADO",
                    "La versión de malla indicada no tiene documento fuente cargado."));
    InputStream flujo = documentos.abrir(almacenado.clave(), id);
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.MALLA_DOCUMENTO_DESCARGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("malla_version", id)
            .ip(ip)
            .construir());
    return new ContenidoDocumento(almacenado.documento(), almacenado.tipoContenido(), flujo);
  }

  /** Texto de fuente de las versiones con documento: identifica el archivo cargado. */
  private static String fuenteDesde(String nombreDocumento) {
    String fuente = "Documento fuente: " + nombreDocumento;
    return fuente.length() <= 500 ? fuente : fuente.substring(0, 500);
  }

  private static Map<String, NuevaMateria> validarMaterias(
      List<NuevaMateria> lista, int cantidadSemestres) {
    Map<String, NuevaMateria> porSigla = new HashMap<>();
    List<String> duplicadas = new ArrayList<>();
    List<String> fueraDeRango = new ArrayList<>();
    for (NuevaMateria m : lista) {
      if (m.semestre() != null && m.semestre() > cantidadSemestres) {
        fueraDeRango.add(m.sigla().strip());
      }
      if (m.semestre() == null && !m.electiva()) {
        throw ErrorOperacion.datosInvalidos(
            "SEMESTRE_REQUERIDO",
            "La materia " + m.sigla().strip() + " no es electiva y debe indicar su semestre.");
      }
      if (texto(m.grupoElectivo()) != null && !m.electiva()) {
        throw ErrorOperacion.datosInvalidos(
            "GRUPO_ELECTIVO_SIN_ELECTIVA",
            "Solo una materia electiva puede tener grupo electivo (" + m.sigla().strip() + ").");
      }
      if (porSigla.putIfAbsent(clave(m.sigla()), m) != null) {
        duplicadas.add(m.sigla().strip());
      }
    }
    if (!duplicadas.isEmpty()) {
      throw new ErrorOperacion(
          HttpStatus.BAD_REQUEST,
          "SIGLA_DUPLICADA",
          "Cada sigla debe aparecer una sola vez en la versión.",
          duplicadas);
    }
    if (!fueraDeRango.isEmpty()) {
      throw new ErrorOperacion(
          HttpStatus.BAD_REQUEST,
          "SEMESTRE_FUERA_DE_RANGO",
          "Estas materias están en un semestre mayor que la cantidad de semestres declarada ("
              + cantidadSemestres
              + ").",
          fueraDeRango);
    }
    return porSigla;
  }

  private static void validarRelaciones(
      List<NuevaRelacion> relaciones, Map<String, NuevaMateria> materias) {
    Set<String> vistas = new HashSet<>();
    for (NuevaRelacion r : relaciones) {
      String origen = clave(r.origen());
      String destino = clave(r.destino());
      List<String> faltantes = new ArrayList<>();
      if (!materias.containsKey(origen)) faltantes.add(r.origen().strip());
      if (!materias.containsKey(destino)) faltantes.add(r.destino().strip());
      if (!faltantes.isEmpty()) {
        throw new ErrorOperacion(
            HttpStatus.BAD_REQUEST,
            "RELACION_MATERIA_INEXISTENTE",
            "La relación menciona una sigla que no está en esta versión.",
            faltantes);
      }
      if (origen.equals(destino)) {
        throw ErrorOperacion.datosInvalidos(
            "RELACION_A_SI_MISMA", "Una materia no puede ser prerrequisito de sí misma.");
      }
      if (!vistas.add(origen + "→" + destino)) {
        throw ErrorOperacion.datosInvalidos(
            "RELACION_DUPLICADA",
            "La relación " + r.origen().strip() + " → " + r.destino().strip() + " está repetida.");
      }
    }
  }

  /** Clave de comparación de siglas: sin espacios exteriores y sin distinguir mayúsculas. */
  private static String clave(String sigla) {
    return sigla.strip().toUpperCase(Locale.ROOT);
  }

  private static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}
