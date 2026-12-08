package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** RF-03, RNF-06: la bitácora es de solo inserción y no admite secretos. */
class BitacoraAuditoriaTests extends PruebaIntegracionApi {

  @Autowired RegistroAuditoria registro;

  private long registrarEventoDePrueba() {
    registro.registrar(
        EventoAuditoria.de(AccionAuditoria.ACCESO_DENEGADO, ResultadoAuditoria.DENEGADO)
            .detalle("ruta", "/prueba/" + nombreUnico("x"))
            .construir());
    return jdbc.queryForObject("SELECT max(id) FROM bitacora_auditoria", Long.class);
  }

  @Test
  void laBitacoraRechazaModificaciones() {
    long id = registrarEventoDePrueba();

    assertThatThrownBy(
            () -> jdbc.update("UPDATE bitacora_auditoria SET resultado = 'EXITO' WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThat(
            jdbc.queryForObject(
                "SELECT resultado FROM bitacora_auditoria WHERE id = ?", String.class, id))
        .isEqualTo("DENEGADO");
  }

  @Test
  void laBitacoraRechazaBorradosYVaciado() {
    long id = registrarEventoDePrueba();

    assertThatThrownBy(() -> jdbc.update("DELETE FROM bitacora_auditoria WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.execute("TRUNCATE bitacora_auditoria"))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_auditoria WHERE id = ?", Long.class, id))
        .isEqualTo(1);
  }

  @Test
  void elComponenteDeAuditoriaSoloOfreceRegistrar() {
    String[] metodosPublicos =
        Arrays.stream(RegistroAuditoria.class.getDeclaredMethods())
            .filter(m -> Modifier.isPublic(m.getModifiers()))
            .map(Method::getName)
            .toArray(String[]::new);

    assertThat(metodosPublicos).containsExactly("registrar");
  }

  @ParameterizedTest
  @ValueSource(strings = {"contrasena", "password", "nuevaContraseña", "token", "secreto", "hash"})
  void elDetalleNoAdmiteClavesSensibles(String clave) {
    assertThatThrownBy(() ->
            EventoAuditoria.de(AccionAuditoria.CUENTA_CREADA, ResultadoAuditoria.EXITO)
                .detalle(clave, "valor")
                .construir())
        .isInstanceOf(IllegalArgumentException.class);
  }
}
