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
 * Incremento 3, casos especiales académicos (RF-14, RF-15, RF-16 parcial; CU-14, CU-15, CU-16
 * parcial): límite provisional de materias con historial (DEC-F-003), cupos de referencia con
 * origen y comparación por PPA sin decisión automática (DEC-F-002, DEC-F-016). Datos ficticios.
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

  private static Map<String, Object> caso(String periodo, String nombre, Number ppa, int materias) {
    Map<String, Object> datos = new HashMap<>();
    datos.put("tipoTramite", CASO);
    datos.put("estudianteNombre", nombre);
    datos.put("periodo", periodo);
    datos.put("fechaRecepcion", "2026-12-01");
    if (ppa != null) {
      datos.put("ppa", ppa);
    }
    List<Map<String, String>> lista = new ArrayList<>();
    for (int i = 1; i <= materias; i++) {
      lista.add(Map.of("materia", "MAT-" + i, "grupo", "SA"));
    }
    datos.put("materias", lista);
    return datos;
  }

  private JsonNode registrar(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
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
        registrar(director, caso("LIM-" + nombreUnico("p"), "Estudiante A", 70, 2))
            .get("id")
            .asLong();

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
        registrar(sesion, caso("ADV-" + nombreUnico("p"), "Estudiante B", 50, limite + 1));
    assertThat(excedida.get("limiteMaterias").get("supera").asBoolean()).isTrue();
    assertThat(excedida.get("limiteMaterias").get("materiasSolicitadas").asInt())
        .isEqualTo(limite + 1);

    JsonNode dentro =
        registrar(sesion, caso("ADV-" + nombreUnico("p"), "Estudiante C", 50, limite));
    assertThat(dentro.get("limiteMaterias").get("supera").asBoolean()).isFalse();
  }

  // ---------- cupos de referencia (RF-16 parcial, CU-16) ----------

  @Test
  void solo_el_director_registra_cupos_y_el_valor_anterior_se_conserva() throws Exception {
    String periodo = "CUP-" + nombreUnico("p");
    Map<String, Object> cupo =
        new HashMap<>(
            Map.of(
                "periodo", periodo,
                "materia", "MAT-1",
                "grupo", "SA",
                "cuposDisponibles", 2,
                "origen", "Informe ficticio de capacidad"));
    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      enviar(sesionDe(perfil), "/api/casos-especiales/cupos", cupo)
          .andExpect(status().isForbidden());
    }
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    enviar(director, "/api/casos-especiales/cupos", cupo).andExpect(status().isCreated());
    cupo.put("cuposDisponibles", 3);
    cupo.put("origen", "Informe ficticio actualizado");
    enviar(director, "/api/casos-especiales/cupos", cupo)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.vigentes.length()").value(1))
        .andExpect(jsonPath("$.vigentes[0].cuposDisponibles").value(3))
        .andExpect(jsonPath("$.historial.length()").value(2))
        .andExpect(jsonPath("$.historial[1].cuposDisponibles").value(2));

    cupo.remove("origen");
    enviar(director, "/api/casos-especiales/cupos", cupo)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));

    mvc.perform(
            get("/api/casos-especiales/cupos")
                .param("periodo", periodo)
                .session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.vigentes[0].origen").value("Informe ficticio actualizado"));
  }

  // ---------- comparación (RF-15, CU-15) ----------

  @Test
  void la_comparacion_incluye_todas_las_solicitudes_ordena_por_ppa_y_no_decide() throws Exception {
    String periodo = "CMP-" + nombreUnico("p");
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    long alto1 =
        registrar(secretaria, caso(periodo, "Estudiante alto 1", 75, 1)).get("id").asLong();
    long bajo = registrar(secretaria, caso(periodo, "Estudiante bajo", 45.5, 2)).get("id").asLong();
    long sinPpa =
        registrar(secretaria, caso(periodo, "Estudiante sin PPA", null, 1)).get("id").asLong();
    long alto2 =
        registrar(secretaria, caso(periodo, "Estudiante alto 2", 75.00, 1)).get("id").asLong();
    // Otro tipo de trámite del mismo periodo no entra en la comparación de casos especiales.
    Map<String, Object> otro = SolicitudesTests.solicitud("CAMBIO_CARRERA", "Otro trámite");
    otro.put("periodo", periodo);
    registrar(secretaria, otro);

    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    enviar(
            director,
            "/api/casos-especiales/cupos",
            Map.of(
                "periodo", periodo,
                "materia", "mat-1",
                "grupo", "sa",
                "cuposDisponibles", 1,
                "origen", "Informe ficticio"))
        .andExpect(status().isCreated());
    long historialAntes =
        jdbc.queryForObject(
            "SELECT count(*) FROM solicitud_actuacion WHERE solicitud_id IN (?, ?, ?, ?)",
            Long.class,
            alto1,
            bajo,
            sinPpa,
            alto2);

    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    String respuesta =
        mvc.perform(
                get("/api/casos-especiales/comparacion")
                    .param("periodo", periodo)
                    .session(coordinacion))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orden").value("PPA_DESCENDENTE"))
            .andExpect(jsonPath("$.aviso").value(org.hamcrest.Matchers.containsString("no admite")))
            // Todas las solicitudes, incluida la de PPA menor a 60 y la que no tiene PPA.
            .andExpect(jsonPath("$.totalSolicitudes").value(4))
            .andExpect(jsonPath("$.solicitudesSinPpa").value(1))
            .andExpect(jsonPath("$.solicitudes[0].solicitudId").value(alto1))
            .andExpect(jsonPath("$.solicitudes[0].empatePpa").value(true))
            .andExpect(jsonPath("$.solicitudes[1].solicitudId").value(alto2))
            .andExpect(jsonPath("$.solicitudes[1].empatePpa").value(true))
            .andExpect(jsonPath("$.solicitudes[2].solicitudId").value(bajo))
            .andExpect(jsonPath("$.solicitudes[2].empatePpa").value(false))
            .andExpect(jsonPath("$.solicitudes[3].solicitudId").value(sinPpa))
            // Cupos por materia: la coincidencia no distingue mayúsculas.
            .andExpect(jsonPath("$.materias[0].materia").value("MAT-1"))
            .andExpect(jsonPath("$.materias[0].solicitudes").value(4))
            .andExpect(jsonPath("$.materias[0].cuposDisponibles").value(1))
            .andExpect(jsonPath("$.materias[1].materia").value("MAT-2"))
            .andExpect(jsonPath("$.materias[1].cuposDisponibles").doesNotExist())
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Ninguna fila contiene una decisión, selección, admisión o rechazo.
    assertThat(respuesta.toLowerCase())
        .doesNotContain("\"decision")
        .doesNotContain("\"seleccion")
        .doesNotContain("\"admit")
        .doesNotContain("\"rechaz")
        .doesNotContain("\"aceptad");
    // Consultar la comparación no agrega nada al historial de las solicitudes.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM solicitud_actuacion WHERE solicitud_id IN (?, ?, ?, ?)",
                Long.class,
                alto1,
                bajo,
                sinPpa,
                alto2))
        .isEqualTo(historialAntes);
    assertThat(auditoriaDeEntidad("COMPARACION_CASOS_CONSULTADA", "casos_especiales", periodo))
        .hasSize(1);

    mvc.perform(
            get("/api/casos-especiales/comparacion")
                .param("periodo", periodo)
                .param("orden", "PPA_ASCENDENTE")
                .session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.solicitudes[0].solicitudId").value(bajo))
        .andExpect(jsonPath("$.solicitudes[3].solicitudId").value(sinPpa));
  }

  @Test
  void secretaria_no_accede_a_la_comparacion_y_el_periodo_es_obligatorio() throws Exception {
    mvc.perform(
            get("/api/casos-especiales/comparacion")
                .param("periodo", "2027-1")
                .session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isForbidden());
    mvc.perform(
            get("/api/casos-especiales/comparacion")
                .param("periodo", " ")
                .session(sesionDe(Perfil.DIRECTOR)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PERIODO_REQUERIDO"));
  }
}
