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
 * V19 sobre una base con fechas de recepción: cada trámite y periodo con fechas propias pasa a ser
 * una temporada, sin perder registros. Datos ficticios.
 */
class MigracionV19Tests {

  @Test
  void las_fechas_de_un_tramite_pasan_a_ser_su_temporada() throws Exception {
    try (PostgreSQLContainer postgres =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))) {
      postgres.start();
      migrar(postgres, "18");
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
            INSERT INTO ventana_recepcion (periodo, tipo_tramite, clase, desde, hasta, documento,
              autoridad, registrado_en, registrado_por_id)
            SELECT '2027-1', v.tipo, v.clase, '2026-12-01', v.hasta::date, 'Documento ficticio',
              'Autoridad ficticia', now(), u.id
            FROM usuarios u, (VALUES ('TRASPASO', 'APERTURA', '2026-12-10'),
              ('TRASPASO', 'AMPLIACION', '2026-12-20'), (NULL, 'APERTURA', '2026-12-15'))
              AS v (tipo, clase, hasta)
            """);

        migrar(postgres, "19");

        try (ResultSet rs =
            st.executeQuery(
                """
                SELECT tipo_tramite, periodo, (SELECT count(*) FROM temporada_tramite) AS temporadas,
                  (SELECT count(*) FROM ventana_recepcion) AS fechas
                FROM temporada_tramite
                """)) {
          assertThat(rs.next()).isTrue();
          assertThat(rs.getString("tipo_tramite")).isEqualTo("TRASPASO");
          assertThat(rs.getString("periodo")).isEqualTo("2027-1");
          assertThat(rs.getInt("temporadas")).isOne();
          assertThat(rs.getInt("fechas")).isEqualTo(3);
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
