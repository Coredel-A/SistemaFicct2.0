package bo.edu.uagrm.ficct.api.reportes;

import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Area;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Estimaciones;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Filtro;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Opciones;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Reporte;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reportes, tablero y estado de las estimaciones (Incremento 7, MOD-16). Solo lectura. */
@RestController
public class ReportesController {

  private final ReportesService reportes;

  public ReportesController(ReportesService reportes) {
    this.reportes = reportes;
  }

  @GetMapping("/api/reportes/opciones")
  public Opciones opciones(@AuthenticationPrincipal UsuarioAutenticado actor) {
    return reportes.opciones(actor);
  }

  @GetMapping("/api/reportes/estimaciones")
  public Estimaciones estimaciones() {
    return reportes.estimaciones();
  }

  @GetMapping("/api/reportes/{area}")
  public Reporte reporte(
      @PathVariable String area,
      @RequestParam(required = false) LocalDate desde,
      @RequestParam(required = false) LocalDate hasta,
      @RequestParam(required = false) String periodo,
      @RequestParam(required = false) Integer gestion,
      @AuthenticationPrincipal UsuarioAutenticado actor) {
    return reportes.reporte(area(area), new Filtro(desde, hasta, periodo, gestion), actor);
  }

  @GetMapping("/api/reportes/{area}/csv")
  public ResponseEntity<byte[]> csv(
      @PathVariable String area,
      @RequestParam(required = false) LocalDate desde,
      @RequestParam(required = false) LocalDate hasta,
      @RequestParam(required = false) String periodo,
      @RequestParam(required = false) Integer gestion,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    Filtro filtro = new Filtro(desde, hasta, periodo, gestion);
    String csv = reportes.exportar(area(area), filtro, actor, request.getRemoteAddr());
    return ResponseEntity.ok()
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .cacheControl(CacheControl.noStore())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename("reporte-" + area + ".csv").build().toString())
        .body(csv.getBytes(StandardCharsets.UTF_8));
  }

  /** El área va en minúsculas en la dirección; otra forma no existe. */
  private static Area area(String valor) {
    return Arrays.stream(Area.values())
        .filter(a -> a.name().toLowerCase(Locale.ROOT).equals(valor))
        .findFirst()
        .orElseThrow(
            () -> ErrorOperacion.noEncontrado("REPORTE_NO_ENCONTRADO", "No existe ese reporte."));
  }
}
