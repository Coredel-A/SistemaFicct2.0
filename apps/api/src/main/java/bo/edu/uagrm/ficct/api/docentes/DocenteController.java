package bo.edu.uagrm.ficct.api.docentes;

import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.DetalleDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.EstadoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.NuevaVigencia;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.NuevoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.NuevosDatos;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.ResumenDocente;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Directorio mínimo de docentes activos (Incremento 4, MOD-09). Sin modificación ni borrado: los
 * cambios de estado se agregan al historial de vigencias.
 */
@RestController
public class DocenteController {

  private final DocenteService docentes;

  public DocenteController(DocenteService docentes) {
    this.docentes = docentes;
  }

  @GetMapping("/api/docentes")
  public Pagina<ResumenDocente> listar(
      @RequestParam(required = false) EstadoDocente estado,
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) List<Long> ids,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return docentes.listar(estado, texto, ids, pagina, tamano);
  }

  @GetMapping("/api/docentes/{id}")
  public DetalleDocente detalle(@PathVariable long id) {
    return docentes.detalle(id);
  }

  @PostMapping("/api/docentes")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleDocente registrar(
      @Valid @RequestBody NuevoDocente datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return docentes.registrar(datos, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/docentes/{id}/vigencias")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleDocente registrarVigencia(
      @PathVariable long id,
      @Valid @RequestBody NuevaVigencia datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return docentes.registrarVigencia(id, datos, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/docentes/{id}/datos")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleDocente registrarDatos(
      @PathVariable long id,
      @Valid @RequestBody NuevosDatos datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return docentes.registrarDatos(id, datos, actor, request.getRemoteAddr());
  }
}
