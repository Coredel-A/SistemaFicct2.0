package bo.edu.uagrm.ficct.api.cuentas;

import java.util.List;

/** Error de negocio al administrar cuentas, con un código estable para el cliente. */
public class CuentaException extends RuntimeException {

  /** Tipo de error y su significado HTTP. */
  public enum Tipo {
    DATOS_INVALIDOS,
    NO_ENCONTRADA,
    CONFLICTO
  }

  private final Tipo tipo;
  private final String codigo;
  private final List<String> detalles;

  public CuentaException(Tipo tipo, String codigo, String mensaje) {
    this(tipo, codigo, mensaje, List.of());
  }

  public CuentaException(Tipo tipo, String codigo, String mensaje, List<String> detalles) {
    super(mensaje);
    this.tipo = tipo;
    this.codigo = codigo;
    this.detalles = List.copyOf(detalles);
  }

  public Tipo tipo() {
    return tipo;
  }

  public String codigo() {
    return codigo;
  }

  public List<String> detalles() {
    return detalles;
  }
}
