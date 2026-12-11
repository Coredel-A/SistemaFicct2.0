package bo.edu.uagrm.ficct.api;

import static bo.edu.uagrm.ficct.api.MesasYCursosTests.documento;
import static bo.edu.uagrm.ficct.api.MesasYCursosTests.registro;
import static bo.edu.uagrm.ficct.api.MesasYCursosTests.sesion;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/**
 * Valor por defecto (DEC-T-002): sin habilitación explícita de cargas no se registra una mesa
 * extraordinaria ni un curso de verano, porque exigen su documento de autorización. La mesa
 * examinadora, que no lleva documento, sí se registra. Datos ficticios.
 */
@TestPropertySource(properties = "ficct.adjuntos.carga-habilitada=false")
class MesasDocumentoDeshabilitadoTests extends PruebaIntegracionApi {

  private ResultActions registrar(
      MockHttpSession sesion, Map<String, ?> datos, MockMultipartFile doc) throws Exception {
    MockMultipartHttpServletRequestBuilder peticion = multipart("/api/mesas-cursos");
    peticion.file(
        new MockMultipartFile(
            "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()));
    if (doc != null) {
      peticion.file(doc);
    }
    return mvc.perform(peticion.session(sesion).with(csrf()));
  }

  @Test
  void sin_carga_habilitada_no_se_registra_la_mesa_extraordinaria() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    long mallaId =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', 1, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            nombreUnico("PRB"),
            autor);
    jdbc.update(
        """
        INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
        VALUES (?, 1, 'PRB-101', 'Materia ficticia', 1)
        """,
        mallaId);
    List<Map<String, Object>> sesiones =
        List.of(sesion("PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of()));
    registrar(director, registro("MESA_EXTRAORDINARIA", mallaId, sesiones), documento())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CARGA_DESHABILITADA"));
    for (String tipo : List.of("MESA_EXAMINADORA", "CURSO_VERANO")) {
      registrar(director, registro(tipo, mallaId, sesiones), null).andExpect(status().isCreated());
    }
  }
}
