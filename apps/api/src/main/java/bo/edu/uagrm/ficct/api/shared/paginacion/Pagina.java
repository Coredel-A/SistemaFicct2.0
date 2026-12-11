package bo.edu.uagrm.ficct.api.shared.paginacion;

import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.util.List;

/**
 * Página de resultados de un listado. {@code pagina} empieza en 0 y {@code total} cuenta todos los
 * elementos que cumplen el filtro, no solo los de esta página.
 */
public record Pagina<T>(List<T> elementos, int pagina, int tamano, long total) {

  public static final int TAMANO_PREDETERMINADO = 20;
  public static final int TAMANO_MAXIMO = 100;

  /** Rechaza una página negativa o un tamaño fuera de 1–{@value #TAMANO_MAXIMO}. */
  public static void validar(int pagina, int tamano) {
    if (pagina < 0 || tamano < 1 || tamano > TAMANO_MAXIMO) {
      throw ErrorOperacion.datosInvalidos(
          "PAGINACION_INVALIDA",
          "La página debe ser 0 o mayor y el tamaño entre 1 y " + TAMANO_MAXIMO + ".");
    }
  }
}
