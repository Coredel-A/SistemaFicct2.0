package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;

/**
 * Valor por defecto (DEC-T-002): sin habilitación explícita no se aceptan cargas, mientras
 * retención y respaldos no estén aprobados. El registro de correspondencia sigue funcionando.
 */
@TestPropertySource(properties = "ficct.adjuntos.carga-habilitada=false")
class AdjuntosDeshabilitadosTests extends PruebaIntegracionApi {

  @Test
  void la_carga_se_rechaza_con_un_mensaje_claro_y_el_registro_sigue_disponible() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    String cuerpo =
        mvc.perform(
                post("/api/correspondencia")
                    .session(sesion)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(cuerpo(Map.of("tipo", "RECIBIDA"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long id = json.readTree(cuerpo).get("id").asLong();

    mvc.perform(
            multipart("/api/correspondencia/" + id + "/adjuntos")
                .file(
                    new MockMultipartFile(
                        "archivo", "oficio.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(sesion)
                .with(csrf()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CARGA_DESHABILITADA"));
    mvc.perform(get("/api/correspondencia/configuracion").session(sesion))
        .andExpect(jsonPath("$.cargaHabilitada").value(false));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM correspondencia_adjunto", Long.class))
        .isZero();
  }
}
