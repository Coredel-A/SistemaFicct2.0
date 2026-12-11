package bo.edu.uagrm.ficct.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

/**
 * Los listados principales (cuentas, docentes, mallas, oferta, mesas y cursos) se entregan por
 * páginas: devuelven solo la página pedida y el total de resultados. Datos ficticios.
 */
class PaginacionListadosTests extends PruebaIntegracionApi {

  private static final List<String> LISTADOS =
      List.of("/api/cuentas", "/api/docentes", "/api/mallas", "/api/ofertas", "/api/mesas-cursos");

  @Test
  void el_listado_devuelve_solo_la_pagina_pedida_con_el_total() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String prefijo = nombreUnico("Paginado ficticio");
    for (String sufijo : List.of("A", "B", "C")) {
      mvc.perform(
              post("/api/docentes")
                  .session(director)
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(cuerpo(DirectorioDocentesTests.docente(prefijo + " " + sufijo, null))))
          .andExpect(status().isCreated());
    }

    mvc.perform(
            get("/api/docentes")
                .param("texto", prefijo)
                .param("pagina", "0")
                .param("tamano", "2")
                .session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(3))
        .andExpect(jsonPath("$.pagina").value(0))
        .andExpect(jsonPath("$.tamano").value(2))
        .andExpect(jsonPath("$.elementos.length()").value(2))
        .andExpect(jsonPath("$.elementos[0].nombreCompleto").value(prefijo + " A"))
        .andExpect(jsonPath("$.elementos[1].nombreCompleto").value(prefijo + " B"));
    mvc.perform(
            get("/api/docentes")
                .param("texto", prefijo)
                .param("pagina", "1")
                .param("tamano", "2")
                .session(director))
        .andExpect(jsonPath("$.total").value(3))
        .andExpect(jsonPath("$.elementos.length()").value(1))
        .andExpect(jsonPath("$.elementos[0].nombreCompleto").value(prefijo + " C"));
    mvc.perform(
            get("/api/docentes")
                .param("texto", prefijo)
                .param("pagina", "5")
                .param("tamano", "2")
                .session(director))
        .andExpect(jsonPath("$.total").value(3))
        .andExpect(jsonPath("$.elementos.length()").value(0));
  }

  @Test
  void cada_listado_tiene_tamano_predeterminado_y_rechaza_paginas_invalidas() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    for (String ruta : LISTADOS) {
      mvc.perform(get(ruta).session(director))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.elementos").isArray())
          .andExpect(jsonPath("$.pagina").value(0))
          .andExpect(jsonPath("$.tamano").value(20))
          .andExpect(jsonPath("$.total").isNumber());
      for (String[] invalido :
          List.of(new String[] {"-1", "20"}, new String[] {"0", "0"}, new String[] {"0", "101"})) {
        mvc.perform(
                get(ruta)
                    .param("pagina", invalido[0])
                    .param("tamano", invalido[1])
                    .session(director))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.codigo").value("PAGINACION_INVALIDA"));
      }
    }
  }
}
