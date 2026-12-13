package bo.edu.uagrm.ficct.api.ocr;

import bo.edu.uagrm.ficct.api.ocr.OcrDtos.AdjuntoProcesable;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Configuracion;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Detalle;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Estado;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Resumen;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudProcesamiento;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudValidacion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * OCR de documentos ya cargados (FEAT-DOC-001; CU-24, CU-25). El original se consulta y descarga
 * por su módulo (correspondencia); aquí solo se trabaja con el texto derivado. Sin borrado.
 */
@RestController
@RequestMapping("/api/ocr")
public class OcrController {

  private final ProcesamientoOcrService ocr;

  public OcrController(ProcesamientoOcrService ocr) {
    this.ocr = ocr;
  }

  @GetMapping("/configuracion")
  public Configuracion configuracion() {
    return ocr.configuracion();
  }

  @GetMapping("/procesamientos")
  public Pagina<Resumen> listar(
      @RequestParam(required = false) Estado estado,
      @RequestParam(required = false) Long correspondenciaId,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return ocr.listar(estado, correspondenciaId, pagina, tamano);
  }

  /** Adjuntos de un oficio, indicando cuáles se pueden procesar y su procesamiento actual. */
  @GetMapping("/correspondencia/{correspondenciaId}/adjuntos")
  public List<AdjuntoProcesable> adjuntos(@PathVariable long correspondenciaId) {
    return ocr.adjuntos(correspondenciaId);
  }

  @PostMapping("/procesamientos")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public Resumen solicitar(
      @Valid @RequestBody SolicitudProcesamiento solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return ocr.solicitar(solicitud, actor, request.getRemoteAddr());
  }

  @GetMapping("/procesamientos/{id}")
  public Detalle detalle(@PathVariable long id) {
    return ocr.detalle(id);
  }

  @PostMapping("/procesamientos/{id}/correcciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Detalle corregir(
      @PathVariable long id,
      @Valid @RequestBody SolicitudCorreccion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return ocr.corregir(id, solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/procesamientos/{id}/validacion")
  public Detalle validar(
      @PathVariable long id,
      @Valid @RequestBody SolicitudValidacion solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return ocr.validar(id, solicitud, actor, request.getRemoteAddr());
  }
}
