package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.malla.BorradorDtos.Borrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.CambioBorrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.LecturaMalla;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.NuevoBorrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.ResumenBorrador;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.DetalleVersion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Borradores de la malla y lectura de archivos para empezarlos. Solo el Director (DEC-F-023). */
@RestController
public class BorradorController {

  private final BorradorService borradores;
  private final LecturaMallaService lecturas;

  public BorradorController(BorradorService borradores, LecturaMallaService lecturas) {
    this.borradores = borradores;
    this.lecturas = lecturas;
  }

  /** Lee un archivo y devuelve lo reconocido. No guarda nada. */
  @PostMapping(path = "/api/mallas/lectura", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public LecturaMalla leer(
      @RequestPart("archivo") MultipartFile archivo,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return lecturas.leer(archivo, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/mallas/borradores")
  public List<ResumenBorrador> listar() {
    return borradores.listar();
  }

  @PostMapping("/api/mallas/borradores")
  @ResponseStatus(HttpStatus.CREATED)
  public Borrador crear(
      @Valid @RequestBody NuevoBorrador datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return borradores.crear(datos, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/mallas/borradores/{id}")
  public Borrador detalle(@PathVariable long id) {
    return borradores.detalle(id);
  }

  @PutMapping("/api/mallas/borradores/{id}")
  public Borrador guardar(
      @PathVariable long id,
      @Valid @RequestBody CambioBorrador datos,
      @AuthenticationPrincipal UsuarioAutenticado actor) {
    return borradores.guardar(id, datos, actor);
  }

  @PostMapping("/api/mallas/borradores/{id}/descarte")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void descartar(
      @PathVariable long id,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    borradores.descartar(id, actor, request.getRemoteAddr());
  }

  /** Registra el borrador como versión, con el documento fuente aprobado. */
  @PostMapping(
      path = "/api/mallas/borradores/{id}/registro",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleVersion registrar(
      @PathVariable long id,
      @RequestParam int version,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return borradores.registrar(id, version, documento, actor, request.getRemoteAddr());
  }
}
