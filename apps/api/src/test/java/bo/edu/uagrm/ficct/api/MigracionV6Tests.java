package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * La migración V6 (duración y documento fuente de la malla) es aditiva: una versión registrada con
 * V5 conserva sus datos y su fuente de texto, y queda sin duración ni documento. Datos ficticios.
 */
class MigracionV6Tests {

  @Test
  void una_version_de_v5_se_conserva_sin_duracion_ni_documento() throws Exception {
    try (PostgreSQLContainer postgres =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))) {
      postgres.start();
      Flyway.configure()
          .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
          .target("5")
          .load()
          .migrate();

      try (Connection c =
              DriverManager.getConnection(
                  postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
          Statement st = c.createStatement()) {
        st.execute(
            """
            INSERT INTO usuarios (nombre_usuario, nombre_completo, perfil, hash_contrasena, activo,
              creado_en)
            VALUES ('autor-ficticio', 'Persona ficticia', 'DIRECTOR', '{bcrypt}x', TRUE, now())
            """);
        st.execute(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            SELECT 'PRB', 'Carrera ficticia', 1, 'Fuente ficticia de texto',
              '2026-12-09T12:00:00Z', id FROM usuarios
            """);
        st.execute(
            """
            INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
            SELECT id, 1, 'PRB-101', 'Materia ficticia', 1 FROM malla_version
            """);

        Flyway.configure()
            .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
            .load()
            .migrate();

        try (ResultSet rs =
            st.executeQuery(
                """
                SELECT v.fuente, v.duracion_anios, v.cantidad_semestres,
                  (SELECT count(*) FROM malla_materia) AS materias,
                  (SELECT count(*) FROM malla_documento) AS documentos
                FROM malla_version v
                """)) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getString("fuente")).isEqualTo("Fuente ficticia de texto");
          assertThat(rs.getObject("duracion_anios")).isNull();
          assertThat(rs.getObject("cantidad_semestres")).isNull();
          assertThat(rs.getLong("materias")).isOne();
          assertThat(rs.getLong("documentos")).isZero();
          assertThat(rs.next()).isFalse();
        }
      }
    }
  }
}
