package bo.edu.uagrm.ficct.api.cartas;

import bo.edu.uagrm.ficct.api.cartas.CartasMesa.Carta;
import bo.edu.uagrm.ficct.api.cartas.CartasMesa.NuevaCarta;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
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

/** Cartas de estudiantes que piden mesa extraordinaria. Sin modificación ni borrado. */
@RestController
public class CartasMesaController {

  private final CartasMesa cartas;

  public CartasMesaController(CartasMesa cartas) {
    this.cartas = cartas;
  }

  @GetMapping("/api/cartas-mesa")
  public Pagina<Carta> listar(
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) LocalDate desde,
      @RequestParam(required = false) LocalDate hasta,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return cartas.listar(texto, desde, hasta, pagina, tamano);
  }

  @PostMapping(value = "/api/cartas-mesa", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public Carta registrar(
      @Valid @RequestPart("datos") NuevaCarta datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return cartas.registrar(datos, documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/cartas-mesa/{id}/documento")
  public ResponseEntity<InputStreamResource> documento(
      @PathVariable long id,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(cartas.documento(id, actor, request.getRemoteAddr()));
  }
}
