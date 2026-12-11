package bo.edu.uagrm.ficct.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Alcance de la malla (definición del 2026-12-11): solo Ingeniería en Sistemas con los planes 187-3
 * y 187-4. La restricción es configurable; aquí se usa un código de carrera ficticio para no
 * interferir con otras pruebas.
 */
@TestPropertySource(
    properties = {
      "ficct.malla.carrera-codigo=ALC",
      "ficct.malla.carrera-nombre=Carrera ficticia restringida",
      "ficct.malla.planes=187-3,187-4"
    })
class AlcanceMallaTests extends PruebaIntegracionApi {

  private ResultActions registrar(MockHttpSession sesion, String carrera, String plan)
      throws Exception {
    Map<String, Object> datos = new HashMap<>();
    datos.put("carreraCodigo", carrera);
    datos.put("carreraNombre", "Carrera ficticia");
    datos.put("planCodigo", plan);
    datos.put("duracionAnios", 5);
    datos.put("cantidadSemestres", 10);
    datos.put(
        "materias",
        new ArrayList<>(
            List.of(
                Map.of(
                    "sigla",
                    "ALC-101",
                    "nombre",
                    "Materia ficticia",
                    "semestre",
                    1,
                    "electiva",
                    false))));
    return mvc.perform(
        multipart("/api/mallas")
            .file(
                new MockMultipartFile(
                    "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()))
            .file(
                new MockMultipartFile(
                    "documento", "fuente.pdf", "application/pdf", ArchivosDePrueba.pdf()))
            .session(sesion)
            .with(csrf()));
  }

  @Test
  void solo_se_registran_la_carrera_y_los_planes_admitidos() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    mvc.perform(get("/api/mallas/alcance").session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.restringido").value(true))
        .andExpect(jsonPath("$.carreraCodigo").value("ALC"))
        .andExpect(jsonPath("$.planes[1]").value("187-4"));

    registrar(director, "OTRA", "187-3")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CARRERA_NO_HABILITADA"));
    registrar(director, "ALC", null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PLAN_NO_HABILITADO"));
    registrar(director, "ALC", "187-9")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PLAN_NO_HABILITADO"));
    registrar(director, "alc", "187-4").andExpect(status().isCreated());
  }
}
