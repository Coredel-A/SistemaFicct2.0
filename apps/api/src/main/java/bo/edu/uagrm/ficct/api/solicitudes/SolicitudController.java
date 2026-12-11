package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Adjunto;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Comparacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.CuposPeriodo;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Detalle;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LimiteMaterias;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaVersionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevoCupoReferencia;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevoLimiteMaterias;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.OrdenComparacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Pagina;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Resumen;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudActuacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudDerivacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudRegistro;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudRespuestaExterna;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.TipoTramite;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.VersionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.Filtro;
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
 * Solicitudes estudiantiles, catálogo de requisitos y casos especiales (Incremento 3). No hay
 * operaciones de borrado, corrección, cambio de estado ni decisión.
 */
@RestController
public class SolicitudController {

  private final SolicitudService solicitudes;
  private final SolicitudAdjuntoService adjuntos;
  private final CasosEspecialesService casos;

  public SolicitudController(
      SolicitudService solicitudes,
      SolicitudAdjuntoService adjuntos,
      CasosEspecialesService casos) {
    this.solicitudes = solicitudes;
    this.adjuntos = adjuntos;
    this.casos = casos;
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

  // ---------- solicitudes ----------

  @GetMapping("/api/solicitudes")
  public Pagina<Resumen> buscar(
      @RequestParam(required = false) String tipoTramite,
      @RequestParam(required = false) String periodo,
      @RequestParam(required = false) String texto,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return solicitudes.buscar(new Filtro(tipoTramite, periodo, texto, pagina, tamano));
  }

  @PostMapping("/api/solicitudes")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle registrar(
      @Valid @RequestBody SolicitudRegistro solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return solicitudes.registrar(solicitud, actor, request.getRemoteAddr());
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

  @GetMapping("/api/casos-especiales/cupos")
  public CuposPeriodo cupos(@RequestParam String periodo) {
    return casos.cupos(periodo);
  }

  @PostMapping("/api/casos-especiales/cupos")
  @ResponseStatus(HttpStatus.CREATED)
  public CuposPeriodo registrarCupo(
      @Valid @RequestBody NuevoCupoReferencia solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return casos.registrarCupo(solicitud, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/casos-especiales/comparacion")
  public Comparacion comparacion(
      @RequestParam String periodo,
      @RequestParam(required = false) OrdenComparacion orden,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return casos.comparar(periodo, orden, actor, request.getRemoteAddr());
  }
}
