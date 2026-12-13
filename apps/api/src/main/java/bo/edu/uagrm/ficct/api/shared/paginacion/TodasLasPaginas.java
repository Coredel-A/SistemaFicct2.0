package bo.edu.uagrm.ficct.api.shared.paginacion;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

/** Recorre un listado paginado completo, para cálculos que necesitan todos sus elementos. */
public final class TodasLasPaginas {

  public static final int TAMANO = Pagina.TAMANO_MAXIMO;

  private TodasLasPaginas() {}

  /** {@code pedir} devuelve la página indicada con {@link #TAMANO} elementos como máximo. */
  public static <P, T> List<T> de(IntFunction<P> pedir, Function<P, List<T>> elementosDe) {
    List<T> todos = new ArrayList<>();
    List<T> pagina;
    int numero = 0;
    do {
      pagina = elementosDe.apply(pedir.apply(numero++));
      todos.addAll(pagina);
    } while (pagina.size() == TAMANO);
    return todos;
  }
}
