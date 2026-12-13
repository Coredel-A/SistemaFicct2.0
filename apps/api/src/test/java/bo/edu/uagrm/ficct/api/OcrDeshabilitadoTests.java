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

/**
 * RNF-10 (FEAT-DOC-001): con el OCR deshabilitado (valor por defecto) la solicitud se rechaza con
 * un mensaje claro y la gestión manual del oficio y su original sigue disponible.
 */
class OcrDeshabilitadoTests extends PruebaIntegracionApi {

  @Test
  void sin_ocr_la_solicitud_se_rechaza_y_la_gestion_manual_continua() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    String oficio =
        mvc.perform(
                post("/api/correspondencia")
                    .session(sesion)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(cuerpo(oficioMinimo("RECIBIDA", "Sin OCR"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long id = json.readTree(oficio).get("id").asLong();
    byte[] original = ArchivosDePrueba.png();
    String adjunto =
        mvc.perform(
                multipart("/api/correspondencia/" + id + "/adjuntos")
                    .file(new MockMultipartFile("archivo", "sin-ocr.png", "image/png", original))
                    .session(sesion)
                    .with(csrf()))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long adjuntoId = json.readTree(adjunto).get("id").asLong();

    mvc.perform(get("/api/ocr/configuracion").session(sesion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.habilitado").value(false));
    mvc.perform(
            post("/api/ocr/procesamientos")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("correspondenciaId", id, "adjuntoId", adjuntoId))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("OCR_NO_DISPONIBLE"));
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM ocr_procesamiento WHERE adjunto_id = ?",
                Integer.class,
                adjuntoId))
        .isZero();

    byte[] descargado =
        mvc.perform(
                get("/api/correspondencia/" + id + "/adjuntos/" + adjuntoId + "/contenido")
                    .session(sesion))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    assertThat(descargado).isEqualTo(original);
  }
}
