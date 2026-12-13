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
 * La migración V5 (malla curricular, Incremento 4) es aditiva: una base con cuentas,
 * correspondencia y solicitudes de V4 migra sin perder ni alterar registros, y no carga ninguna
 * malla (la fuente oficial está pendiente, DEC-F-023). Datos ficticios.
 */
class MigracionV5Tests {

  @Test
  void migra_una_base_con_datos_de_v4_sin_alterarlos_ni_cargar_mallas() throws Exception {
    try (PostgreSQLContainer postgres =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))) {
      postgres.start();
      Flyway.configure()
          .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
          .target("4")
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
            VALUES ('autor-ficticio', 'Persona ficticia', 'SECRETARIA', '{bcrypt}x', TRUE, now())
            """);
        st.execute(
            """
            INSERT INTO correspondencia (tipo, asunto, fecha_recepcion, remitente, creado_en,
              creado_por_id)
            SELECT 'RECIBIDA', 'Asunto ficticio', '2026-12-05', 'Unidad ficticia',
              '2026-12-07T12:00:00Z', id FROM usuarios
            """);
        st.execute(
            """
            INSERT INTO solicitud (tipo_tramite, estudiante_nombre, periodo, fecha_recepcion,
              creado_en, creado_por_id)
            SELECT 'CAMBIO_CARRERA', 'Estudiante ficticio', '1-2027', '2026-12-05',
              '2026-12-07T12:00:00Z', id FROM usuarios
            """);

        Flyway.configure()
            .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
            .target("5")
            .load()
            .migrate();

        try (ResultSet rs =
            st.executeQuery(
                """
                SELECT (SELECT count(*) FROM usuarios) AS usuarios,
                  (SELECT count(*) FROM correspondencia WHERE asunto = 'Asunto ficticio') AS oficios,
                  (SELECT count(*) FROM solicitud WHERE estudiante_nombre = 'Estudiante ficticio')
                    AS solicitudes,
                  (SELECT count(*) FROM tipo_tramite) AS tipos,
                  (SELECT count(*) FROM malla_version) AS mallas,
                  (SELECT count(*) FROM malla_materia) AS materias
                """)) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getLong("usuarios")).isOne();
          assertThat(rs.getLong("oficios")).isOne();
          assertThat(rs.getLong("solicitudes")).isOne();
          assertThat(rs.getLong("tipos")).isEqualTo(6);
          assertThat(rs.getLong("mallas")).isZero();
          assertThat(rs.getLong("materias")).isZero();
        }
      }
    }
  }
}
