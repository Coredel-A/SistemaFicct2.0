package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * La migración V3 es no destructiva: una base con datos de V2 (incluidos oficios sin los campos
 * mínimos provisionales) migra sin perder ni alterar registros. Datos ficticios.
 */
class MigracionV3Tests {

  @Test
  void migra_una_base_con_registros_de_v2_sin_alterarlos() throws Exception {
    try (PostgreSQLContainer postgres =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))) {
      postgres.start();
      Flyway hastaV2 =
          Flyway.configure()
              .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
              .target("2")
              .load();
      hastaV2.migrate();

      try (Connection c =
              DriverManager.getConnection(
                  postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
          Statement st = c.createStatement()) {
        st.execute(
            """
            INSERT INTO usuarios (nombre_usuario, nombre_completo, perfil, hash_contrasena, activo,
              creado_en)
            VALUES ('autor-ficticio', 'Persona ficticia', 'SECRETARIA', '{bcrypt}x', TRUE, now())
            """);
        // Registro de V2 solo con el tipo (permitido antes de la base provisional).
        st.execute(
            """
            INSERT INTO correspondencia (tipo, creado_en, creado_por_id)
            SELECT 'RECIBIDA', '2026-12-07T12:00:00Z', id FROM usuarios
            """);
        st.execute(
            """
            INSERT INTO correspondencia_actuacion (correspondencia_id, tipo, registrado_en,
              registrado_por_id)
            SELECT c.id, 'REGISTRO', c.creado_en, c.creado_por_id FROM correspondencia c
            """);

        Flyway.configure()
            .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
            .load()
            .migrate();

        try (ResultSet rs =
            st.executeQuery(
                """
                SELECT tipo, asunto, creado_en, version, anulada_en, responsable_id,
                  (SELECT count(*) FROM correspondencia_actuacion) AS actuaciones
                FROM correspondencia
                """)) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getString("tipo")).isEqualTo("RECIBIDA");
          assertThat(rs.getString("asunto")).isNull();
          assertThat(rs.getTimestamp("creado_en").toInstant()).hasToString("2026-12-07T12:00:00Z");
          assertThat(rs.getLong("version")).isZero();
          assertThat(rs.getObject("anulada_en")).isNull();
          assertThat(rs.getObject("responsable_id")).isNull();
          assertThat(rs.getLong("actuaciones")).isOne();
          assertThat(rs.next()).isFalse();
        }
        // Tras V3, los metadatos siguen protegidos fuera de una corrección autorizada.
        assertThatThrownBy(() -> st.execute("UPDATE correspondencia SET asunto = 'x'"))
            .hasMessageContaining("solo cambian mediante una corrección");
      }
    }
  }
}
