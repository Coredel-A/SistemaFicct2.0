package bo.edu.uagrm.ficct.api.web;

import java.util.List;
import org.springframework.http.HttpStatus;

/** Error de negocio con código estable para el cliente y su estado HTTP. */
public class ErrorOperacion extends RuntimeException {

  private final HttpStatus estado;
  private final String codigo;
  private final List<String> detalles;

  public ErrorOperacion(HttpStatus estado, String codigo, String mensaje) {
    this(estado, codigo, mensaje, List.of());
  }

  public ErrorOperacion(HttpStatus estado, String codigo, String mensaje, List<String> detalles) {
    super(mensaje);
    this.estado = estado;
    this.codigo = codigo;
    this.detalles = List.copyOf(detalles);
  }

  public static ErrorOperacion datosInvalidos(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.BAD_REQUEST, codigo, mensaje);
  }

  public static ErrorOperacion noEncontrado(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.NOT_FOUND, codigo, mensaje);
  }

  public static ErrorOperacion conflicto(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.CONFLICT, codigo, mensaje);
  }

  public HttpStatus estado() {
    return estado;
  }

  public String codigo() {
    return codigo;
  }

  public List<String> detalles() {
    return detalles;
  }
}
