package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 4, etapa C (MOD-06; FEAT-ACAD-001; RF-17 y RF-18 parciales; CU-17 y CU-18 parciales):
 * oferta por periodo con grupos, docentes y sesiones, versiones que no se sobrescriben y
 * advertencias consultivas. Carreras, materias y docentes ficticios.
 */
class OfertaAcademicaTests extends PruebaIntegracionApi {

  /** Malla ficticia insertada directamente: PRB-101 y PRB-102 (sem. 1) y PRB-201 (sem. 2). */
  private long malla(String carrera) {
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    long id =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', 1, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            carrera,
            autor);
    int orden = 1;
    for (Object[] m :
        List.of(
            new Object[] {"PRB-101", 1},
            new Object[] {"PRB-102", 1},
            new Object[] {"PRB-201", 2})) {
      jdbc.update(
          """
          INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
          VALUES (?, ?, ?, ?, ?)
          """,
          id,
          orden++,
          m[0],
          "Materia ficticia " + m[0],
          m[1]);
    }
    return id;
  }

  private long docente(MockHttpSession sesion, String nombre) throws Exception {
    return leer(mvc.perform(
            post("/api/docentes")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(DirectorioDocentesTests.docente(nombre, nombreUnico("DOC"))))))
        .get("docente")
        .get("id")
        .asLong();
  }

  private static Map<String, Object> sesion(int dia, String inicio, String fin) {
    return Map.of("dia", dia, "horaInicio", inicio, "horaFin", fin);
  }

  private static Map<String, Object> grupo(
      String sigla, String codigo, Long docenteId, List<Map<String, Object>> sesiones) {
    Map<String, Object> g = new HashMap<>();
    g.put("materiaSigla", sigla);
    g.put("codigo", codigo);
    g.put("modalidad", "PRESENCIAL");
    g.put("docenteId", docenteId);
    g.put("sesiones", sesiones);
    return g;
  }

  private static Map<String, Object> oferta(
      String periodo, long mallaId, List<Map<String, Object>> grupos) {
    Map<String, Object> o = new HashMap<>();
    o.put("periodo", periodo);
    o.put("mallaVersionId", mallaId);
    o.put("fuente", "Planificación ficticia de prueba");
    o.put("grupos", new ArrayList<>(grupos));
    return o;
  }

  private ResultActions registrar(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    return mvc.perform(
        post("/api/ofertas")
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  private JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  @Test
  void la_matriz_permite_consultar_a_los_tres_y_registrar_a_director_y_coordinacion() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil)).contains(Permiso.CONSULTAR_OFERTA);
    }
    assertThat(MatrizPermisos.permisosDe(Perfil.DIRECTOR)).contains(Permiso.REGISTRAR_OFERTA);
    assertThat(MatrizPermisos.permisosDe(Perfil.COORDINACION)).contains(Permiso.REGISTRAR_OFERTA);
    assertThat(MatrizPermisos.permisosDe(Perfil.SECRETARIA))
        .doesNotContain(Permiso.REGISTRAR_OFERTA);
  }

  @Test
  void coordinacion_registra_una_oferta_con_varios_grupos_docentes_y_sesiones() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    String carrera = nombreUnico("PRB");
    long mallaId = malla(carrera);
    long docenteA = docente(coordinacion, "Docente ficticio A");

    JsonNode detalle =
        leer(
            registrar(
                    coordinacion,
                    oferta(
                        " 1-2026 ",
                        mallaId,
                        List.of(
                            grupo(
                                "PRB-101",
                                "SA",
                                docenteA,
                                List.of(sesion(1, "07:00", "08:30"), sesion(3, "07:00", "08:30"))),
                            grupo("prb-101", "SB", docenteA, List.of(sesion(2, "10:00", "11:30"))),
                            grupo(
                                "PRB-201", "SA", docenteA, List.of(sesion(5, "18:15", "19:45"))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.oferta.periodo").value("1-2026"))
                .andExpect(jsonPath("$.oferta.numero").value(1))
                .andExpect(jsonPath("$.oferta.grupos").value(3))
                .andExpect(jsonPath("$.oferta.sesiones").value(4))
                .andExpect(jsonPath("$.grupos[0].materiaSigla").value("PRB-101"))
                .andExpect(jsonPath("$.grupos[0].semestre").value(1))
                .andExpect(
                    jsonPath("$.grupos[0].docente.nombreCompleto").value("Docente ficticio A"))
                .andExpect(jsonPath("$.grupos[0].sesiones.length()").value(2))
                .andExpect(jsonPath("$.grupos[1].materiaSigla").value("PRB-101"))
                .andExpect(jsonPath("$.grupos[1].codigo").value("SB"))
                .andExpect(jsonPath("$.advertencias.length()").value(0))
                .andExpect(jsonPath("$.aviso").isNotEmpty()));
    long id = detalle.get("oferta").get("id").asLong();
    assertThat(auditoriaDe("OFERTA_REGISTRADA", String.valueOf(id))).hasSize(1);

    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    mvc.perform(get("/api/ofertas/" + id).session(secretaria)).andExpect(status().isOk());
    mvc.perform(get("/api/ofertas").param("periodo", "1-2026").session(secretaria))
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")]").isNotEmpty());
    registrar(
            secretaria, oferta("1-2026", mallaId, List.of(grupo("PRB-101", "SA", null, List.of()))))
        .andExpect(status().isForbidden());

    // El docente muestra sus asignaciones históricas.
    mvc.perform(get("/api/docentes/" + docenteA).session(secretaria))
        .andExpect(jsonPath("$.asignaciones.length()").value(3));
  }

  @Test
  void una_oferta_nueva_basada_en_otra_no_la_modifica() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla(nombreUnico("PRB"));
    long primera =
        leer(registrar(
                    director,
                    oferta(
                        "1-2026",
                        mallaId,
                        List.of(
                            grupo("PRB-101", "SA", null, List.of(sesion(1, "07:00", "08:30"))))))
                .andExpect(status().isCreated()))
            .get("oferta")
            .get("id")
            .asLong();

    Map<String, Object> segunda =
        oferta(
            "1-2026",
            mallaId,
            List.of(
                grupo("PRB-101", "SA", null, List.of(sesion(1, "09:00", "10:30"))),
                grupo("PRB-102", "SA", null, List.of())));
    segunda.put("basadaEnId", primera);
    registrar(director, segunda)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.oferta.numero").value(2))
        .andExpect(jsonPath("$.oferta.basadaEnId").value(primera))
        .andExpect(jsonPath("$.oferta.basadaEnNumero").value(1));

    mvc.perform(get("/api/ofertas/" + primera).session(director))
        .andExpect(jsonPath("$.grupos.length()").value(1))
        .andExpect(
            jsonPath("$.grupos[0].sesiones[0].horaInicio").value(Matchers.startsWith("07:00")));
  }

  @Test
  void las_advertencias_informan_cruces_y_datos_incompletos_sin_corregirlos() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla(nombreUnico("PRB"));
    long docenteA = docente(director, "Docente ficticio A");
    registrar(
            director,
            oferta(
                "2-2026",
                mallaId,
                List.of(
                    grupo("PRB-101", "SA", docenteA, List.of(sesion(1, "07:00", "08:30"))),
                    grupo("PRB-201", "SA", docenteA, List.of(sesion(1, "08:00", "09:30"))),
                    grupo("PRB-102", "SA", null, List.of()),
                    grupo(
                        "PRB-102",
                        "SB",
                        null,
                        List.of(sesion(2, "07:00", "08:30"), sesion(2, "08:00", "09:00"))))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.advertencias[?(@.tipo == 'DOCENTE_SOLAPADO')]").isNotEmpty())
        .andExpect(
            jsonPath("$.advertencias[?(@.tipo == 'GRUPO_SIN_DOCENTE')]", Matchers.hasSize(2)))
        .andExpect(jsonPath("$.advertencias[?(@.tipo == 'GRUPO_SIN_HORARIO')]").isNotEmpty())
        .andExpect(jsonPath("$.advertencias[?(@.tipo == 'SESIONES_SOLAPADAS')]").isNotEmpty())
        .andExpect(
            jsonPath("$.grupos[1].sesiones[0].horaInicio").value(Matchers.startsWith("08:00")));
  }

  @Test
  void validaciones_de_materia_grupo_horario_capacidad_modalidad_y_docente() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla(nombreUnico("PRB"));

    registrar(director, oferta("1-2026", mallaId, List.of(grupo("OTRA-1", "SA", null, List.of()))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("MATERIA_NO_EN_MALLA"))
        .andExpect(jsonPath("$.detalles[0]").value("OTRA-1"));
    registrar(
            director,
            oferta(
                "1-2026",
                mallaId,
                List.of(
                    grupo("PRB-101", "SA", null, List.of()),
                    grupo("PRB-101", "sa", null, List.of()))))
        .andExpect(jsonPath("$.codigo").value("GRUPO_DUPLICADO"));
    registrar(
            director,
            oferta(
                "1-2026",
                mallaId,
                List.of(grupo("PRB-101", "SA", null, List.of(sesion(1, "09:00", "08:00"))))))
        .andExpect(jsonPath("$.codigo").value("HORARIO_INVALIDO"));

    Map<String, Object> conCapacidad = grupo("PRB-101", "SA", null, List.of());
    conCapacidad.put("capacidad", 80);
    registrar(director, oferta("1-2026", mallaId, List.of(conCapacidad)))
        .andExpect(jsonPath("$.codigo").value("CAPACIDAD_SIN_ORIGEN"));
    conCapacidad.put("capacidadOrigen", "Aula ficticia asignada");
    registrar(director, oferta("1-2026", mallaId, List.of(conCapacidad)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.grupos[0].capacidad").value(80));

    Map<String, Object> virtual = grupo("PRB-101", "SV", null, List.of());
    virtual.put("modalidad", "VIRTUAL");
    registrar(director, oferta("1-2026", mallaId, List.of(virtual)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("MODALIDAD_NO_HABILITADA"));

    long inactivo = docente(director, "Docente ficticio inactivo");
    mvc.perform(
            post("/api/docentes/" + inactivo + "/vigencias")
                .session(director)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    cuerpo(
                        Map.of(
                            "estado",
                            "INACTIVO",
                            "desde",
                            "2026-06-01",
                            "fuente",
                            "Nota ficticia"))))
        .andExpect(status().isCreated());
    registrar(
            director,
            oferta("1-2026", mallaId, List.of(grupo("PRB-101", "SA", inactivo, List.of()))))
        .andExpect(jsonPath("$.codigo").value("DOCENTE_NO_ACTIVO"));
    registrar(
            director,
            oferta("1-2026", mallaId, List.of(grupo("PRB-101", "SA", 999_999_999L, List.of()))))
        .andExpect(jsonPath("$.codigo").value("DOCENTE_INEXISTENTE"));
    registrar(
            director,
            oferta("1-2026", 999_999_999L, List.of(grupo("PRB-101", "SA", null, List.of()))))
        .andExpect(jsonPath("$.codigo").value("MALLA_INEXISTENTE"));
    registrar(director, oferta("1-2026", mallaId, List.of())).andExpect(status().isBadRequest());
  }

  @Test
  void la_base_debe_ser_de_la_misma_carrera() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaA = malla(nombreUnico("PRA"));
    long mallaB = malla(nombreUnico("PRB"));
    long base =
        leer(registrar(
                director,
                oferta("1-2026", mallaA, List.of(grupo("PRB-101", "SA", null, List.of())))))
            .get("oferta")
            .get("id")
            .asLong();
    Map<String, Object> otra =
        oferta("1-2026", mallaB, List.of(grupo("PRB-101", "SA", null, List.of())));
    otra.put("basadaEnId", base);
    registrar(director, otra).andExpect(jsonPath("$.codigo").value("BASE_DE_OTRA_CARRERA"));
  }

  @Test
  void las_modalidades_se_consultan_y_la_virtual_no_esta_habilitada() throws Exception {
    mvc.perform(get("/api/ofertas/modalidades").session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.codigo == 'PRESENCIAL')].habilitada").value(true))
        .andExpect(jsonPath("$[?(@.codigo == 'VIRTUAL')].habilitada").value(false));
  }

  @Test
  void no_hay_modificacion_ni_borrado_y_la_base_de_datos_los_rechaza() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla(nombreUnico("PRB"));
    long id =
        leer(registrar(
                director,
                oferta(
                    "1-2026",
                    mallaId,
                    List.of(grupo("PRB-101", "SA", null, List.of(sesion(1, "07:00", "08:30")))))))
            .get("oferta")
            .get("id")
            .asLong();
    mvc.perform(
            put("/api/ofertas/" + id)
                .session(director)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/ofertas/" + id).session(director).with(csrf()))
        .andExpect(status().isForbidden());
    assertThatThrownBy(
            () -> jdbc.update("UPDATE oferta_grupo SET codigo = 'X' WHERE oferta_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM oferta_sesion WHERE oferta_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(
            () -> jdbc.update("UPDATE oferta_version SET periodo = 'X' WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  @Test
  void sin_sesion_se_rechaza() throws Exception {
    mvc.perform(get("/api/ofertas")).andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/ofertas").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
  }
}
