package bo.edu.uagrm.ficct.api.shared.paginacion;

import java.util.List;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** Ejecuta un listado SQL por páginas: cuenta el total y trae solo la página pedida. */
public final class ConsultaPaginada {

  private ConsultaPaginada() {}

  /**
   * @param sql consulta con sus filtros, sin {@code ORDER BY} ni {@code LIMIT}
   * @param orden cláusula de orden completa (por ejemplo {@code " ORDER BY x.id DESC"}); debe ser
   *     total para que las páginas no se solapen
   */
  public static <T> Pagina<T> ejecutar(
      NamedParameterJdbcTemplate jdbc,
      String sql,
      String orden,
      MapSqlParameterSource parametros,
      RowMapper<T> mapeo,
      int pagina,
      int tamano) {
    Pagina.validar(pagina, tamano);
    Long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM (" + sql + ") AS listado", parametros, Long.class);
    MapSqlParameterSource conLimite =
        new MapSqlParameterSource(parametros.getValues())
            .addValue("limitePagina", tamano)
            .addValue("desplazamientoPagina", (long) pagina * tamano);
    List<T> elementos =
        jdbc.query(
            sql + orden + " LIMIT :limitePagina OFFSET :desplazamientoPagina", conLimite, mapeo);
    return new Pagina<>(elementos, pagina, tamano, total == null ? 0 : total);
  }
}
