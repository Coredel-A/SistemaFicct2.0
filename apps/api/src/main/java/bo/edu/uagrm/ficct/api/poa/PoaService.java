package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.Actividad;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ActividadGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ActividadHistorica;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.Avance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.DetalleGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.MontoGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaActividad;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaPartida;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevoAvance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.PartidaHistorica;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ReportePoa;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ResumenGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.TipoDocumento;
import bo.edu.uagrm.ficct.api.poa.PoaRepositorio.FilaAvance;
import bo.edu.uagrm.ficct.api.poa.PoaRepositorio.FilaHistorica;
import bo.edu.uagrm.ficct.api.poa.PoaRepositorio.FilaPartida;
import bo.edu.uagrm.ficct.api.poa.PoaRepositorio.GestionCompleta;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * POA por gestión (Incremento 5, MOD-11; RF-22, CU-22). Otra unidad elabora el POA; Dirección lo
 * guarda firmado, en digital o ambos, y puede registrar el avance de cada actividad. Montos,
 * presupuestos y el PDF solo los ve el Director (Validación del Incremento 5): para los demás
 * perfiles la API los devuelve vacíos. El sistema no calcula ni reemplaza la contabilidad.
 */
@Service
public class PoaService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_POA')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_POA')";
  static final String VER_MONTOS = "hasAuthority('PERM_VER_MONTOS_POA')";

  static final String AVISO =
      "Datos tomados del documento del POA. El sistema no calcula ni reemplaza la elaboración"
          + " contable.";

  private final PoaRepositorio repositorio;
  private final DocumentosPlanificacion documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  PoaService(
      PoaRepositorio repositorio,
      DocumentosPlanificacion documentos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.repositorio = repositorio;
    this.documentos = documentos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  /** Comparación entre gestiones, del año más reciente al más antiguo. */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<ResumenGestion> gestiones(UsuarioAutenticado actor) {
    boolean montos = conMontos(actor);
    return repositorio.gestiones().stream().map(g -> ocultar(g.resumen(), montos)).toList();
  }

  /**
   * Actividades y partidas de todas las gestiones. Una actividad se considera la misma si su nombre
   * coincide sin contar mayúsculas, tildes ni signos; una partida, por su código o su nombre.
   */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public ReportePoa reporte(UsuarioAutenticado actor) {
    boolean montos = conMontos(actor);
    Map<String, ActividadHistorica> actividades = new LinkedHashMap<>();
    for (FilaHistorica f : repositorio.historico()) {
      ActividadGestion a = f.datos();
      actividades
          .computeIfAbsent(
              LectorPoa.clave(f.descripcion()),
              k -> new ActividadHistorica(f.descripcion(), new ArrayList<>()))
          .gestiones()
          .add(
              montos
                  ? a
                  : new ActividadGestion(a.anio(), a.meta(), null, null, a.avance(), a.estado()));
    }
    Map<String, PartidaHistorica> partidas = new LinkedHashMap<>();
    List<FilaPartida> filas = montos ? repositorio.partidas(null) : List.of();
    for (FilaPartida f : filas) {
      NuevaPartida p = f.partida();
      partidas
          .computeIfAbsent(
              p.codigo() == null ? LectorPoa.clave(p.descripcion()) : "codigo " + p.codigo(),
              k -> new PartidaHistorica(p.codigo(), p.descripcion(), new ArrayList<>()))
          .gestiones()
          .add(new MontoGestion(f.anio(), p.monto()));
    }
    return new ReportePoa(
        montos,
        gestiones(actor).reversed(),
        List.copyOf(actividades.values()),
        List.copyOf(partidas.values()));
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleGestion gestion(long id, UsuarioAutenticado actor) {
    GestionCompleta g = buscar(id);
    boolean montos = conMontos(actor);
    Map<Long, List<Avance>> porActividad = new LinkedHashMap<>();
    for (FilaAvance f : repositorio.avances(id)) {
      porActividad
          .computeIfAbsent(f.actividadId(), k -> new ArrayList<>())
          .add(montos ? f.avance() : ocultar(f.avance()));
    }
    List<Actividad> actividades =
        repositorio.actividades(id).stream()
            .map(a -> {
              List<Avance> historial = porActividad.getOrDefault(a.id(), List.of());
              return new Actividad(
                  a.id(),
                  a.orden(),
                  a.codigo(),
                  a.descripcion(),
                  a.indicador(),
                  a.meta(),
                  a.responsable(),
                  montos ? a.presupuestoAsignado() : null,
                  historial.isEmpty() ? null : historial.get(0),
                  historial);
            })
            .toList();
    return new DetalleGestion(
        ocultar(g.resumen(), montos),
        g.observacion(),
        montos ? repositorio.documentos(id) : List.of(),
        montos,
        actividades,
        montos ? repositorio.partidas(id).stream().map(FilaPartida::partida).toList() : List.of(),
        AVISO);
  }

  /** Registra la gestión completa con el POA firmado, el digital o ambos. Un POA por año. */
  @PreAuthorize(REGISTRAR)
  public DetalleGestion registrar(
      NuevaGestion s,
      MultipartFile firmado,
      MultipartFile digital,
      UsuarioAutenticado actor,
      String ip) {
    Map<TipoDocumento, ArchivoValidado> archivos = new EnumMap<>(TipoDocumento.class);
    try {
      if (presente(firmado) || !presente(digital)) {
        archivos.put(
            TipoDocumento.FIRMADO,
            documentos.validar(
                firmado, "Adjunte en PDF el POA firmado, el digital o ambos.", actor, ip));
      }
      if (presente(digital)) {
        archivos.put(
            TipoDocumento.DIGITAL, documentos.validar(digital, "Adjunte el PDF.", actor, ip));
      }
      long id =
          transaccion.execute(estado -> {
            if (repositorio.existeAnio(s.anio())) {
              throw ErrorOperacion.conflicto(
                  "GESTION_DUPLICADA", "Ya está registrado el POA de la gestión " + s.anio() + ".");
            }
            Instant ahora = reloj.instant();
            long gestionId =
                repositorio.insertarGestion(
                    s.anio(), s.presupuestoTotal(), texto(s.observacion()), ahora, actor.id());
            archivos.forEach((tipo, archivo) ->
                repositorio.insertarDocumento(
                    gestionId,
                    tipo,
                    documentos.guardar(archivo, ahora, actor.id()),
                    ahora,
                    actor.id()));
            int orden = 1;
            for (NuevaActividad a : s.actividades()) {
              repositorio.insertarActividad(gestionId, orden++, a);
            }
            List<NuevaPartida> partidas = s.partidas() == null ? List.of() : s.partidas();
            orden = 1;
            for (NuevaPartida p : partidas) {
              repositorio.insertarPartida(gestionId, orden++, p);
            }
            auditoria.registrar(
                EventoAuditoria.de(AccionAuditoria.POA_GESTION_REGISTRADA, ResultadoAuditoria.EXITO)
                    .actor(actor.id(), actor.nombreUsuario())
                    .entidad("poa_gestion", gestionId)
                    .ip(ip)
                    .detalle("anio", String.valueOf(s.anio()))
                    .detalle("actividades", String.valueOf(s.actividades().size()))
                    .construir());
            return gestionId;
          });
      return transaccion.execute(estado -> gestion(id, actor));
    } finally {
      archivos.values().forEach(documentos::descartar);
    }
  }

  /** Agrega el documento firmado o el digital a un POA ya registrado. Los datos no cambian. */
  @PreAuthorize(REGISTRAR)
  public DetalleGestion agregarDocumento(
      long gestionId,
      TipoDocumento tipo,
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip) {
    ArchivoValidado archivo = documentos.validar(documento, "Adjunte el PDF.", actor, ip);
    try {
      transaccion.executeWithoutResult(estado -> {
        buscar(gestionId);
        Instant ahora = reloj.instant();
        long documentoId = documentos.guardar(archivo, ahora, actor.id());
        repositorio.insertarDocumento(gestionId, tipo, documentoId, ahora, actor.id());
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.POA_DOCUMENTO_AGREGADO, ResultadoAuditoria.EXITO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("poa_gestion", gestionId)
                .ip(ip)
                .detalle("tipo", tipo.name())
                .detalle("documentoId", String.valueOf(documentoId))
                .construir());
      });
      return transaccion.execute(estado -> gestion(gestionId, actor));
    } finally {
      documentos.descartar(archivo);
    }
  }

  /** Agrega un avance a la actividad; el documento es opcional. La fecha de corte no retrocede. */
  @PreAuthorize(REGISTRAR)
  public DetalleGestion registrarAvance(
      long actividadId,
      NuevoAvance s,
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip) {
    ArchivoValidado archivo =
        documento == null || documento.isEmpty()
            ? null
            : documentos.validar(documento, "Adjunte el respaldo en PDF.", actor, ip);
    try {
      long gestionId =
          transaccion.execute(estado -> {
            long gestion =
                repositorio
                    .gestionDeActividad(actividadId)
                    .orElseThrow(() ->
                        ErrorOperacion.noEncontrado(
                            "ACTIVIDAD_NO_ENCONTRADA", "No existe la actividad indicada."));
            repositorio
                .ultimaFechaCorte(actividadId)
                .filter(s.fechaCorte()::isBefore)
                .ifPresent(ultima -> {
                  throw ErrorOperacion.datosInvalidos(
                      "FECHA_CORTE_ANTERIOR",
                      "La fecha de corte no puede ser anterior a la del último avance.");
                });
            Instant ahora = reloj.instant();
            Long documentoId =
                archivo == null ? null : documentos.guardar(archivo, ahora, actor.id());
            repositorio.insertarAvance(
                actividadId, s, texto(s.observacion()), documentoId, ahora, actor.id());
            auditoria.registrar(
                EventoAuditoria.de(AccionAuditoria.POA_AVANCE_REGISTRADO, ResultadoAuditoria.EXITO)
                    .actor(actor.id(), actor.nombreUsuario())
                    .entidad("poa_actividad", actividadId)
                    .ip(ip)
                    .detalle("estado", s.estado().name())
                    .detalle("porcentaje", s.porcentajeAvance().toPlainString())
                    .construir());
            return gestion;
          });
      return transaccion.execute(estado -> gestion(gestionId, actor));
    } finally {
      documentos.descartar(archivo);
    }
  }

  /** PDF de respaldo de la gestión o de un avance: solo Director. */
  @PreAuthorize(VER_MONTOS)
  @Transactional
  public DocumentosPlanificacion.Contenido documento(
      long gestionId, long documentoId, UsuarioAutenticado actor, String ip) {
    buscar(gestionId);
    if (!repositorio.documentoDeGestion(gestionId, documentoId)) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    return documentos.abrir(documentoId, "poa_gestion", gestionId, actor, ip);
  }

  private GestionCompleta buscar(long id) {
    return repositorio
        .gestion(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado("GESTION_NO_ENCONTRADA", "No existe el POA indicado."));
  }

  private static boolean conMontos(UsuarioAutenticado actor) {
    return MatrizPermisos.tienePermiso(actor.perfil(), Permiso.VER_MONTOS_POA);
  }

  private static ResumenGestion ocultar(ResumenGestion g, boolean montos) {
    return montos
        ? g
        : new ResumenGestion(
            g.id(),
            g.anio(),
            g.actividades(),
            g.cumplidas(),
            g.enCurso(),
            g.pendientes(),
            g.conAvance(),
            g.avancePromedio(),
            null,
            null,
            null,
            null,
            g.firmado(),
            g.digital(),
            g.registradoEn(),
            g.registradoPor());
  }

  private static Avance ocultar(Avance a) {
    return new Avance(
        a.id(),
        a.fechaCorte(),
        a.porcentajeAvance(),
        null,
        a.estado(),
        a.observacion(),
        null,
        a.registradoEn(),
        a.registradoPor());
  }

  private static boolean presente(MultipartFile archivo) {
    return archivo != null && !archivo.isEmpty();
  }

  static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}
