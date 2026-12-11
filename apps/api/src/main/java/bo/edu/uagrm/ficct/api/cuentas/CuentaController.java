package bo.edu.uagrm.ficct.api.cuentas;

import bo.edu.uagrm.ficct.api.cuentas.CuentaDtos.CuentaResumen;
import bo.edu.uagrm.ficct.api.cuentas.CuentaDtos.SolicitudCrearCuenta;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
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

/** Administración de cuentas (CU-02). Sin operación de borrado. */
@RestController
@RequestMapping("/api/cuentas")
public class CuentaController {

  private final CuentaService cuentas;

  public CuentaController(CuentaService cuentas) {
    this.cuentas = cuentas;
  }

  @GetMapping
  public Pagina<CuentaResumen> listar(
      @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano) {
    return cuentas.listar(pagina, tamano);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public CuentaResumen crear(
      @Valid @RequestBody SolicitudCrearCuenta solicitud,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return cuentas.crear(solicitud, actor, request.getRemoteAddr());
  }

  @PostMapping("/{id}/desactivacion")
  public CuentaResumen desactivar(
      @PathVariable long id,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return cuentas.desactivar(id, actor, request.getRemoteAddr());
  }
}
