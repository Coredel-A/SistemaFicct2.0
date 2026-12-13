package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.malla.BorradorDtos.Borrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.Contenido;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.ResumenBorrador;
import bo.edu.uagrm.ficct.api.malla.MallaDtos.Persona;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Borradores de malla abiertos: los registrados o descartados se conservan sin mostrarse. */
@Repository
class BorradorRepositorio {

  private static final String ABIERTOS =
      """
      SELECT b.*, u.nombre_completo, v.numero FROM malla_borrador b
      JOIN usuarios u ON u.id = b.actualizado_por_id
      LEFT JOIN malla_version v ON v.id = b.basada_en_id
      WHERE b.registrada_como_id IS NULL AND b.descartado_en IS NULL
      """;

  private final NamedParameterJdbcTemplate jdbc;
  private final JsonMapper json;

  BorradorRepositorio(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  List<Borrador> abiertos() {
    return consultar(
        ABIERTOS + " ORDER BY b.actualizado_en DESC, b.id DESC", new MapSqlParameterSource());
  }

  Optional<Borrador> abierto(long id) {
    return consultar(ABIERTOS + " AND b.id = :id", new MapSqlParameterSource("id", id)).stream()
        .findFirst();
  }

  private List<Borrador> consultar(String sql, MapSqlParameterSource parametros) {
    return jdbc.query(
        sql,
        parametros,
        (rs, n) -> {
          Contenido c = json.readValue(rs.getString("contenido"), Contenido.class);
          return new Borrador(
              new ResumenBorrador(
                  rs.getLong("id"),
                  rs.getInt("version"),
                  c.carreraNombre(),
                  c.planCodigo(),
                  c.materias().size(),
                  rs.getObject("basada_en_id", Long.class),
                  rs.getObject("numero", Integer.class),
                  rs.getTimestamp("actualizado_en").toInstant(),
                  new Persona(rs.getLong("actualizado_por_id"), rs.getString("nombre_completo"))),
              c);
        });
  }

  long insertar(Contenido contenido, Long basadaEnId, Instant en, long porId) {
    return jdbc.queryForObject(
        """
        INSERT INTO malla_borrador (contenido, basada_en_id, creado_en, creado_por_id,
          actualizado_en, actualizado_por_id)
        VALUES (CAST(:contenido AS jsonb), :base, :en, :por, :en, :por) RETURNING id
        """,
        datos(contenido, en, porId).addValue("base", basadaEnId),
        Long.class);
  }

  /** Falso si el borrador ya no está abierto o alguien guardó otra versión antes. */
  boolean actualizar(long id, int version, Contenido contenido, Instant en, long porId) {
    return jdbc.update(
            """
            UPDATE malla_borrador SET contenido = CAST(:contenido AS jsonb), version = version + 1,
              actualizado_en = :en, actualizado_por_id = :por
            WHERE id = :id AND version = :version AND registrada_como_id IS NULL
              AND descartado_en IS NULL
            """,
            datos(contenido, en, porId).addValue("id", id).addValue("version", version))
        == 1;
  }

  boolean descartar(long id, Instant en) {
    return jdbc.update(
            """
            UPDATE malla_borrador SET descartado_en = :en
            WHERE id = :id AND registrada_como_id IS NULL AND descartado_en IS NULL
            """,
            new MapSqlParameterSource("id", id).addValue("en", Timestamp.from(en)))
        == 1;
  }

  boolean registrada(long id, int version, long versionId) {
    return jdbc.update(
            """
            UPDATE malla_borrador SET registrada_como_id = :versionId
            WHERE id = :id AND version = :version AND registrada_como_id IS NULL
              AND descartado_en IS NULL
            """,
            new MapSqlParameterSource("id", id)
                .addValue("version", version)
                .addValue("versionId", versionId))
        == 1;
  }

  private MapSqlParameterSource datos(Contenido contenido, Instant en, long porId) {
    return new MapSqlParameterSource("contenido", json.writeValueAsString(contenido))
        .addValue("en", Timestamp.from(en))
        .addValue("por", porId);
  }
}
