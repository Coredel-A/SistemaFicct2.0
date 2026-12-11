package bo.edu.uagrm.ficct.api.cobertura;

import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.Cobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.DetalleCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.EstadoCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.NuevaCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.NuevoEstado;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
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

/** Cobertura docente. Sin modificación ni borrado: los cambios son eventos de estado. */
@RestController
public class CoberturaController {

  private final CoberturaService coberturas;

  public CoberturaController(CoberturaService coberturas) {
    this.coberturas = coberturas;
  }

  @GetMapping("/api/coberturas")
  public Pagina<Cobertura> listar(
      @RequestParam(required = false) EstadoCobertura estado,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return coberturas.listar(estado, pagina, tamano);
  }

  @GetMapping("/api/coberturas/{id}")
  public DetalleCobertura detalle(@PathVariable long id) {
    return coberturas.detalle(id);
  }

  @PostMapping("/api/coberturas")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleCobertura registrar(
      @Valid @RequestBody NuevaCobertura datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return coberturas.registrar(datos, actor, request.getRemoteAddr());
  }

  @PostMapping(
      value = "/api/coberturas/{id}/estado",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleCobertura cambiarEstado(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevoEstado datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return coberturas.cambiarEstado(id, datos, documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/coberturas/{id}/documentos/{documentoId}")
  public ResponseEntity<InputStreamResource> documento(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(
        coberturas.documento(id, documentoId, actor, request.getRemoteAddr()));
  }
}
