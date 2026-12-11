package bo.edu.uagrm.ficct.api.mesas;

import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ConfiguracionDocumento;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.DetalleMesaCurso;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.NuevaVersion;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.NuevoOficio;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.NuevoRegistro;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ResumenMesaCurso;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.TipoMesaCurso;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.NuevoEstado;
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
 * Mesa examinadora, mesa extraordinaria y curso de verano (Incremento 4, MOD-07). Solo consulta y
 * registro de versiones: no hay modificación, borrado, publicación ni envío. El registro es
 * multipart: la parte {@code datos} (JSON) y, cuando corresponde, la parte {@code documento} con el
 * documento de autorización.
 */
@RestController
public class MesasController {

  private final MesasService mesas;

  public MesasController(MesasService mesas) {
    this.mesas = mesas;
  }

  @GetMapping("/api/mesas-cursos")
  public Pagina<ResumenMesaCurso> listar(
      @RequestParam(required = false) TipoMesaCurso tipo,
      @RequestParam(required = false) String carrera,
      @RequestParam(required = false) String periodo,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano,
      @AuthenticationPrincipal UsuarioAutenticado actor) {
    return mesas.listar(tipo, carrera, periodo, pagina, tamano, actor);
  }

  @GetMapping("/api/mesas-cursos/configuracion-documento")
  public ConfiguracionDocumento configuracionDocumento() {
    return mesas.configuracionDocumento();
  }

  @GetMapping("/api/mesas-cursos/{id}")
  public DetalleMesaCurso detalle(
      @PathVariable long id,
      @RequestParam(required = false) Integer version,
      @AuthenticationPrincipal UsuarioAutenticado actor) {
    return mesas.detalle(id, version, actor);
  }

  @PostMapping(value = "/api/mesas-cursos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleMesaCurso registrar(
      @Valid @RequestPart("datos") NuevoRegistro datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mesas.registrar(datos, documento, actor, request.getRemoteAddr());
  }

  @PostMapping(
      value = "/api/mesas-cursos/{id}/versiones",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleMesaCurso registrarVersion(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevaVersion datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mesas.registrarVersion(id, datos, documento, actor, request.getRemoteAddr());
  }

  /** Envía una versión a aprobación o registra la respuesta de las autoridades. */
  @PostMapping(
      value = "/api/mesas-cursos/{id}/versiones/{numero}/estado",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleMesaCurso cambiarEstado(
      @PathVariable long id,
      @PathVariable int numero,
      @Valid @RequestPart("datos") NuevoEstado datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mesas.cambiarEstado(id, numero, datos, documento, actor, request.getRemoteAddr());
  }

  /** Registra el oficio con que se remitió al CPD una versión aceptada. */
  @PostMapping("/api/mesas-cursos/{id}/versiones/{numero}/oficios")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleMesaCurso registrarOficio(
      @PathVariable long id,
      @PathVariable int numero,
      @Valid @RequestBody NuevoOficio datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mesas.registrarOficio(id, numero, datos, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/mesas-cursos/{id}/respuestas/{documentoId}")
  public ResponseEntity<InputStreamResource> respuesta(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(
        mesas.respuesta(id, documentoId, actor, request.getRemoteAddr()));
  }

  @GetMapping("/api/mesas-cursos/{id}/documentos/{documentoId}")
  public ResponseEntity<InputStreamResource> documento(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    MesasService.ContenidoDocumento contenido =
        mesas.documento(id, documentoId, actor, request.getRemoteAddr());
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(contenido.tipoContenido()))
        .contentLength(contenido.documento().tamanoBytes())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(contenido.documento().nombre(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .header("Content-Security-Policy", "sandbox")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(new InputStreamResource(contenido.flujo()));
  }
}
