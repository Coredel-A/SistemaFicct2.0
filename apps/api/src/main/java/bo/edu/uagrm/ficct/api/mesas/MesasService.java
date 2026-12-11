package bo.edu.uagrm.ficct.api.mesas;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.EstadoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteRepositorio;
import bo.edu.uagrm.ficct.api.mesas.DocumentoAutorizacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ConfiguracionDocumento;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.DetalleMesaCurso;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.DetalleVersion;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.Documento;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.NuevaSesion;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.NuevaVersion;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.NuevoOficio;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.NuevoRegistro;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ResumenMesaCurso;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ResumenVersion;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.TipoMesaCurso;
import bo.edu.uagrm.ficct.api.mesas.MesasRepositorio.MallaBase;
import bo.edu.uagrm.ficct.api.mesas.MesasRepositorio.UltimaVersion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.Contenido;
import bo.edu.uagrm.ficct.api.planificacion.EstadosPlan;
import bo.edu.uagrm.ficct.api.planificacion.EstadosPlan.Sujeto;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.NuevoEstado;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Mesa examinadora, mesa extraordinaria y curso de verano (Incremento 4, MOD-07; FEAT-ACAD-001
 * etapa D; RF-19 y CU-19 parciales; DEC-F-017 provisional). Los tres flujos se registran por
 * separado con el mismo formato de sesiones; la mesa extraordinaria exige el documento que la
 * autoriza. Cada versión es un plan que se envía a aprobación y se acepta, observa o rechaza; quien
 * no elabora planes (Secretaría/Auxiliar) solo ve los aceptados.
 *
 * <p>Sin decisiones pendientes codificadas: no hay publicación, envío ni correlativo; "a quién se
 * dirige" se muestra sin verificar elegibilidad; no se inscribe a nadie (la inscripción es en CPD);
 * los docentes se eligen explícitamente del directorio y no se copian de la oferta. Cada cambio es
 * una versión nueva: el historial no se borra.
 */
@Service
public class MesasService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_MESAS_Y_CURSOS')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_MESAS_Y_CURSOS')";

  static final String AVISO =
      "Plan para revisión humana. No es un comunicado oficial: el sistema no lo publica ni lo"
          + " envía y no determina quién puede inscribirse. La inscripción se realiza en CPD.";

  /** Documento de autorización listo para enviarse; quien lo recibe debe cerrar el flujo. */
  public record ContenidoDocumento(Documento documento, String tipoContenido, InputStream flujo) {}

  private final MesasRepositorio repositorio;
  private final DocenteRepositorio docentes;
  private final DocumentoAutorizacion documentos;
  private final EstadosPlan estados;
  private final DocumentosPlanificacion respuestas;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  MesasService(
      MesasRepositorio repositorio,
      DocenteRepositorio docentes,
      DocumentoAutorizacion documentos,
      EstadosPlan estados,
      DocumentosPlanificacion respuestas,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.repositorio = repositorio;
    this.docentes = docentes;
    this.documentos = documentos;
    this.estados = estados;
    this.respuestas = respuestas;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  @PreAuthorize(CONSULTAR)
  public ConfiguracionDocumento configuracionDocumento() {
    return documentos.configuracion();
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<ResumenMesaCurso> listar(
      TipoMesaCurso tipo,
      String carrera,
      String periodo,
      int pagina,
      int tamano,
      UsuarioAutenticado actor) {
    return repositorio.listar(
        tipo, normalizar(carrera), normalizar(periodo), soloAceptadas(actor), pagina, tamano);
  }

  /** Quien no elabora planes solo ve los aceptados. */
  private static boolean soloAceptadas(UsuarioAutenticado actor) {
    return !MatrizPermisos.tienePermiso(actor.perfil(), Permiso.REGISTRAR_MESAS_Y_CURSOS);
  }

  /** Detalle con historial; muestra la versión indicada o la más reciente. */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleMesaCurso detalle(long id, Integer numeroVersion, UsuarioAutenticado actor) {
    ResumenMesaCurso registro = buscar(id, soloAceptadas(actor));
    List<ResumenVersion> historial = repositorio.versiones(id, soloAceptadas(actor));
    int buscada = numeroVersion == null ? registro.ultimaVersion() : numeroVersion;
    ResumenVersion version =
        historial.stream()
            .filter(v -> v.numero() == buscada)
            .findFirst()
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "VERSION_NO_ENCONTRADA", "El registro no tiene la versión indicada."));
    return new DetalleMesaCurso(
        registro,
        historial,
        new DetalleVersion(version, repositorio.sesiones(version.id())),
        AVISO);
  }

  @PreAuthorize(REGISTRAR)
  public DetalleMesaCurso registrar(
      NuevoRegistro s, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    MallaBase malla =
        repositorio
            .malla(s.mallaVersionId())
            .orElseThrow(() ->
                ErrorOperacion.datosInvalidos(
                    "MALLA_INEXISTENTE", "La versión de malla indicada no existe."));
    validarSesiones(s.tipo(), s.sesiones(), malla);
    String periodo = normalizar(s.periodo());
    ArchivoValidado archivo = null;
    try {
      archivo = documentoDe(s.tipo(), documento, true, actor, ip);
      ArchivoValidado validado = archivo;
      long id =
          transaccion.execute(estado -> {
            Instant ahora = reloj.instant();
            long registroId =
                repositorio.insertarRegistro(
                    s.tipo(),
                    malla.carreraCodigo(),
                    periodo,
                    s.mallaVersionId(),
                    ahora,
                    actor.id());
            Long documentoId =
                validado == null ? null : guardarDocumento(registroId, validado, ahora, actor);
            long versionId =
                insertarVersion(
                    registroId,
                    s.mallaVersionId(),
                    1,
                    documentoId,
                    null,
                    s.sesiones(),
                    malla,
                    ahora,
                    actor);
            auditoria.registrar(
                EventoAuditoria.de(AccionAuditoria.MESA_CURSO_REGISTRADO, ResultadoAuditoria.EXITO)
                    .actor(actor.id(), actor.nombreUsuario())
                    .entidad("mesa_curso", registroId)
                    .ip(ip)
                    .detalle("tipo", s.tipo().name())
                    .detalle("carrera", malla.carreraCodigo())
                    .detalle("periodo", periodo)
                    .detalle("version", "1")
                    .detalle("versionId", String.valueOf(versionId))
                    .detalle("sesiones", String.valueOf(s.sesiones().size()))
                    .detalle("documento", documentoId == null ? "no" : "sí")
                    .construir());
            return registroId;
          });
      return detalle(id, null, actor);
    } finally {
      documentos.descartar(archivo);
    }
  }

  /**
   * Registra una versión nueva completa. Las anteriores no se modifican. Sin documento nuevo, la
   * versión conserva el de la anterior. Si se trabajó sobre una versión que ya no es la última, se
   * rechaza para no ocultar cambios ajenos.
   */
  @PreAuthorize(REGISTRAR)
  public DetalleMesaCurso registrarVersion(
      long id, NuevaVersion s, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    ResumenMesaCurso registro = buscar(id, false);
    MallaBase malla =
        repositorio
            .malla(registro.mallaVersionId())
            .orElseThrow(() ->
                ErrorOperacion.datosInvalidos(
                    "MALLA_INEXISTENTE", "La versión de malla indicada no existe."));
    validarSesiones(registro.tipo(), s.sesiones(), malla);
    ArchivoValidado archivo = null;
    try {
      archivo = documentoDe(registro.tipo(), documento, false, actor, ip);
      ArchivoValidado validado = archivo;
      transaccion.executeWithoutResult(estado -> {
        repositorio.bloquear(id);
        UltimaVersion ultima =
            repositorio.ultimaVersion(id).orElseThrow(() -> new IllegalStateException("sin v1"));
        if (s.basadaEnNumero() != ultima.numero()) {
          throw ErrorOperacion.conflicto(
              "VERSION_DESACTUALIZADA",
              "Se registró la versión "
                  + ultima.numero()
                  + " después de la que usted editó. Revise la última versión antes de"
                  + " registrar.");
        }
        exigirCorregible(EstadosPlan.actual(estados.cambios(Sujeto.MESA_VERSION, ultima.id())));
        Instant ahora = reloj.instant();
        Long documentoId =
            validado == null ? ultima.documentoId() : guardarDocumento(id, validado, ahora, actor);
        if (registro.tipo().exigeDocumento() && documentoId == null) {
          throw documentoRequerido();
        }
        int numero = ultima.numero() + 1;
        long versionId =
            insertarVersion(
                id,
                registro.mallaVersionId(),
                numero,
                documentoId,
                s.motivoCambio().strip(),
                s.sesiones(),
                malla,
                ahora,
                actor);
        auditoria.registrar(
            EventoAuditoria.de(
                    AccionAuditoria.MESA_CURSO_VERSION_REGISTRADA, ResultadoAuditoria.EXITO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("mesa_curso", id)
                .ip(ip)
                .detalle("tipo", registro.tipo().name())
                .detalle("version", String.valueOf(numero))
                .detalle("versionId", String.valueOf(versionId))
                .detalle("sesiones", String.valueOf(s.sesiones().size()))
                .detalle("documentoNuevo", validado == null ? "no" : "sí")
                .construir());
      });
      return detalle(id, null, actor);
    } finally {
      documentos.descartar(archivo);
    }
  }

  /** Un plan enviado queda fijo hasta la respuesta; uno rechazado no se corrige. */
  private static void exigirCorregible(EstadoPlan estado) {
    if (estado == EstadoPlan.EN_ESPERA) {
      throw ErrorOperacion.conflicto(
          "PLAN_EN_ESPERA",
          "El plan está en espera de aprobación. Registre primero la respuesta recibida.");
    }
    if (estado == EstadoPlan.RECHAZADO) {
      throw ErrorOperacion.conflicto(
          "PLAN_RECHAZADO", "El plan fue rechazado. Registre un plan nuevo.");
    }
  }

  /** Envía a aprobación la última versión, o registra la respuesta de las autoridades. */
  @PreAuthorize(REGISTRAR)
  public DetalleMesaCurso cambiarEstado(
      long id,
      int numero,
      NuevoEstado s,
      MultipartFile respuesta,
      UsuarioAutenticado actor,
      String ip) {
    buscar(id, false);
    ResumenVersion version =
        repositorio.versiones(id, false).stream()
            .filter(v -> v.numero() == numero)
            .findFirst()
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "VERSION_NO_ENCONTRADA", "El registro no tiene la versión indicada."));
    estados.cambiar(
        Sujeto.MESA_VERSION,
        version.id(),
        s,
        respuesta,
        actor,
        ip,
        () -> {
          repositorio.bloquear(id);
          if (repositorio.ultimaVersion(id).orElseThrow().numero() != numero) {
            throw ErrorOperacion.conflicto(
                "VERSION_DESACTUALIZADA", "Hay una versión más reciente de este plan.");
          }
        });
    return detalle(id, numero, actor);
  }

  /**
   * Registra el oficio con que se remitió al CPD una versión aceptada. Puede haber varios (p. ej.,
   * una corrección autorizada); los anteriores se conservan.
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public DetalleMesaCurso registrarOficio(
      long id, int numero, NuevoOficio s, UsuarioAutenticado actor, String ip) {
    buscar(id, false);
    ResumenVersion version =
        repositorio.versiones(id, false).stream()
            .filter(v -> v.numero() == numero)
            .findFirst()
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "VERSION_NO_ENCONTRADA", "El registro no tiene la versión indicada."));
    if (version.estado() != EstadoPlan.ACEPTADO) {
      throw ErrorOperacion.conflicto(
          "PLAN_NO_ACEPTADO",
          "Solo se registra el oficio al CPD de una versión aceptada por las autoridades.");
    }
    repositorio.insertarOficio(
        version.id(),
        s.codigo().strip(),
        s.fecha(),
        texto(s.observacion()),
        reloj.instant(),
        actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.MESA_CURSO_OFICIO_REGISTRADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("mesa_curso_version", version.id())
            .ip(ip)
            .detalle("fecha", s.fecha().toString())
            .construir());
    return detalle(id, numero, actor);
  }

  /** Abre el PDF con la respuesta de las autoridades a una versión que la persona puede ver. */
  @PreAuthorize(CONSULTAR)
  public Contenido respuesta(long id, long documentoId, UsuarioAutenticado actor, String ip) {
    boolean visible =
        repositorio.versiones(id, soloAceptadas(actor)).stream()
            .flatMap(v -> v.cambios().stream())
            .anyMatch(c -> c.documento() != null && c.documento().id() == documentoId);
    if (!visible) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    return respuestas.abrir(documentoId, "mesa_curso", id, actor, ip);
  }

  /** Abre un documento de autorización del registro para descargarlo. La descarga se audita. */
  @PreAuthorize(CONSULTAR)
  public ContenidoDocumento documento(
      long id, long documentoId, UsuarioAutenticado actor, String ip) {
    if (soloAceptadas(actor)
        && repositorio.versiones(id, true).stream()
            .noneMatch(v -> v.documento() != null && v.documento().id() == documentoId)) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    MesasRepositorio.DocumentoAlmacenado almacenado =
        repositorio
            .documento(id, documentoId)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "DOCUMENTO_NO_ENCONTRADO", "El registro no tiene el documento indicado."));
    InputStream flujo = documentos.abrir(almacenado.clave(), documentoId);
    auditoria.registrar(
        EventoAuditoria.de(
                AccionAuditoria.MESA_CURSO_DOCUMENTO_DESCARGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("mesa_curso", id)
            .ip(ip)
            .detalle("documentoId", String.valueOf(documentoId))
            .construir());
    return new ContenidoDocumento(almacenado.documento(), almacenado.tipoContenido(), flujo);
  }

  private ResumenMesaCurso buscar(long id, boolean soloAceptadas) {
    return repositorio
        .registro(id, soloAceptadas)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "REGISTRO_NO_ENCONTRADO", "No existe el registro indicado."));
  }

  /**
   * Valida el documento según el flujo: la mesa extraordinaria lo exige al crear y lo admite
   * opcionalmente en versiones nuevas; los demás no lo admiten.
   */
  private ArchivoValidado documentoDe(
      TipoMesaCurso tipo,
      MultipartFile documento,
      boolean alCrear,
      UsuarioAutenticado actor,
      String ip) {
    boolean presente = documento != null && !documento.isEmpty();
    if (!tipo.exigeDocumento()) {
      if (presente) {
        throw ErrorOperacion.datosInvalidos(
            "DOCUMENTO_NO_ADMITIDO",
            "Este proceso no lleva documento al registrarse: la respuesta se adjunta al aceptarlo.");
      }
      return null;
    }
    if (!presente && !alCrear) {
      return null;
    }
    documentos.exigirCargaHabilitada();
    if (!presente) {
      throw documentoRequerido();
    }
    try {
      return documentos.validar(documento);
    } catch (ErrorOperacion e) {
      auditoria.registrar(
          EventoAuditoria.de(
                  AccionAuditoria.MESA_CURSO_DOCUMENTO_RECHAZADO, ResultadoAuditoria.FALLO)
              .actor(actor.id(), actor.nombreUsuario())
              .ip(ip)
              .detalle("tipo", tipo.name())
              .detalle("motivo", e.codigo())
              .construir());
      throw e;
    }
  }

  private static ErrorOperacion documentoRequerido() {
    return ErrorOperacion.datosInvalidos(
        "DOCUMENTO_REQUERIDO", "Adjunte el documento que autoriza este proceso.");
  }

  private Long guardarDocumento(
      long registroId, ArchivoValidado archivo, Instant ahora, UsuarioAutenticado actor) {
    String clave = documentos.guardar(archivo);
    return repositorio.insertarDocumento(
        registroId,
        archivo.nombre(),
        archivo.formato().name(),
        archivo.formato().tipoContenido(),
        archivo.tamano(),
        archivo.sha256(),
        clave,
        ahora,
        actor.id());
  }

  private long insertarVersion(
      long registroId,
      long mallaVersionId,
      int numero,
      Long documentoId,
      String motivo,
      List<NuevaSesion> sesiones,
      MallaBase malla,
      Instant ahora,
      UsuarioAutenticado actor) {
    long versionId =
        repositorio.insertarVersion(
            registroId, mallaVersionId, numero, documentoId, motivo, ahora, actor.id());
    int orden = 1;
    for (NuevaSesion ses : sesiones) {
      long sesionId =
          repositorio.insertarSesion(
              versionId,
              mallaVersionId,
              malla.materiasPorSigla().get(clave(ses.materiaSigla())),
              orden++,
              ses.fecha(),
              ses.horaInicio(),
              ses.horaFin(),
              texto(ses.aula()),
              ses.aplicaA());
      int ordenDocente = 1;
      for (Long docenteId : docentesDe(ses)) {
        repositorio.insertarDocente(versionId, sesionId, ordenDocente++, docenteId);
      }
    }
    return versionId;
  }

  private void validarSesiones(TipoMesaCurso tipo, List<NuevaSesion> sesiones, MallaBase malla) {
    Set<String> sinHorario = new LinkedHashSet<>();
    Set<String> fueraDeMalla = new LinkedHashSet<>();
    Set<String> horariosInvalidos = new LinkedHashSet<>();
    Set<String> repetidos = new LinkedHashSet<>();
    Set<Long> ids = new LinkedHashSet<>();
    for (NuevaSesion s : sesiones) {
      String sigla = s.materiaSigla().strip();
      if (!malla.materiasPorSigla().containsKey(clave(sigla))) {
        fueraDeMalla.add(sigla);
      }
      if (tipo.exigeHorario() && (s.fecha() == null || s.horaInicio() == null)) {
        sinHorario.add(sigla);
      }
      if (s.horaFin() != null && (s.horaInicio() == null || !s.horaFin().isAfter(s.horaInicio()))) {
        horariosInvalidos.add(sigla);
      }
      Set<Long> enSesion = new HashSet<>();
      for (Long id : docentesDe(s)) {
        if (!enSesion.add(id)) repetidos.add(sigla);
        ids.add(id);
      }
    }
    exigirVacio(
        fueraDeMalla,
        "MATERIA_NO_EN_MALLA",
        "Estas materias no pertenecen a la versión de malla del registro.");
    exigirVacio(
        sinHorario, "HORARIO_REQUERIDO", "Indique la fecha y la hora de inicio de cada sesión.");
    exigirVacio(
        horariosInvalidos,
        "HORARIO_INVALIDO",
        "La hora de fin de cada sesión debe ser posterior a la de inicio.");
    exigirVacio(
        repetidos, "DOCENTE_REPETIDO", "Un docente aparece más de una vez en la misma sesión.");

    // Solo se asignan docentes que el directorio registra como activos al momento de registrar.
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

  private static List<Long> docentesDe(NuevaSesion s) {
    return s.docenteIds() == null ? List.of() : s.docenteIds();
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
