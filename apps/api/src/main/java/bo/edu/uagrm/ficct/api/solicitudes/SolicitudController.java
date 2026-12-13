package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Adjunto;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.CambioFechas;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Detalle;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.DetalleTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.EstadoTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.FilaTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.FiltroRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LecturaDocumento;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LimiteMaterias;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaDeterminacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaVersionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevoLimiteMaterias;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.OrdenSolicitudes;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Pagina;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Resumen;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.RevisionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SituacionSolicitud;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudActuacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudAnulacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudDerivacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudFinalizacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudRegistro;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudRespuestaExterna;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Temporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.TipoTramite;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.VersionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.Filtro;
import bo.edu.uagrm.ficct.api.solicitudes.TemporadaRepositorio.FiltroSolicitudes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Temporadas de recepción, solicitudes estudiantiles y requisitos (Incremento 3). No hay
 * operaciones de borrado ni de cambio manual de estado.
 */
@RestController
public class SolicitudController {

  private final SolicitudService solicitudes;
  private final SolicitudAdjuntoService adjuntos;
  private final CasosEspecialesService casos;
  private final ResolucionService resoluciones;
  private final TemporadaService temporadas;
  private final LecturaDocumentoService lecturas;

  public SolicitudController(
      SolicitudService solicitudes,
      SolicitudAdjuntoService adjuntos,
      CasosEspecialesService casos,
      ResolucionService resoluciones,
      TemporadaService temporadas,
      LecturaDocumentoService lecturas) {
    this.solicitudes = solicitudes;
    this.adjuntos = adjuntos;
    this.casos = casos;
    this.resoluciones = resoluciones;
    this.temporadas = temporadas;
    this.lecturas = lecturas;
  }

  // ---------- catálogo ----------

  @GetMapping("/api/tramites")
  public List<TipoTramite> tipos() {
    return solicitudes.tiposTramite();
  }

  @GetMapping("/api/tramites/{codigo}/requisitos")
  public List<VersionRequisitos> requisitos(@PathVariable String codigo) {
    return solicitudes.versionesRequisitos(codigo);
  }

  @PostMapping("/api/tramites/{codigo}/requisitos")
  @ResponseStatus(HttpStatus.CREATED)
  public VersionRequisitos registrarVersion(
      @PathVariable String codigo,
      @Valid @RequestBody NuevaVersionRequisitos solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return solicitudes.registrarVersion(codigo, solicitud, actor, request.getRemoteAddr());
  }

  // ---------- temporadas ----------

  @GetMapping("/api/temporadas")
  public Pagina<Temporada> temporadas(
      @RequestParam(required = false) String tipoTramite,
      @RequestParam(required = false) EstadoTemporada estado,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return temporadas.listar(tipoTramite, estado, pagina, tamano);
  }

  /**
   * Parte {@code datos} (JSON) y, si se tiene, {@code documento}: el PDF que autoriza las fechas.
   */
  @PostMapping(path = "/api/temporadas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleTemporada crearTemporada(
      @Valid @RequestPart("datos") NuevaTemporada datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return temporadas.crear(datos, documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/temporadas/{id}")
  public DetalleTemporada temporada(@PathVariable long id) {
    return temporadas.detalle(id);
  }

  /** Descarga el documento que autoriza unas fechas de la temporada. */
  @GetMapping("/api/temporadas/{id}/documentos/{documentoId}")
  public ResponseEntity<InputStreamResource> documentoDeTemporada(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(
        temporadas.documento(id, documentoId, actor, request.getRemoteAddr()));
  }

  /** Amplía el plazo o corrige las fechas. Mismas partes que al crear. */
  @PostMapping(path = "/api/temporadas/{id}/fechas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleTemporada cambiarFechas(
      @PathVariable long id,
      @Valid @RequestPart("datos") CambioFechas datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return temporadas.cambiarFechas(id, datos, documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/temporadas/{id}/solicitudes")
  public Pagina<FilaTemporada> solicitudesDeTemporada(
      @PathVariable long id,
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) SituacionSolicitud situacion,
      @RequestParam(required = false) FiltroRequisitos requisitos,
      @RequestParam(defaultValue = "PPA_DESCENDENTE") OrdenSolicitudes orden,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return temporadas.solicitudes(
        id,
        new FiltroSolicitudes(
            SolicitudService.texto(texto), situacion, requisitos, orden, pagina, tamano));
  }

  /** Pasa a revisión todas las solicitudes recibidas de la temporada. */
  @PostMapping("/api/temporadas/{id}/revision")
  public DetalleTemporada revisarTemporada(
      @PathVariable long id,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return temporadas.pasarARevision(id, actor, request.getRemoteAddr());
  }

  // ---------- solicitudes ----------

  @GetMapping("/api/solicitudes")
  public Pagina<Resumen> buscar(
      @RequestParam(required = false) String tipoTramite,
      @RequestParam(required = false) String periodo,
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) SituacionSolicitud situacion,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return solicitudes.buscar(new Filtro(tipoTramite, periodo, texto, situacion, pagina, tamano));
  }

  @PostMapping("/api/solicitudes")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle registrar(
      @Valid @RequestBody SolicitudRegistro solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return solicitudes.registrar(solicitud, actor, request.getRemoteAddr());
  }

  /** Lee un documento y sugiere datos para el registro. No guarda nada. */
  @PostMapping(path = "/api/solicitudes/lectura", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public LecturaDocumento leerDocumento(
      @RequestPart("archivo") MultipartFile archivo,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return lecturas.leer(archivo, actor, request.getRemoteAddr());
  }

  /** Periodos ya usados en solicitudes o temporadas, para elegirlos igual que antes. */
  @GetMapping("/api/solicitudes/periodos")
  public List<String> periodos() {
    return solicitudes.periodos();
  }

  @GetMapping("/api/solicitudes/{id}")
  public Detalle detalle(@PathVariable long id) {
    return solicitudes.detalle(id);
  }

  @PostMapping("/api/solicitudes/{id}/actuaciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle actuacion(
      @PathVariable long id,
      @Valid @RequestBody SolicitudActuacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return solicitudes.registrarActuacion(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/solicitudes/{id}/derivaciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle derivacion(
      @PathVariable long id,
      @Valid @RequestBody SolicitudDerivacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return solicitudes.registrarDerivacion(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/solicitudes/{id}/respuestas-externas")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle respuestaExterna(
      @PathVariable long id,
      @Valid @RequestBody SolicitudRespuestaExterna solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return solicitudes.registrarRespuestaExterna(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/solicitudes/{id}/requisitos")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle verificarRequisitos(
      @PathVariable long id,
      @Valid @RequestBody RevisionRequisitos solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return resoluciones.verificarRequisitos(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/solicitudes/{id}/revision")
  public Detalle revision(
      @PathVariable long id,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return resoluciones.iniciarRevision(id, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/solicitudes/{id}/finalizacion")
  public Detalle finalizacion(
      @PathVariable long id,
      @Valid @RequestBody SolicitudFinalizacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return resoluciones.finalizar(id, solicitud, actor, request.getRemoteAddr());
  }

  /** Lo que resolvieron las autoridades (CU-11). */
  @PostMapping("/api/solicitudes/{id}/determinaciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle determinacion(
      @PathVariable long id,
      @Valid @RequestBody NuevaDeterminacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return resoluciones.registrarDeterminacion(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/solicitudes/{id}/correcciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle correccion(
      @PathVariable long id,
      @Valid @RequestBody SolicitudCorreccion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return resoluciones.corregir(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/solicitudes/{id}/anulacion")
  public Detalle anulacion(
      @PathVariable long id,
      @Valid @RequestBody SolicitudAnulacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return resoluciones.anular(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping(
      path = "/api/solicitudes/{id}/adjuntos",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public Adjunto cargarAdjunto(
      @PathVariable long id,
      @RequestPart("archivo") MultipartFile archivo,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return adjuntos.cargar(id, archivo, actor, request.getRemoteAddr());
  }

  /** Descarga el original, siempre como archivo adjunto. */
  @GetMapping("/api/solicitudes/{id}/adjuntos/{adjuntoId}/contenido")
  public ResponseEntity<InputStreamResource> contenido(
      @PathVariable long id,
      @PathVariable long adjuntoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    SolicitudAdjuntoService.Contenido contenido =
        adjuntos.abrir(id, adjuntoId, actor, request.getRemoteAddr());
    Adjunto adjunto = contenido.adjunto();
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(adjunto.tipoContenido()))
        .contentLength(adjunto.tamanoBytes())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(adjunto.nombreOriginal(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .header("Content-Security-Policy", "sandbox")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(new InputStreamResource(contenido.flujo()));
  }

  // ---------- casos especiales ----------

  @GetMapping("/api/casos-especiales/limite-materias")
  public LimiteMaterias limiteMaterias() {
    return casos.limiteMaterias();
  }

  @PostMapping("/api/casos-especiales/limite-materias")
  @ResponseStatus(HttpStatus.CREATED)
  public LimiteMaterias cambiarLimite(
      @Valid @RequestBody NuevoLimiteMaterias solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return casos.cambiarLimite(solicitud, actor, request.getRemoteAddr());
  }
}
