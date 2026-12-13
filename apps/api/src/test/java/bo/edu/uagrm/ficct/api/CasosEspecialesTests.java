package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 3, casos especiales académicos (RF-14; CU-14): límite provisional de materias con
 * historial (DEC-F-003), que solo avisa. Datos ficticios.
 */
class CasosEspecialesTests extends PruebaIntegracionApi {

  private static final String CASO = "CASO_ESPECIAL_ACADEMICO";

  private LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), ZoneId.of("America/La_Paz"));
  }

  private ResultActions enviar(MockHttpSession sesion, String ruta, Map<String, ?> datos)
      throws Exception {
    return mvc.perform(
        post(ruta)
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  private JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  private static Map<String, Object> caso(String periodo, String nombre, int materias) {
    Map<String, Object> datos = new HashMap<>();
    datos.put("tipoTramite", CASO);
    datos.put("estudianteNombre", nombre);
    datos.put("periodo", periodo);
    datos.put("fechaRecepcion", "2026-12-01");
    List<Map<String, String>> lista = new ArrayList<>();
    for (int i = 1; i <= materias; i++) {
      lista.add(Map.of("materia", "MAT-" + i, "grupo", "SA"));
    }
    datos.put("materias", lista);
    return datos;
  }

  private JsonNode registrar(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    abrirTemporada((String) datos.get("tipoTramite"), (String) datos.get("periodo"));
    return leer(enviar(sesion, "/api/solicitudes", datos).andExpect(status().isCreated()));
  }

  private int limiteVigente(MockHttpSession sesion) throws Exception {
    return leer(mvc.perform(get("/api/casos-especiales/limite-materias").session(sesion)))
        .get("vigente")
        .get("valor")
        .asInt();
  }

  private void cambiarLimite(MockHttpSession director, int valor) throws Exception {
    enviar(
            director,
            "/api/casos-especiales/limite-materias",
            Map.of(
                "valor",
                valor,
                "vigenteDesde",
                hoy().toString(),
                "motivo",
                "Cambio ficticio de prueba"))
        .andExpect(status().isCreated());
  }

  // ---------- límite provisional de materias (RF-14, CU-14) ----------

  @Test
  void el_limite_inicial_es_provisional_y_consultable_por_los_tres_perfiles() throws Exception {
    for (Perfil perfil : Perfil.values()) {
      mvc.perform(get("/api/casos-especiales/limite-materias").session(sesionDe(perfil)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.vigente.valor").isNumber())
          // El valor inicial de la migración queda en el historial sin actor humano.
          .andExpect(jsonPath("$.historial[-1:].valor").value(5))
          .andExpect(
              jsonPath("$.historial[-1:].motivo")
                  .value(
                      org.hamcrest.Matchers.hasItem(
                          org.hamcrest.Matchers.containsString("DEC-F-003"))));
    }
  }

  @Test
  void solo_el_director_cambia_el_limite_y_cada_cambio_queda_en_el_historial() throws Exception {
    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      enviar(
              sesionDe(perfil),
              "/api/casos-especiales/limite-materias",
              Map.of("valor", 4, "vigenteDesde", hoy().toString(), "motivo", "Intento ficticio"))
          .andExpect(status().isForbidden());
    }
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    int original = limiteVigente(director);
    int entradasAntes =
        leer(mvc.perform(get("/api/casos-especiales/limite-materias").session(director)))
            .get("historial")
            .size();

    // Retroactivo: rechazado (no reescribe periodos pasados).
    enviar(
            director,
            "/api/casos-especiales/limite-materias",
            Map.of("valor", 4, "vigenteDesde", hoy().minusDays(1).toString(), "motivo", "Ficticio"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("VIGENCIA_RETROACTIVA"));

    // Una solicitud registrada antes del cambio conserva el límite que se le aplicó.
    long antes =
        registrar(director, caso("LIM-" + nombreUnico("p"), "Estudiante A", 2)).get("id").asLong();

    int nuevo = original + 1;
    JsonNode respuesta =
        leer(
            enviar(
                    director,
                    "/api/casos-especiales/limite-materias",
                    Map.of(
                        "valor",
                        nuevo,
                        "vigenteDesde",
                        hoy().toString(),
                        "motivo",
                        "Cambio ficticio",
                        "fuente",
                        "Acta ficticia"))
                .andExpect(status().isCreated()));
    assertThat(respuesta.get("vigente").get("valor").asInt()).isEqualTo(nuevo);
    assertThat(respuesta.get("vigente").get("registradoPor").get("nombreCompleto").asString())
        .isNotBlank();
    assertThat(respuesta.get("historial").size()).isEqualTo(entradasAntes + 1);
    long parametroId = respuesta.get("vigente").get("id").asLong();
    assertThat(auditoriaDeEntidad("LIMITE_MATERIAS_MODIFICADO", "parametro_historial", parametroId))
        .hasSize(1);

    mvc.perform(get("/api/solicitudes/" + antes).session(director))
        .andExpect(jsonPath("$.limiteMaterias.valor").value(original));

    // Se restituye el valor para no afectar otras pruebas; el historial conserva ambos cambios.
    cambiarLimite(director, original);
    assertThat(limiteVigente(director)).isEqualTo(original);
  }

  @Test
  void superar_el_limite_es_una_advertencia_y_la_solicitud_se_recibe() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    int limite = limiteVigente(sesion);

    JsonNode excedida =
        registrar(sesion, caso("ADV-" + nombreUnico("p"), "Estudiante B", limite + 1));
    assertThat(excedida.get("limiteMaterias").get("supera").asBoolean()).isTrue();
    assertThat(excedida.get("limiteMaterias").get("materiasSolicitadas").asInt())
        .isEqualTo(limite + 1);

    JsonNode dentro = registrar(sesion, caso("ADV-" + nombreUnico("p"), "Estudiante C", limite));
    assertThat(dentro.get("limiteMaterias").get("supera").asBoolean()).isFalse();
  }
}
