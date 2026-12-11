package bo.edu.uagrm.ficct.api.postulantes;

import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ConfiguracionCurriculum;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.DetalleConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.DetallePostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.NuevaConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.NuevaPostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.NuevoEstadoConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.NuevoEstadoPostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.Recepcion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ResumenConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ResumenPostulacion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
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
 * Convocatorias y postulaciones docentes (Incremento 5, MOD-10). Sin modificación ni borrado; sin
 * operaciones de selección ni de alta como docente activo.
 */
@RestController
public class PostulantesController {

  private final PostulantesService postulantes;

  public PostulantesController(PostulantesService postulantes) {
    this.postulantes = postulantes;
  }

  @GetMapping("/api/convocatorias-docentes")
  public Pagina<ResumenConvocatoria> convocatorias(
      @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano) {
    return postulantes.convocatorias(pagina, tamano);
  }

  @GetMapping("/api/convocatorias-docentes/{id}")
  public DetalleConvocatoria convocatoria(@PathVariable long id) {
    return postulantes.convocatoria(id);
  }

  @PostMapping("/api/convocatorias-docentes")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleConvocatoria registrarConvocatoria(
      @Valid @RequestBody NuevaConvocatoria datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return postulantes.registrarConvocatoria(datos, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/convocatorias-docentes/{id}/postulaciones")
  public Pagina<ResumenPostulacion> postulaciones(
      @PathVariable long id,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return postulantes.postulaciones(id, pagina, tamano);
  }

  @PostMapping(
      value = "/api/convocatorias-docentes/{id}/postulaciones",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetallePostulacion registrarPostulacion(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevaPostulacion datos,
      @RequestPart(value = "curriculum", required = false) MultipartFile curriculum,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return postulantes.registrarPostulacion(id, datos, curriculum, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/convocatorias-docentes/{id}/estado")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleConvocatoria cambiarEstadoConvocatoria(
      @PathVariable long id,
      @Valid @RequestBody NuevoEstadoConvocatoria datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return postulantes.cambiarEstadoConvocatoria(id, datos, actor, request.getRemoteAddr());
  }

  @PostMapping(
      value = "/api/convocatorias-docentes/{id}/recepciones",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public Recepcion registrarRecepcion(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevaPostulacion datos,
      @RequestPart(value = "curriculum", required = false) MultipartFile curriculum,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return postulantes.registrarRecepcion(id, datos, curriculum, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/postulaciones-docentes/{id}/estado")
  @ResponseStatus(HttpStatus.CREATED)
  public DetallePostulacion cambiarEstadoPostulacion(
      @PathVariable long id,
      @Valid @RequestBody NuevoEstadoPostulacion datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return postulantes.cambiarEstadoPostulacion(id, datos, actor, request.getRemoteAddr());
  }

  @PostMapping(
      value = "/api/postulaciones-docentes/{id}/curriculums",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetallePostulacion reemplazarCurriculum(
      @PathVariable long id,
      @RequestPart(value = "curriculum", required = false) MultipartFile curriculum,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return postulantes.reemplazarCurriculum(id, curriculum, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/postulaciones-docentes/configuracion-cv")
  public ConfiguracionCurriculum configuracionCurriculum() {
    return postulantes.configuracionCurriculum();
  }

  @GetMapping("/api/postulaciones-docentes/{id}")
  public DetallePostulacion postulacion(@PathVariable long id) {
    return postulantes.postulacion(id);
  }

  @GetMapping("/api/postulaciones-docentes/{id}/curriculums/{curriculumId}")
  public ResponseEntity<InputStreamResource> curriculum(
      @PathVariable long id,
      @PathVariable long curriculumId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    PostulantesService.ContenidoCurriculum contenido =
        postulantes.curriculum(id, curriculumId, actor, request.getRemoteAddr());
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(contenido.tipoContenido()))
        .contentLength(contenido.curriculum().tamanoBytes())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(contenido.curriculum().nombre(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .header("Content-Security-Policy", "sandbox")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(new InputStreamResource(contenido.flujo()));
  }
}
