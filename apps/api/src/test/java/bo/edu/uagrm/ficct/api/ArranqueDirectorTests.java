package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.type;

import bo.edu.uagrm.ficct.api.cuentas.ArranqueDirectorService;
import bo.edu.uagrm.ficct.api.cuentas.CuentaException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/**
 * DEC-T-004: creación de la primera cuenta Director. Usa un contexto (y una base de datos) propio
 * para partir sin ninguna cuenta Director.
 */
@TestPropertySource(properties = "ficct.prueba.contexto=arranque-director")
class ArranqueDirectorTests extends PruebaIntegracionApi {

  @Autowired ArranqueDirectorService arranque;

  @Test
  void elArranqueCreaUnUnicoDirectorYNoPuedeRepetirse() throws Exception {
    assertThat(jdbc.queryForObject("SELECT count(*) FROM usuarios", Long.class)).isZero();

    // Contraseña que no cumple la política: no se crea nada.
    assertThatThrownBy(() -> arranque.crearPrimerDirector("director", "Persona ficticia", "corta"))
        .asInstanceOf(type(CuentaException.class))
        .extracting(CuentaException::codigo)
        .isEqualTo("CONTRASENA_NO_VALIDA");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM usuarios", Long.class)).isZero();

    long id = arranque.crearPrimerDirector("Director", "Persona ficticia", CONTRASENA);

    Map<String, Object> fila = jdbc.queryForMap("SELECT * FROM usuarios WHERE id = ?", id);
    assertThat(fila.get("nombre_usuario")).isEqualTo("director");
    assertThat(fila.get("perfil")).isEqualTo("DIRECTOR");
    assertThat(fila.get("activo")).isEqualTo(true);
    assertThat((String) fila.get("hash_contrasena"))
        .startsWith("{bcrypt}")
        .doesNotContain(CONTRASENA);
    assertThat(auditoriaDe("ARRANQUE_DIRECTOR", id)).hasSize(1);
    assertThat(bitacoraCompleta()).doesNotContain(CONTRASENA);

    assertThat(intentarInicio("director", CONTRASENA).getResponse().getStatus()).isEqualTo(200);

    assertThatThrownBy(
            () -> arranque.crearPrimerDirector("segundo", "Otra persona ficticia", CONTRASENA))
        .asInstanceOf(type(CuentaException.class))
        .extracting(CuentaException::codigo)
        .isEqualTo("DIRECTOR_YA_EXISTE");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM usuarios WHERE perfil = 'DIRECTOR'", Long.class))
        .isEqualTo(1);
  }
}
