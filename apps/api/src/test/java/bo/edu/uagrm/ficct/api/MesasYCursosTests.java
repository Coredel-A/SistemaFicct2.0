package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 4, etapa D (MOD-07; FEAT-ACAD-001; RF-19 y CU-19 parciales; DEC-F-017 provisional):
 * mesa examinadora, mesa extraordinaria y curso de verano como flujos distintos con el mismo
 * formato de sesiones; la extraordinaria con documento de autorización. Datos ficticios.
 */
class MesasYCursosTests extends PruebaIntegracionApi {

  /** Malla ficticia insertada directamente: PRB-101 y PRB-201. */
  private long malla() {
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    long id =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', 1, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            nombreUnico("PRB"),
            autor);
    int orden = 1;
    for (String sigla : List.of("PRB-101", "PRB-201")) {
      jdbc.update(
          """
          INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
          VALUES (?, ?, ?, ?, 1)
          """,
          id,
          orden++,
          sigla,
          "Materia ficticia " + sigla);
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

  static Map<String, Object> sesion(
      String sigla, String fecha, String inicio, String fin, String aplicaA, List<Long> docentes) {
    Map<String, Object> s = new HashMap<>();
    s.put("materiaSigla", sigla);
    s.put("fecha", fecha);
    s.put("horaInicio", inicio);
    s.put("horaFin", fin);
    s.put("aula", "Aula ficticia 1");
    s.put("aplicaA", aplicaA);
    s.put("docenteIds", docentes);
    return s;
  }

  static Map<String, Object> registro(
      String tipo, long mallaId, List<Map<String, Object>> sesiones) {
    Map<String, Object> m = new HashMap<>();
    m.put("tipo", tipo);
    m.put("periodo", " 2-2026 ");
    m.put("mallaVersionId", mallaId);
    m.put("sesiones", new ArrayList<>(sesiones));
    return m;
  }

  static MockMultipartFile documento() {
    return new MockMultipartFile(
        "documento", "autorizacion-ficticia.pdf", "application/pdf", ArchivosDePrueba.pdf());
  }

  private ResultActions enviar(
      MockMultipartHttpServletRequestBuilder peticion,
      MockHttpSession sesion,
      Map<String, ?> datos,
      MockMultipartFile documento)
      throws Exception {
    peticion.file(
        new MockMultipartFile(
            "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()));
    if (documento != null) {
      peticion.file(documento);
    }
    return mvc.perform(peticion.session(sesion).with(csrf()));
  }

  ResultActions registrar(MockHttpSession sesion, Map<String, ?> datos, MockMultipartFile doc)
      throws Exception {
    return enviar(multipart("/api/mesas-cursos"), sesion, datos, doc);
  }

  private ResultActions registrarVersion(
      MockHttpSession sesion, long id, Map<String, ?> datos, MockMultipartFile doc)
      throws Exception {
    return enviar(multipart("/api/mesas-cursos/" + id + "/versiones"), sesion, datos, doc);
  }

  private JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  @Test
  void la_matriz_permite_consultar_a_los_tres_y_registrar_a_director_y_coordinacion() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil)).contains(Permiso.CONSULTAR_MESAS_Y_CURSOS);
    }
    assertThat(MatrizPermisos.permisosDe(Perfil.DIRECTOR))
        .contains(Permiso.REGISTRAR_MESAS_Y_CURSOS);
    assertThat(MatrizPermisos.permisosDe(Perfil.COORDINACION))
        .contains(Permiso.REGISTRAR_MESAS_Y_CURSOS);
    assertThat(MatrizPermisos.permisosDe(Perfil.SECRETARIA))
        .doesNotContain(Permiso.REGISTRAR_MESAS_Y_CURSOS);
  }

  @Test
  void coordinacion_registra_una_mesa_examinadora_con_docentes_del_directorio() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long mallaId = malla();
    long docenteA = docente(coordinacion, "Docente ficticio A");
    long docenteB = docente(coordinacion, "Docente ficticio B");

    JsonNode detalle =
        leer(
            registrar(
                    coordinacion,
                    registro(
                        "MESA_EXAMINADORA",
                        mallaId,
                        List.of(
                            // 2026-12-14 es lunes.
                            sesion(
                                "prb-101",
                                "2026-12-14",
                                "08:00",
                                "10:00",
                                "REPITENTES",
                                List.of(docenteA, docenteB)),
                            sesion("PRB-201", "2026-12-19", "14:30", null, "TODOS", List.of()))),
                    null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registro.tipo").value("MESA_EXAMINADORA"))
                .andExpect(jsonPath("$.registro.periodo").value("2-2026"))
                .andExpect(jsonPath("$.registro.ultimaVersion").value(1))
                .andExpect(jsonPath("$.historial.length()").value(1))
                .andExpect(jsonPath("$.seleccionada.version.documento").isEmpty())
                .andExpect(jsonPath("$.seleccionada.sesiones[0].materiaSigla").value("PRB-101"))
                .andExpect(jsonPath("$.seleccionada.sesiones[0].diaSemana").value(1))
                .andExpect(jsonPath("$.seleccionada.sesiones[0].aplicaA").value("REPITENTES"))
                .andExpect(jsonPath("$.seleccionada.sesiones[0].docentes[0].id").value(docenteA))
                .andExpect(
                    jsonPath("$.seleccionada.sesiones[0].docentes[1].nombreCompleto")
                        .value("Docente ficticio B"))
                .andExpect(jsonPath("$.seleccionada.sesiones[1].diaSemana").value(6))
                .andExpect(jsonPath("$.seleccionada.sesiones[1].aplicaA").value("TODOS"))
                .andExpect(jsonPath("$.seleccionada.sesiones[1].horaFin").isEmpty())
                .andExpect(jsonPath("$.aviso").isNotEmpty()));
    long id = detalle.get("registro").get("id").asLong();
    assertThat(auditoriaDeEntidad("MESA_CURSO_REGISTRADO", "mesa_curso", id)).hasSize(1);

    // Cada flujo se consulta por separado.
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    mvc.perform(get("/api/mesas-cursos").param("tipo", "MESA_EXAMINADORA").session(coordinacion))
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")]").isNotEmpty());
    mvc.perform(get("/api/mesas-cursos").param("tipo", "CURSO_VERANO").session(coordinacion))
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")]").isEmpty());

    // Secretaría solo consulta planes aceptados (PlanesYCoberturaTests) y no registra.
    mvc.perform(get("/api/mesas-cursos/" + id).session(secretaria))
        .andExpect(status().isNotFound());
    registrar(
            secretaria,
            registro(
                "MESA_EXAMINADORA",
                mallaId,
                List.of(sesion("PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of()))),
            null)
        .andExpect(status().isForbidden());

    // La mesa examinadora no lleva documento.
    registrar(
            coordinacion,
            registro(
                "MESA_EXAMINADORA",
                mallaId,
                List.of(sesion("PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of()))),
            documento())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_NO_ADMITIDO"));
  }

  @Test
  void mesa_extraordinaria_exige_y_conserva_el_documento() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla();
    for (String tipo : List.of("MESA_EXTRAORDINARIA")) {
      Map<String, Object> datos =
          registro(
              tipo,
              mallaId,
              List.of(sesion("PRB-101", "2027-01-11", "08:00", "12:00", "TODOS", List.of())));
      registrar(director, datos, null)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));

      JsonNode creado =
          leer(
              registrar(director, datos, documento())
                  .andExpect(status().isCreated())
                  .andExpect(jsonPath("$.registro.tipo").value(tipo))
                  .andExpect(
                      jsonPath("$.seleccionada.version.documento.nombre")
                          .value("autorizacion-ficticia.pdf"))
                  .andExpect(jsonPath("$.seleccionada.version.documento.formato").value("PDF")));
      long id = creado.get("registro").get("id").asLong();
      long documentoId =
          creado.get("seleccionada").get("version").get("documento").get("id").asLong();

      // Una versión nueva sin documento conserva el anterior.
      Map<String, Object> cambio = new HashMap<>();
      cambio.put("basadaEnNumero", 1);
      cambio.put("motivoCambio", "Cambio de horario ficticio");
      cambio.put(
          "sesiones",
          List.of(sesion("PRB-101", "2027-01-12", "09:00", "12:00", "REPITENTES", List.of())));
      registrarVersion(director, id, cambio, null)
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.seleccionada.version.numero").value(2))
          .andExpect(jsonPath("$.seleccionada.version.documento.id").value(documentoId));

      // Con documento nuevo, la versión lo referencia y el anterior sigue en el historial.
      cambio.put("basadaEnNumero", 2);
      JsonNode tercera =
          leer(registrarVersion(director, id, cambio, documento()).andExpect(status().isCreated()));
      assertThat(tercera.at("/historial/0/documento/id").asLong()).isNotEqualTo(documentoId);
      assertThat(tercera.at("/historial/2/documento/id").asLong()).isEqualTo(documentoId);

      mvc.perform(get("/api/mesas-cursos/" + id + "/documentos/" + documentoId).session(director))
          .andExpect(status().isOk())
          .andExpect(content().bytes(ArchivosDePrueba.pdf()));
      assertThat(auditoriaDeEntidad("MESA_CURSO_DOCUMENTO_DESCARGADO", "mesa_curso", id))
          .hasSize(1);
      mvc.perform(get("/api/mesas-cursos/" + id + "/documentos/999999999").session(director))
          .andExpect(status().isNotFound());
    }
  }

  @Test
  void una_version_nueva_conserva_el_historial_y_detecta_cambios_ajenos() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla();
    long id =
        leer(registrar(
                director,
                registro(
                    "MESA_EXAMINADORA",
                    mallaId,
                    List.of(sesion("PRB-101", "2026-12-14", "08:00", "10:00", "TODOS", List.of()))),
                null))
            .get("registro")
            .get("id")
            .asLong();

    Map<String, Object> cambio = new HashMap<>();
    cambio.put("basadaEnNumero", 1);
    cambio.put("motivoCambio", "Cambio de aula ficticio");
    cambio.put(
        "sesiones",
        List.of(
            sesion("PRB-101", "2026-12-15", "09:00", "11:00", "TODOS", List.of()),
            sesion("PRB-201", "2026-12-16", "09:00", "11:00", "REPITENTES", List.of())));
    registrarVersion(director, id, cambio, null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.registro.ultimaVersion").value(2))
        .andExpect(jsonPath("$.historial[0].motivoCambio").value("Cambio de aula ficticio"))
        .andExpect(jsonPath("$.seleccionada.sesiones.length()").value(2));
    assertThat(auditoriaDeEntidad("MESA_CURSO_VERSION_REGISTRADA", "mesa_curso", id)).hasSize(1);

    mvc.perform(get("/api/mesas-cursos/" + id).param("version", "1").session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seleccionada.sesiones.length()").value(1))
        .andExpect(jsonPath("$.seleccionada.sesiones[0].fecha").value("2026-12-14"));
    mvc.perform(get("/api/mesas-cursos/" + id).param("version", "9").session(director))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("VERSION_NO_ENCONTRADA"));

    registrarVersion(director, id, cambio, null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("VERSION_DESACTUALIZADA"));

    cambio.put("basadaEnNumero", 2);
    cambio.put("motivoCambio", " ");
    registrarVersion(director, id, cambio, null).andExpect(status().isBadRequest());
  }

  @Test
  void validaciones_de_materia_horario_destinatarios_y_docentes() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla();
    long activo = docente(director, "Docente ficticio activo");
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

    String tipo = "MESA_EXAMINADORA";
    registrar(
            director,
            registro(
                tipo,
                mallaId,
                List.of(sesion("OTRA-1", "2026-12-14", "08:00", null, "TODOS", List.of()))),
            null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("MATERIA_NO_EN_MALLA"));
    registrar(
            director,
            registro(
                tipo,
                mallaId,
                List.of(sesion("PRB-101", "2026-12-14", "10:00", "09:00", "TODOS", List.of()))),
            null)
        .andExpect(jsonPath("$.codigo").value("HORARIO_INVALIDO"));
    registrar(
            director,
            registro(
                tipo,
                mallaId,
                List.of(sesion("PRB-101", "2026-12-14", "08:00", null, null, List.of()))),
            null)
        .andExpect(status().isBadRequest());
    registrar(
            director,
            registro(
                tipo,
                mallaId,
                List.of(sesion("PRB-101", "2026-12-14", "08:00", null, "ALGUNOS", List.of()))),
            null)
        .andExpect(status().isBadRequest());
    registrar(
            director,
            registro(
                tipo,
                mallaId,
                List.of(
                    sesion(
                        "PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of(activo, activo)))),
            null)
        .andExpect(jsonPath("$.codigo").value("DOCENTE_REPETIDO"));
    registrar(
            director,
            registro(
                tipo,
                mallaId,
                List.of(
                    sesion("PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of(inactivo)))),
            null)
        .andExpect(jsonPath("$.codigo").value("DOCENTE_NO_ACTIVO"));
    registrar(
            director,
            registro(
                tipo,
                mallaId,
                List.of(
                    sesion(
                        "PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of(999_999_999L)))),
            null)
        .andExpect(jsonPath("$.codigo").value("DOCENTE_INEXISTENTE"));
    registrar(
            director,
            registro(
                tipo,
                999_999_999L,
                List.of(sesion("PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of()))),
            null)
        .andExpect(jsonPath("$.codigo").value("MALLA_INEXISTENTE"));
    registrar(director, registro(tipo, mallaId, List.of()), null)
        .andExpect(status().isBadRequest());
    registrar(
            director,
            registro(
                "OTRO",
                mallaId,
                List.of(sesion("PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of()))),
            null)
        .andExpect(status().isBadRequest());
  }

  @Test
  void no_hay_modificacion_ni_borrado_y_la_base_de_datos_los_rechaza() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla();
    long docenteA = docente(director, "Docente ficticio A");
    long id =
        leer(registrar(
                director,
                registro(
                    "MESA_EXTRAORDINARIA",
                    mallaId,
                    List.of(
                        sesion(
                            "PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of(docenteA)))),
                documento()))
            .get("registro")
            .get("id")
            .asLong();
    mvc.perform(
            put("/api/mesas-cursos/" + id)
                .session(director)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/mesas-cursos/" + id).session(director).with(csrf()))
        .andExpect(status().isForbidden());
    String deVersion = "(SELECT id FROM mesa_curso_version WHERE mesa_curso_id = ?)";
    for (String sql :
        List.of(
            "UPDATE mesa_curso SET periodo = 'X' WHERE id = ?",
            "UPDATE mesa_curso_version SET motivo_cambio = 'X' WHERE mesa_curso_id = ?",
            "DELETE FROM mesa_curso_documento WHERE mesa_curso_id = ?",
            "UPDATE mesa_curso_sesion SET aplica_a = 'REPITENTES' WHERE version_id IN " + deVersion,
            "DELETE FROM mesa_curso_docente WHERE version_id IN " + deVersion)) {
      assertThatThrownBy(() -> jdbc.update(sql, id))
          .rootCause()
          .hasMessageContaining("solo inserción");
    }
  }

  @Test
  void sin_sesion_se_rechaza() throws Exception {
    mvc.perform(get("/api/mesas-cursos")).andExpect(status().isUnauthorized());
    mvc.perform(multipart("/api/mesas-cursos").with(csrf())).andExpect(status().isUnauthorized());
  }
}
