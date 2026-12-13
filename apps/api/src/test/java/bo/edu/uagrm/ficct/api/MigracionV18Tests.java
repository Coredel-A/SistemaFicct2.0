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
 * La migración V18 (FEAT-SOL-001 v0.2) conserva las solicitudes anteriores, incluido un caso
 * especial con PPA, y no reemplaza una lista de requisitos ya registrada. Datos ficticios.
 */
class MigracionV18Tests {

  @Test
  void conserva_las_solicitudes_y_los_requisitos_registrados() throws Exception {
    try (PostgreSQLContainer postgres =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))) {
      postgres.start();
      migrar(postgres, "17");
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
            INSERT INTO requisitos_version (tipo_tramite, numero, fuente, vigente_desde,
              registrado_en, registrado_por_id)
            SELECT 'TRASPASO', 1, 'Fuente ficticia', '2026-12-01', now(), id FROM usuarios
            """);
        st.execute(
            """
            INSERT INTO solicitud (tipo_tramite, estudiante_nombre, periodo, fecha_recepcion, ppa,
              creado_en, creado_por_id)
            SELECT 'CASO_ESPECIAL_ACADEMICO', 'Estudiante ficticio', '2027-1', '2026-12-08', 48.5,
              now(), id FROM usuarios
            """);
        st.execute(
            """
            INSERT INTO solicitud_actuacion (solicitud_id, tipo, registrado_en, registrado_por_id)
            SELECT id, 'REGISTRO', creado_en, creado_por_id FROM solicitud
            """);

        migrar(postgres, "18");

        try (ResultSet rs =
            st.executeQuery(
                """
                SELECT ppa, version, anulada_en, requisitos_version_id, procedencia,
                  (SELECT count(*) FROM solicitud_actuacion) AS actuaciones,
                  (SELECT count(*) FROM requisitos_version WHERE tipo_tramite = 'TRASPASO')
                    AS traspaso,
                  (SELECT count(*) FROM requisitos_version) AS listas,
                  (SELECT count(*) FROM tipo_tramite WHERE NOT habilitado) AS deshabilitados
                FROM solicitud
                """)) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getBigDecimal("ppa")).isEqualByComparingTo("48.5");
          assertThat(rs.getInt("version")).isOne();
          assertThat(rs.getObject("anulada_en")).isNull();
          // No se le asigna después una lista que no tenía al recibirse.
          assertThat(rs.getObject("requisitos_version_id")).isNull();
          assertThat(rs.getInt("actuaciones")).isOne();
          assertThat(rs.getInt("traspaso")).isOne();
          assertThat(rs.getInt("listas")).isEqualTo(7);
          assertThat(rs.getInt("deshabilitados")).isZero();
        }
      }
    }
  }

  private static void migrar(PostgreSQLContainer postgres, String hasta) {
    Flyway.configure()
        .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
        .target(hasta)
        .load()
        .migrate();
  }
}
