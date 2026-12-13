package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.DetalleGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.LecturaPoa;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevaGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.NuevoAvance;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ReportePoa;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ResumenGestion;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.TipoDocumento;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** POA (Incremento 5, MOD-11). Sin modificación ni borrado. */
@RestController
public class PoaController {

  private final PoaService poa;
  private final LecturaPoaService lecturas;

  public PoaController(PoaService poa, LecturaPoaService lecturas) {
    this.poa = poa;
    this.lecturas = lecturas;
  }

  @GetMapping("/api/poa")
  public List<ResumenGestion> gestiones(@AuthenticationPrincipal UsuarioAutenticado actor) {
    return poa.gestiones(actor);
  }

  /** Datos de todas las gestiones para el análisis histórico. */
  @GetMapping("/api/poa/reporte")
  public ReportePoa reporte(@AuthenticationPrincipal UsuarioAutenticado actor) {
    return poa.reporte(actor);
  }

  /** Lee el PDF y devuelve lo reconocido. No guarda nada. */
  @PostMapping(value = "/api/poa/lectura", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public LecturaPoa leer(
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return lecturas.leer(documento, actor, request.getRemoteAddr());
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
      @RequestPart(value = "firmado", required = false) MultipartFile firmado,
      @RequestPart(value = "digital", required = false) MultipartFile digital,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return poa.registrar(datos, firmado, digital, actor, request.getRemoteAddr());
  }

  /** Agrega el documento que faltaba, o uno nuevo del mismo tipo; el anterior se conserva. */
  @PostMapping(value = "/api/poa/{id}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleGestion agregarDocumento(
      @PathVariable long id,
      @RequestParam TipoDocumento tipo,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return poa.agregarDocumento(id, tipo, documento, actor, request.getRemoteAddr());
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
