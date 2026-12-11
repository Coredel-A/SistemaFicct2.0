package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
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
 * Incremento 4, decisiones validadas el 2026-12-11 (DECISION_REGISTER, §Validación del Incremento
 * 4): versión vigente de cada plan de malla, equivalencias entre planes (RF-20, CU-20), datos
 * mínimos de docentes (DEC-F-024) y oficio de remisión al CPD de mesas y cursos (DEC-F-017). Datos
 * ficticios.
 */
class ValidacionIncremento4Tests extends PruebaIntegracionApi {

  private JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  private ResultActions enviarJson(String ruta, MockHttpSession sesion, Map<String, ?> datos)
      throws Exception {
    return mvc.perform(
        post(ruta)
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  /** Versión de malla ficticia insertada directamente, con dos materias. */
  private long version(String carrera, String plan, int numero, long autor) {
    long id =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, plan_codigo, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', ?, ?, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            carrera,
            plan,
            numero,
            autor);
    int orden = 1;
    for (String sigla : List.of("PRB-101", "PRB-201")) {
      jdbc.update(
          """
          INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
          VALUES (?, ?, ?, 'Materia ficticia', 1)
          """,
          id,
          orden++,
          sigla);
    }
    return id;
  }

  private long materia(long versionId, String sigla) {
    return jdbc.queryForObject(
        "SELECT id FROM malla_materia WHERE version_id = ? AND sigla = ?",
        Long.class,
        versionId,
        sigla);
  }

  // ---------- malla vigente ----------

  @Test
  void solo_el_director_marca_la_version_vigente_de_cada_plan() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    String carrera = nombreUnico("PRB").toUpperCase();
    long antiguo = version(carrera, "PLAN-A", 1, autor);
    long nuevo1 = version(carrera, "PLAN-B", 2, autor);
    long nuevo2 = version(carrera, "PLAN-B", 3, autor);
    long sinPlan = version(carrera, null, 4, autor);
    Map<String, String> motivo = Map.of("motivo", "Resolución ficticia 01/2026");

    enviarJson("/api/mallas/" + antiguo + "/vigencia", coordinacion, motivo)
        .andExpect(status().isForbidden());
    enviarJson("/api/mallas/" + sinPlan + "/vigencia", director, motivo)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PLAN_REQUERIDO"));
    enviarJson("/api/mallas/" + antiguo + "/vigencia", director, Map.of("motivo", " "))
        .andExpect(status().isBadRequest());

    enviarJson("/api/mallas/" + antiguo + "/vigencia", director, motivo)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.version.vigente").value(true))
        .andExpect(jsonPath("$.vigencias[0].versionNumero").value(1));
    enviarJson("/api/mallas/" + antiguo + "/vigencia", director, motivo)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("YA_VIGENTE"));

    // Dos planes de la carrera pueden estar vigentes a la vez; dentro de un plan, solo una versión.
    enviarJson("/api/mallas/" + nuevo1 + "/vigencia", director, motivo)
        .andExpect(status().isCreated());
    enviarJson("/api/mallas/" + nuevo2 + "/vigencia", director, motivo)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.vigencias.length()").value(2));
    mvc.perform(get("/api/mallas/" + nuevo1).session(coordinacion))
        .andExpect(jsonPath("$.version.vigente").value(false));
    mvc.perform(get("/api/mallas/" + antiguo).session(coordinacion))
        .andExpect(jsonPath("$.version.vigente").value(true));

    // Retirar la vigencia deja el plan sin versión vigente (p. ej., plan extinguido).
    enviarJson("/api/mallas/" + nuevo1 + "/vigencia/retiro", director, motivo)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("NO_ES_VIGENTE"));
    enviarJson("/api/mallas/" + antiguo + "/vigencia/retiro", director, motivo)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.version.vigente").value(false))
        .andExpect(jsonPath("$.vigencias[0].versionId").doesNotExist());
    mvc.perform(get("/api/mallas").param("carrera", carrera).session(coordinacion))
        .andExpect(jsonPath("$.elementos[?(@.vigente == true)].numero").value(3));

    assertThatThrownBy(() -> jdbc.update("DELETE FROM malla_vigencia"))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  // ---------- equivalencias ----------

  @Test
  void el_director_registra_y_anula_equivalencias_entre_planes() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    String carrera = nombreUnico("PRB").toUpperCase();
    long antiguo = version(carrera, "PLAN-A", 1, autor);
    long nuevo = version(carrera, "PLAN-B", 2, autor);
    long mismoPlan = version(carrera, "PLAN-A", 3, autor);
    long otraCarrera = version(nombreUnico("OTRA").toUpperCase(), "PLAN-C", 1, autor);

    Map<String, Object> datos = new HashMap<>();
    datos.put("materiaOrigenId", materia(antiguo, "PRB-101"));
    datos.put("materiaDestinoId", materia(nuevo, "PRB-201"));
    datos.put("resolucion", "Resolución ficticia 02/2026");

    enviarJson("/api/mallas/equivalencias", coordinacion, datos).andExpect(status().isForbidden());

    JsonNode registrada =
        leer(
            enviarJson("/api/mallas/equivalencias", director, datos)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origen.planCodigo").value("PLAN-A"))
                .andExpect(jsonPath("$.destino.sigla").value("PRB-201"))
                .andExpect(jsonPath("$.anulacion").doesNotExist()));
    long id = registrada.get("id").asLong();
    enviarJson("/api/mallas/equivalencias", director, datos)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("EQUIVALENCIA_DUPLICADA"));

    Map<String, Object> mismo = new HashMap<>(datos);
    mismo.put("materiaDestinoId", materia(mismoPlan, "PRB-201"));
    enviarJson("/api/mallas/equivalencias", director, mismo)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("MISMO_PLAN"));
    Map<String, Object> otra = new HashMap<>(datos);
    otra.put("materiaDestinoId", materia(otraCarrera, "PRB-201"));
    enviarJson("/api/mallas/equivalencias", director, otra)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CARRERA_DISTINTA"));
    Map<String, Object> sinResolucion = new HashMap<>(datos);
    sinResolucion.remove("resolucion");
    enviarJson("/api/mallas/equivalencias", director, sinResolucion)
        .andExpect(status().isBadRequest());

    // Los tres perfiles la consultan desde cualquiera de las dos versiones.
    mvc.perform(get("/api/mallas/" + nuevo + "/equivalencias").session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(id))
        .andExpect(jsonPath("$[0].resolucion").value("Resolución ficticia 02/2026"));

    Map<String, String> motivo = Map.of("motivo", "Registrada por error");
    enviarJson("/api/mallas/equivalencias/" + id + "/anulacion", coordinacion, motivo)
        .andExpect(status().isForbidden());
    enviarJson("/api/mallas/equivalencias/" + id + "/anulacion", director, motivo)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anulacion.motivo").value("Registrada por error"));
    enviarJson("/api/mallas/equivalencias/" + id + "/anulacion", director, motivo)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("YA_ANULADA"));
    // Anulada, se puede volver a registrar; la anulada se conserva.
    enviarJson("/api/mallas/equivalencias", director, datos).andExpect(status().isCreated());
    mvc.perform(get("/api/mallas/" + antiguo + "/equivalencias").session(director))
        .andExpect(jsonPath("$.length()").value(2));

    assertThatThrownBy(() -> jdbc.update("DELETE FROM malla_equivalencia_anulacion"))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  // ---------- docentes ----------

  @Test
  void el_docente_tiene_codigo_correo_y_categoria_con_historial() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    String codigo = nombreUnico("DOC");

    for (String falta : List.of("identificador", "correoInstitucional", "categoria")) {
      Map<String, Object> incompleto = DirectorioDocentesTests.docente("Docente ficticio", codigo);
      incompleto.remove(falta);
      enviarJson("/api/docentes", director, incompleto).andExpect(status().isBadRequest());
    }
    Map<String, Object> correoInvalido =
        DirectorioDocentesTests.docente("Docente ficticio", codigo);
    correoInvalido.put("correoInstitucional", "no-es-correo");
    enviarJson("/api/docentes", director, correoInvalido).andExpect(status().isBadRequest());

    Map<String, Object> datos = DirectorioDocentesTests.docente("Docente ficticio", codigo);
    datos.put("categoria", "INTERINO");
    datos.put("correoInstitucional", "Docente.Ficticio@Ejemplo.TEST");
    long id =
        leer(enviarJson("/api/docentes", director, datos)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.docente.categoria").value("INTERINO"))
                .andExpect(
                    jsonPath("$.docente.correoInstitucional")
                        .value("docente.ficticio@ejemplo.test")))
            .at("/docente/id")
            .asLong();

    Map<String, String> cambio =
        Map.of(
            "correoInstitucional", "docente.ficticio@ejemplo.test",
            "categoria", "TITULAR",
            "fuente", "Resolución ficticia 03/2026");
    enviarJson("/api/docentes/" + id + "/datos", secretaria, cambio)
        .andExpect(status().isForbidden());
    enviarJson("/api/docentes/" + id + "/datos", director, cambio)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.docente.categoria").value("TITULAR"))
        .andExpect(jsonPath("$.historialDatos.length()").value(2))
        .andExpect(jsonPath("$.historialDatos[1].categoria").value("INTERINO"));
    enviarJson("/api/docentes/" + id + "/datos", director, cambio)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_SIN_CAMBIO"));

    mvc.perform(get("/api/docentes").param("texto", codigo).session(secretaria))
        .andExpect(jsonPath("$.elementos[0].categoria").value("TITULAR"));
    assertThatThrownBy(() -> jdbc.update("UPDATE docente_datos SET categoria = 'INVITADO'"))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  // ---------- oficio al CPD ----------

  private ResultActions enviarMultipart(
      String ruta, MockHttpSession sesion, Map<String, ?> datos, byte[] documento)
      throws Exception {
    MockMultipartHttpServletRequestBuilder peticion = multipart(ruta);
    peticion.file(
        new MockMultipartFile(
            "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()));
    if (documento != null) {
      peticion.file(
          new MockMultipartFile("documento", "archivo.pdf", "application/pdf", documento));
    }
    return mvc.perform(peticion.session(sesion).with(csrf()));
  }

  @Test
  void el_oficio_al_cpd_se_registra_solo_en_una_version_aceptada() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    long malla = version(nombreUnico("PRB").toUpperCase(), "PLAN-A", 1, autor);
    long id =
        leer(enviarMultipart(
                    "/api/mesas-cursos",
                    coordinacion,
                    MesasYCursosTests.registro(
                        "MESA_EXAMINADORA",
                        malla,
                        List.of(
                            MesasYCursosTests.sesion(
                                "PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of()))),
                    null)
                .andExpect(status().isCreated()))
            .at("/registro/id")
            .asLong();
    String ruta = "/api/mesas-cursos/" + id + "/versiones/1/oficios";
    Map<String, String> oficio = Map.of("codigo", "OF-FICTICIO-001/2026", "fecha", "2026-12-15");

    enviarJson(ruta, coordinacion, oficio)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("PLAN_NO_ACEPTADO"));

    String estado = "/api/mesas-cursos/" + id + "/versiones/1/estado";
    enviarMultipart(estado, coordinacion, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isCreated());
    enviarMultipart(estado, coordinacion, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.pdf())
        .andExpect(status().isCreated());

    enviarJson(ruta, secretaria, oficio).andExpect(status().isForbidden());
    enviarJson(ruta, coordinacion, Map.of("codigo", "OF-1")).andExpect(status().isBadRequest());
    enviarJson(ruta, coordinacion, oficio)
        .andExpect(status().isCreated())
        .andExpect(
            jsonPath("$.seleccionada.version.oficios[0].codigo").value("OF-FICTICIO-001/2026"))
        .andExpect(jsonPath("$.seleccionada.version.oficios[0].fecha").value("2026-12-15"));
    // Una remisión posterior (p. ej., corrección autorizada) se agrega; la anterior se conserva.
    enviarJson(ruta, coordinacion, Map.of("codigo", "OF-FICTICIO-002/2026", "fecha", "2026-12-20"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.seleccionada.version.oficios.length()").value(2));
    mvc.perform(get("/api/mesas-cursos/" + id).session(secretaria))
        .andExpect(jsonPath("$.seleccionada.version.oficios.length()").value(2));

    assertThatThrownBy(() -> jdbc.update("DELETE FROM mesa_curso_oficio"))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }
}
