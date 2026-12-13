package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 7, MOD-16: un sistema recién instalado, sin ningún registro. Cada área debe decir que
 * no hay datos, sin fallar ni mostrar ceros. La propiedad solo fuerza un contexto, y con él una
 * base, que ninguna otra prueba usa.
 */
@TestPropertySource(properties = "ficct.prueba.base-vacia=true")
class ReportesSinDatosTests extends PruebaIntegracionApi {

  private JsonNode leer(MockHttpSession sesion, String ruta) throws Exception {
    return json.readTree(
        mvc.perform(get(ruta).session(sesion))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  @ParameterizedTest
  @ValueSource(strings = {"correspondencia", "tramites", "oferta", "poa", "eventos"})
  void sin_registros_no_hay_cifras(String area) throws Exception {
    for (Perfil perfil : Perfil.values()) {
      JsonNode r = leer(sesionDe(perfil), "/api/reportes/" + area);
      assertThat(r.get("sinRegistros").asBoolean()).isTrue();
      assertThat(r.get("actualizadoEn").isNull()).isTrue();
      assertThat(r.get("periodo").asString()).isNotBlank();
      for (JsonNode c : r.get("cifras")) {
        assertThat(c.get("valor").isNull()).as(c.get("clave").asString()).isTrue();
      }
    }
  }

  @Test
  void las_opciones_y_las_alertas_tambien_responden() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    assertThat(leer(sesion, "/api/reportes/opciones").get("areas")).hasSize(6);
    assertThat(leer(sesion, "/api/alertas").get("alertas")).isEmpty();
    assertThat(leer(sesion, "/api/reportes/estimaciones").get("disponible").asBoolean()).isFalse();
  }
}
