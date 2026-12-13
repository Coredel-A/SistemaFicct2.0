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
 * La migración V4 (solicitudes y casos especiales) es aditiva: una base con cuentas,
 * correspondencia e historial de V3 migra sin perder ni alterar registros, y deja el límite
 * provisional de materias inicial con su motivo. Datos ficticios.
 */
class MigracionV4Tests {

  @Test
  void migra_una_base_con_datos_de_v3_sin_alterarlos() throws Exception {
    try (PostgreSQLContainer postgres =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))) {
      postgres.start();
      Flyway.configure()
          .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
          .target("3")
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
            INSERT INTO correspondencia_actuacion (correspondencia_id, tipo, registrado_en,
              registrado_por_id)
            SELECT c.id, 'REGISTRO', c.creado_en, c.creado_por_id FROM correspondencia c
            """);

        Flyway.configure()
            .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
            .target("4")
            .load()
            .migrate();

        try (ResultSet rs =
            st.executeQuery(
                """
                SELECT (SELECT count(*) FROM usuarios) AS usuarios,
                  (SELECT count(*) FROM correspondencia WHERE asunto = 'Asunto ficticio') AS oficios,
                  (SELECT count(*) FROM correspondencia_actuacion) AS actuaciones,
                  (SELECT count(*) FROM solicitud) AS solicitudes
                """)) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getLong("usuarios")).isOne();
          assertThat(rs.getLong("oficios")).isOne();
          assertThat(rs.getLong("actuaciones")).isOne();
          assertThat(rs.getLong("solicitudes")).isZero();
        }
        try (ResultSet rs =
            st.executeQuery(
                """
                SELECT valor, vigente_desde, motivo, registrado_por_id FROM parametro_historial
                WHERE clave = 'CASOS_ESPECIALES_LIMITE_MATERIAS'
                """)) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getInt("valor")).isEqualTo(5);
          assertThat(rs.getString("motivo")).contains("DEC-F-003");
          assertThat(rs.getObject("registrado_por_id")).isNull();
          assertThat(rs.next()).isFalse();
        }
        try (ResultSet rs =
            st.executeQuery(
                "SELECT habilitado FROM tipo_tramite WHERE codigo = 'EXENCION_CUP_PSA'")) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getBoolean("habilitado")).isFalse();
        }
      }
    }
  }
}
