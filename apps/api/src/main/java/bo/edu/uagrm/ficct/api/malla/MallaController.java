package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.malla.MallaDtos.AlcanceMalla;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Anulacion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.ConfiguracionDocumento;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.DetalleVersion;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Equivalencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaEquivalencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaVersionMalla;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.NuevaVigencia;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.ResumenVersion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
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
 * Malla curricular versionada (Incremento 4, MOD-08). Consulta y registro de versiones completas,
 * versión vigente de cada plan y equivalencias entre planes. No hay modificación ni borrado.
 */
@RestController
public class MallaController {

  private final MallaService mallas;

  public MallaController(MallaService mallas) {
    this.mallas = mallas;
  }

  @GetMapping("/api/mallas")
  public Pagina<ResumenVersion> versiones(
      @RequestParam(required = false) String carrera,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return mallas.versiones(carrera, pagina, tamano);
  }

  @GetMapping("/api/mallas/{id}")
  public DetalleVersion detalle(@PathVariable long id) {
    return mallas.detalle(id);
  }

  @GetMapping("/api/mallas/alcance")
  public AlcanceMalla alcance() {
    return mallas.alcance();
  }

  @GetMapping("/api/mallas/configuracion-documento")
  public ConfiguracionDocumento configuracionDocumento() {
    return mallas.configuracionDocumento();
  }

  /**
   * Registro multipart: la parte {@code datos} (JSON) con la versión completa y la parte {@code
   * documento} con el documento fuente. Ambos se guardan en una sola operación.
   */
  @PostMapping(value = "/api/mallas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleVersion registrar(
      @Valid @RequestPart("datos") NuevaVersionMalla datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mallas.registrar(datos, documento, actor, request.getRemoteAddr());
  }

  /** Marca la versión como vigente de su plan (solo Director). */
  @PostMapping("/api/mallas/{id}/vigencia")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleVersion marcarVigente(
      @PathVariable long id,
      @Valid @RequestBody NuevaVigencia datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mallas.marcarVigente(id, datos, actor, request.getRemoteAddr());
  }

  /** Deja el plan de la versión sin versión vigente (solo Director). */
  @PostMapping("/api/mallas/{id}/vigencia/retiro")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleVersion retirarVigencia(
      @PathVariable long id,
      @Valid @RequestBody NuevaVigencia datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mallas.retirarVigencia(id, datos, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/mallas/{id}/equivalencias")
  public List<Equivalencia> equivalencias(@PathVariable long id) {
    return mallas.equivalencias(id);
  }

  @PostMapping("/api/mallas/equivalencias")
  @ResponseStatus(HttpStatus.CREATED)
  public Equivalencia registrarEquivalencia(
      @Valid @RequestBody NuevaEquivalencia datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mallas.registrarEquivalencia(datos, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/mallas/equivalencias/{id}/anulacion")
  @ResponseStatus(HttpStatus.CREATED)
  public Equivalencia anularEquivalencia(
      @PathVariable long id,
      @Valid @RequestBody Anulacion datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return mallas.anularEquivalencia(id, datos, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/mallas/{id}/documento")
  public ResponseEntity<InputStreamResource> documento(
      @PathVariable long id,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    MallaService.ContenidoDocumento contenido =
        mallas.documento(id, actor, request.getRemoteAddr());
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
