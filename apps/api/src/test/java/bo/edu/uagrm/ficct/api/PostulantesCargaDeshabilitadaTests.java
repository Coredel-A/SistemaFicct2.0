package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * Valor por defecto (DEC-T-002): sin habilitación explícita de cargas, la convocatoria se registra
 * pero la postulación no, porque exige adjuntar el CV. Datos ficticios.
 */
@TestPropertySource(properties = "ficct.adjuntos.carga-habilitada=false")
class PostulantesCargaDeshabilitadaTests extends PruebaIntegracionApi {

  @Test
  void sin_carga_habilitada_no_se_registra_la_postulacion() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    JsonNode convocatoria =
        json.readTree(
            mvc.perform(
                    post("/api/convocatorias-docentes")
                        .session(director)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            cuerpo(PostulantesDocentesTests.convocatoria(nombreUnico("Conv")))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    long convocatoriaId = convocatoria.path("convocatoria").path("id").asLong();
    mvc.perform(
            post("/api/convocatorias-docentes/" + convocatoriaId + "/estado")
                .session(director)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(java.util.Map.of("estado", "ABIERTA"))))
        .andExpect(status().isCreated());

    mvc.perform(
            PostulantesDocentesTests.peticionPostulacion(
                    convocatoriaId,
                    cuerpo(
                        PostulantesDocentesTests.postulacion("Postulante Ficticio", "2026-11-10")),
                    "cv.pdf",
                    ArchivosDePrueba.pdf())
                .session(director)
                .with(csrf()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CARGA_DESHABILITADA"));
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM postulacion_docente WHERE convocatoria_id = ?",
                Long.class,
                convocatoriaId))
        .isZero();
  }
}
