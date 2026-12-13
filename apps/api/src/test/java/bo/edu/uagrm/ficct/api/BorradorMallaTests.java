package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.ocr.MotorOcr.PaginaLeida;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.Trozo;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/**
 * Borradores de la malla y lectura de archivos (MOD-08, FEAT-ACAD-001; RF-20, CU-18, CU-24). Motor
 * de OCR simulado; carreras y materias ficticias.
 */
@TestPropertySource(
    properties = {
      "ficct.ocr.habilitado=true",
      "ficct.ocr.token-servicio=token-ficticio-de-pruebas-0001"
    })
class BorradorMallaTests extends PruebaIntegracionApi {

  @TestConfiguration(proxyBeanMethods = false)
  static class Simulado {
    @Bean
    @Primary
    MotorOcrSimulado motorOcrSimulado() {
      return new MotorOcrSimulado();
    }
  }

  @Autowired private MotorOcrSimulado motor;
  private MockHttpSession director;

  @BeforeEach
  void entrar() throws Exception {
    director = sesionDe(Perfil.DIRECTOR);
  }

  private static Map<String, Object> materia(String clave, String sigla, String... previos) {
    Map<String, Object> m = new HashMap<>();
    m.put("clave", clave);
    m.put("sigla", sigla);
    m.put("nombre", "Materia ficticia " + sigla);
    m.put("semestre", 1);
    m.put("electiva", false);
    m.put("area", "Área ficticia");
    m.put("mencion", "Mención ficticia");
    m.put("porComprobar", false);
    m.put(
        "prerrequisitos",
        List.of(previos).stream().map(p -> Map.of("clave", p, "nota", "Nota ficticia")).toList());
    return m;
  }

  @SafeVarargs
  private static Map<String, Object> contenido(String carrera, Map<String, Object>... materias) {
    Map<String, Object> c = new HashMap<>();
    c.put("carreraCodigo", carrera);
    c.put("carreraNombre", "Carrera ficticia");
    c.put("planCodigo", "PLAN-B");
    c.put("duracionAnios", 2);
    c.put("cantidadSemestres", 4);
    c.put("materias", List.of(materias));
    return c;
  }

  private JsonNode leer(ResultActions r) throws Exception {
    return json.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
  }

  private ResultActions crear(MockHttpSession sesion, Map<String, ?> contenido) throws Exception {
    return mvc.perform(
        post("/api/mallas/borradores")
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(Map.of("contenido", contenido))));
  }

  private long creado(Map<String, ?> contenido) throws Exception {
    return leer(crear(director, contenido).andExpect(status().isCreated()))
        .at("/resumen/id")
        .asLong();
  }

  private ResultActions guardar(long id, int version, Map<String, ?> contenido) throws Exception {
    return mvc.perform(
        put("/api/mallas/borradores/" + id)
            .session(director)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(Map.of("version", version, "contenido", contenido))));
  }

  private ResultActions registrar(long id, int version) throws Exception {
    return mvc.perform(
        multipart("/api/mallas/borradores/" + id + "/registro")
            .file(
                new MockMultipartFile(
                    "documento", "aprobada.pdf", "application/pdf", ArchivosDePrueba.pdf()))
            .param("version", String.valueOf(version))
            .session(director)
            .with(csrf()));
  }

  private ResultActions lectura(MockHttpSession sesion, String nombre, byte[] datos)
      throws Exception {
    return mvc.perform(
        multipart("/api/mallas/lectura")
            .file(new MockMultipartFile("archivo", nombre, null, datos))
            .session(sesion)
            .with(csrf()));
  }

  @Test
  void un_borrador_incompleto_se_guarda_y_se_retoma_con_control_de_version() throws Exception {
    String carrera = nombreUnico("BOR");
    Map<String, Object> incompleta = materia("a", "");
    incompleta.put("nombre", "");
    incompleta.put("semestre", null);
    long id = creado(contenido(carrera, incompleta));

    guardar(id, 1, contenido(carrera, materia("a", "BOR1"), materia("b", "BOR2", "a")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.resumen.version").value(2))
        .andExpect(jsonPath("$.contenido.materias[1].prerrequisitos[0].clave").value("a"));
    // Otra ventana que seguía en la versión 1 no pisa el cambio.
    guardar(id, 1, contenido(carrera))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("BORRADOR_CAMBIADO"));
    mvc.perform(get("/api/mallas/borradores/" + id).session(director))
        .andExpect(jsonPath("$.contenido.materias.length()").value(2));
    mvc.perform(get("/api/mallas/borradores").session(director))
        .andExpect(jsonPath("$[?(@.id == " + id + ")].materias").value(2));
  }

  @Test
  void se_rechazan_claves_repetidas_y_prerrequisitos_incoherentes() throws Exception {
    for (var c :
        List.of(
            contenido("X", materia("a", "X1"), materia("a", "X2")),
            contenido("X", materia("a", "X1", "a")),
            contenido("X", materia("a", "X1", "no-existe")),
            contenido("X", materia("a", "X1"), materia("b", "X2", "a", "a")))) {
      crear(director, c)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.codigo").value("BORRADOR_NO_VALIDO"));
    }
  }

  @Test
  void solo_el_director_trabaja_con_borradores_y_lee_archivos() throws Exception {
    long id = creado(contenido(nombreUnico("BOR")));
    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      MockHttpSession s = sesionDe(perfil);
      mvc.perform(get("/api/mallas/borradores").session(s)).andExpect(status().isForbidden());
      mvc.perform(get("/api/mallas/borradores/" + id).session(s)).andExpect(status().isForbidden());
      crear(s, contenido("X")).andExpect(status().isForbidden());
      lectura(s, "m.csv", "Sigla;Materia\nA;B".getBytes()).andExpect(status().isForbidden());
    }
    mvc.perform(get("/api/mallas/borradores")).andExpect(status().isUnauthorized());
  }

  @Test
  void registrar_crea_la_version_con_area_mencion_y_notas_y_cierra_el_borrador() throws Exception {
    String carrera = nombreUnico("BOR");
    long id = creado(contenido(carrera, materia("a", "BOR1"), materia("b", "BOR2", "a")));

    JsonNode v = leer(registrar(id, 1).andExpect(status().isCreated()));
    assertThat(v.at("/version/carreraCodigo").asString())
        .isEqualTo(carrera.toUpperCase(Locale.ROOT));
    assertThat(v.at("/materias/0/area").asString()).isEqualTo("Área ficticia");
    assertThat(v.at("/materias/0/mencion").asString()).isEqualTo("Mención ficticia");
    assertThat(v.at("/relaciones/0/origen").asString()).isEqualTo("BOR1");
    assertThat(v.at("/relaciones/0/nota").asString()).isEqualTo("Nota ficticia");

    registrar(id, 1).andExpect(status().isNotFound());
    guardar(id, 1, contenido(carrera)).andExpect(status().isNotFound());
    // La base también lo impide.
    for (String sql :
        List.of(
            "UPDATE malla_borrador SET version = 9 WHERE id = " + id,
            "DELETE FROM malla_borrador WHERE id = " + id)) {
      assertThatThrownBy(() -> jdbc.update(sql)).isInstanceOf(DataAccessException.class);
    }
  }

  @Test
  void no_se_registra_un_borrador_incompleto_ni_con_materias_por_comprobar() throws Exception {
    String carrera = nombreUnico("BOR");
    Map<String, Object> leida = materia("a", "");
    leida.put("porComprobar", true);
    Map<String, Object> c = contenido(carrera, leida);
    c.put("duracionAnios", null);
    long id = creado(c);

    JsonNode error = leer(registrar(id, 1).andExpect(status().isBadRequest()));
    assertThat(error.get("codigo").asString()).isEqualTo("BORRADOR_INCOMPLETO");
    assertThat(error.get("detalles").toString())
        .contains("duración en años", "1 materia sin sigla", "1 materia por comprobar");
    // Las reglas de la malla también se aplican y el borrador queda abierto.
    long repetido = creado(contenido(carrera, materia("a", "BOR1"), materia("b", "bor1")));
    registrar(repetido, 1).andExpect(status().isBadRequest());
    mvc.perform(get("/api/mallas/borradores/" + repetido).session(director))
        .andExpect(status().isOk());
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM malla_version WHERE carrera_codigo = ?",
                Long.class,
                carrera.toUpperCase(Locale.ROOT)))
        .isZero();
  }

  @Test
  void un_borrador_descartado_se_conserva_pero_no_se_muestra() throws Exception {
    long id = creado(contenido(nombreUnico("BOR")));
    mvc.perform(post("/api/mallas/borradores/" + id + "/descarte").session(director).with(csrf()))
        .andExpect(status().isNoContent());
    mvc.perform(get("/api/mallas/borradores/" + id).session(director))
        .andExpect(status().isNotFound());
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM malla_borrador WHERE id = ? AND descartado_en IS NOT NULL",
                Long.class,
                id))
        .isOne();
  }

  @Test
  void leer_una_hoja_devuelve_materias_por_comprobar_sin_guardar_nada() throws Exception {
    long antes = jdbc.queryForObject("SELECT count(*) FROM malla_borrador", Long.class);
    byte[] csv =
        "Semestre;Sigla;Materia;Prerrequisitos\n1;FIC110;Dibujo;\n2;FIC120;Color;FIC110\n"
            .getBytes(StandardCharsets.UTF_8);
    lectura(director, "malla.csv", csv)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.cantidadSemestres").value(2))
        .andExpect(jsonPath("$.materias[0].porComprobar").value(true))
        .andExpect(jsonPath("$.materias[1].prerrequisitos[0].clave").value("l1"));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM malla_borrador", Long.class))
        .isEqualTo(antes);
    assertThat(
            jdbc.queryForObject(
                """
                SELECT detalle::text FROM bitacora_auditoria WHERE accion = 'MALLA_ARCHIVO_LEIDO'
                ORDER BY id DESC LIMIT 1
                """,
                String.class))
        .contains("CSV")
        .doesNotContain("Dibujo");

    lectura(director, "otra.csv", "a;b\n1;2\n".getBytes())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("MALLA_NO_RECONOCIDA"));
  }

  @Test
  void leer_un_dibujo_usa_la_posicion_de_los_recuadros() throws Exception {
    List<Trozo> recuadros = new ArrayList<>();
    for (int i = 0; i < 9; i++) {
      recuadros.add(new Trozo("Materia " + i, i / 3 * 120, i % 3 * 60, 100, 40));
    }
    motor.responderPosiciones(List.of(new PaginaLeida(List.of(), recuadros)));
    lectura(director, "malla.png", ArchivosDePrueba.png())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.materias.length()").value(9))
        .andExpect(jsonPath("$.cantidadSemestres").value(3));
  }
}
