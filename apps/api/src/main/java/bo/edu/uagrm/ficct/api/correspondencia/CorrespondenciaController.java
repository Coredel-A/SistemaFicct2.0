package bo.edu.uagrm.ficct.api.correspondencia;

import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Adjunto;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.ConfiguracionAdjuntos;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Detalle;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Pagina;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Resumen;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudActuacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudAnulacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRegistro;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudReiterativa;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRelacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRespuesta;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudSeguimiento;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.Filtro;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Correspondencia y sus adjuntos (CU-05..CU-08). Los metadatos solo cambian por corrección con
 * historial; la anulación conserva el registro. No hay operaciones de borrado.
 */
@RestController
@RequestMapping("/api/correspondencia")
public class CorrespondenciaController {

  private final CorrespondenciaService correspondencia;
  private final AdjuntoService adjuntos;

  public CorrespondenciaController(
      CorrespondenciaService correspondencia, AdjuntoService adjuntos) {
    this.correspondencia = correspondencia;
    this.adjuntos = adjuntos;
  }

  @GetMapping
  public Pagina<Resumen> buscar(
      @RequestParam(required = false) TipoCorrespondencia tipo,
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate registradoDesde,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate registradoHasta,
      @RequestParam(defaultValue = "false") boolean soloAlertas,
      @RequestParam(defaultValue = "false") boolean soloSinRespuesta,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.buscar(
        new Filtro(
            tipo,
            texto,
            registradoDesde,
            registradoHasta,
            soloAlertas,
            soloSinRespuesta,
            pagina,
            tamano),
        actor,
        request.getRemoteAddr());
  }

  /** Bandeja compartida de avisos; {@code asignadosAMi} filtra los del responsable en sesión. */
  @GetMapping("/alertas")
  public List<Resumen> alertas(
      @RequestParam(defaultValue = "false") boolean asignadosAMi,
      @AuthenticationPrincipal UsuarioAutenticado actor) {
    return correspondencia.alertas(asignadosAMi ? actor.id() : null);
  }

  @GetMapping("/configuracion")
  public ConfiguracionAdjuntos configuracion() {
    return adjuntos.configuracion();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle registrar(
      @Valid @RequestBody SolicitudRegistro solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.registrar(solicitud, actor, request.getRemoteAddr());
  }

  @GetMapping("/{id}")
  public Detalle detalle(@PathVariable long id) {
    return correspondencia.detalle(id);
  }

  @PostMapping("/{id}/actuaciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle actuacion(
      @PathVariable long id,
      @Valid @RequestBody SolicitudActuacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.registrarActuacion(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/{id}/respuestas")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle respuesta(
      @PathVariable long id,
      @Valid @RequestBody SolicitudRespuesta solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.registrarRespuesta(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/{id}/reiterativas")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle reiterativa(
      @PathVariable long id,
      @Valid @RequestBody SolicitudReiterativa solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.registrarReiterativa(id, solicitud, actor, request.getRemoteAddr());
  }

  @PutMapping("/{id}/seguimiento")
  public Detalle seguimiento(
      @PathVariable long id,
      @RequestBody SolicitudSeguimiento solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.actualizarSeguimiento(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/{id}/relaciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle relacionar(
      @PathVariable long id,
      @Valid @RequestBody SolicitudRelacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.relacionar(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/{id}/correcciones")
  public Detalle corregir(
      @PathVariable long id,
      @Valid @RequestBody SolicitudCorreccion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.corregir(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/{id}/anulacion")
  public Detalle anular(
      @PathVariable long id,
      @Valid @RequestBody SolicitudAnulacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return correspondencia.anular(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping(path = "/{id}/adjuntos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public Adjunto cargarAdjunto(
      @PathVariable long id,
      @RequestPart("archivo") MultipartFile archivo,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return adjuntos.cargar(id, archivo, actor, request.getRemoteAddr());
  }

  /** Descarga el original. Siempre como archivo adjunto: el navegador no lo interpreta. */
  @GetMapping("/{id}/adjuntos/{adjuntoId}/contenido")
  public ResponseEntity<InputStreamResource> contenido(
      @PathVariable long id,
      @PathVariable long adjuntoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    AdjuntoService.Contenido contenido =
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
}
