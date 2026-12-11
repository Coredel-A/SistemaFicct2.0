package bo.edu.uagrm.ficct.api.oferta;

import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.DetalleOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Modalidad;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.NuevaOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.NuevoDocumento;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.ResumenOferta;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.NuevoEstado;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Oferta académica por periodo (Incremento 4, MOD-06). Consulta, registro de versiones completas,
 * sus estados y sus documentos: no hay modificación, borrado ni publicación.
 */
@RestController
public class OfertaController {

  private final OfertaService ofertas;

  public OfertaController(OfertaService ofertas) {
    this.ofertas = ofertas;
  }

  @GetMapping("/api/ofertas")
  public Pagina<ResumenOferta> listar(
      @RequestParam(required = false) String carrera,
      @RequestParam(required = false) String periodo,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return ofertas.listar(carrera, periodo, pagina, tamano);
  }

  @GetMapping("/api/ofertas/modalidades")
  public List<Modalidad> modalidades() {
    return ofertas.modalidades();
  }

  @GetMapping("/api/ofertas/{id}")
  public DetalleOferta detalle(@PathVariable long id) {
    return ofertas.detalle(id);
  }

  @PostMapping("/api/ofertas")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleOferta registrar(
      @Valid @RequestBody NuevaOferta datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return ofertas.registrar(datos, actor, request.getRemoteAddr());
  }

  @PostMapping(value = "/api/ofertas/{id}/estado", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleOferta cambiarEstado(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevoEstado datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return ofertas.cambiarEstado(id, datos, documento, actor, request.getRemoteAddr());
  }

  @PostMapping(
      value = "/api/ofertas/{id}/documentos",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleOferta agregarDocumento(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevoDocumento datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return ofertas.agregarDocumento(id, datos.tipo(), documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/ofertas/{id}/documentos/{documentoId}")
  public ResponseEntity<InputStreamResource> documento(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(
        ofertas.documento(id, documentoId, actor, request.getRemoteAddr()));
  }
}
