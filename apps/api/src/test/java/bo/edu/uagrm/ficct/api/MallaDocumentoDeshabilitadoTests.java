package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;

/**
 * Valor por defecto (DEC-T-002): sin habilitación explícita de cargas no se registra una versión de
 * malla, porque exige su documento fuente. Datos ficticios.
 */
@TestPropertySource(properties = "ficct.adjuntos.carga-habilitada=false")
class MallaDocumentoDeshabilitadoTests extends PruebaIntegracionApi {

  @Test
  void sin_carga_habilitada_no_se_registra_la_version_y_se_informa_con_claridad() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String carrera = nombreUnico("PRB");
    Map<String, Object> datos =
        Map.of(
            "carreraCodigo",
            carrera,
            "carreraNombre",
            "Carrera ficticia",
            "duracionAnios",
            1,
            "cantidadSemestres",
            2,
            "materias",
            List.of(
                Map.of(
                    "sigla",
                    "PRB-101",
                    "nombre",
                    "Materia ficticia",
                    "semestre",
                    1,
                    "electiva",
                    false)));
    mvc.perform(
            multipart("/api/mallas")
                .file(
                    new MockMultipartFile(
                        "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()))
                .file(
                    new MockMultipartFile(
                        "documento", "resolucion.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(director)
                .with(csrf()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CARGA_DESHABILITADA"));
    mvc.perform(get("/api/mallas/configuracion-documento").session(director))
        .andExpect(jsonPath("$.cargaHabilitada").value(false));
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM malla_version WHERE carrera_codigo = upper(?)",
                Long.class,
                carrera))
        .isZero();
  }
}
