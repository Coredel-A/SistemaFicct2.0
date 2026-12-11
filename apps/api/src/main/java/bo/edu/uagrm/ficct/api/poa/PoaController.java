package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.DetalleGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevoAvance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ResumenGestion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** POA (Incremento 5, MOD-11). Sin modificación ni borrado. */
@RestController
public class PoaController {

  private final PoaService poa;

  public PoaController(PoaService poa) {
    this.poa = poa;
  }

  @GetMapping("/api/poa")
  public List<ResumenGestion> gestiones(@AuthenticationPrincipal UsuarioAutenticado actor) {
    return poa.gestiones(actor);
  }

  @GetMapping("/api/poa/{id}")
  public DetalleGestion gestion(
      @PathVariable long id, @AuthenticationPrincipal UsuarioAutenticado actor) {
    return poa.gestion(id, actor);
  }

  @PostMapping(value = "/api/poa", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleGestion registrar(
      @Valid @RequestPart("datos") NuevaGestion datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return poa.registrar(datos, documento, actor, request.getRemoteAddr());
  }

  @PostMapping(
      value = "/api/poa/actividades/{id}/avances",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleGestion registrarAvance(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevoAvance datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return poa.registrarAvance(id, datos, documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/poa/{id}/documentos/{documentoId}")
  public ResponseEntity<InputStreamResource> documento(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(
        poa.documento(id, documentoId, actor, request.getRemoteAddr()));
  }
}
