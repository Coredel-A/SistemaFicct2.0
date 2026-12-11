package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 4, etapa A (MOD-08; FEAT-ACAD-001; RF-20 parcial; CU-18 y CU-20 parciales): malla
 * curricular versionada, inmutable, con semestres, electivas y prerrequisitos registrados tal como
 * los presenta la fuente. Materias y carreras ficticias; no se usa la malla oficial.
 */
class MallaCurricularTests extends PruebaIntegracionApi {

  /** Petición multipart de registro: datos JSON y, si se indica, el documento fuente. */
  private MockMultipartHttpServletRequestBuilder peticion(
      Map<String, ?> datos, MockMultipartFile documento) throws Exception {
    MockMultipartHttpServletRequestBuilder p =
        multipart("/api/mallas")
            .file(
                new MockMultipartFile(
                    "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()));
    if (documento != null) {
      p.file(documento);
    }
    return p;
  }

  private static MockMultipartFile pdf() {
    return new MockMultipartFile(
        "documento", "resolucion-ficticia.pdf", "application/pdf", ArchivosDePrueba.pdf());
  }

  private ResultActions registrar(
      MockHttpSession sesion, Map<String, ?> datos, MockMultipartFile documento) throws Exception {
    return mvc.perform(peticion(datos, documento).session(sesion).with(csrf()));
  }

  private ResultActions registrar(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    return registrar(sesion, datos, pdf());
  }

  private JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  private static Map<String, Object> materia(String sigla, Integer semestre) {
    Map<String, Object> m = new HashMap<>();
    m.put("sigla", sigla);
    m.put("nombre", "Materia ficticia " + sigla);
    m.put("semestre", semestre);
    m.put("electiva", false);
    return m;
  }

  private static Map<String, Object> electiva(String sigla, Integer semestre, String grupo) {
    Map<String, Object> m = materia(sigla, semestre);
    m.put("electiva", true);
    m.put("grupoElectivo", grupo);
    return m;
  }

  private static Map<String, Object> relacion(String origen, String destino) {
    return Map.of("origen", origen, "destino", destino);
  }

  /** Malla ficticia mínima: dos semestres, una electiva sin semestre y dos prerrequisitos. */
  private static Map<String, Object> malla(String carrera) {
    Map<String, Object> datos = new HashMap<>();
    datos.put("carreraCodigo", carrera);
    datos.put("carreraNombre", "Carrera ficticia " + carrera);
    datos.put("planCodigo", "PLAN-PRUEBA");
    datos.put("vigenteDesde", "2026-01-01");
    datos.put("duracionAnios", 3);
    datos.put("cantidadSemestres", 6);
    datos.put(
        "materias",
        new ArrayList<>(
            List.of(
                materia("PRB-101", 1),
                materia("PRB-102", 1),
                materia("PRB-201", 2),
                electiva("PRB-E01", null, "Electivas ficticias A"))));
    datos.put(
        "relaciones",
        new ArrayList<>(List.of(relacion("PRB-101", "PRB-201"), relacion("PRB-102", "PRB-201"))));
    return datos;
  }

  private long contarVersiones(String carrera) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM malla_version WHERE carrera_codigo = ?",
        Long.class,
        carrera.toUpperCase(Locale.ROOT));
  }

  // ---------- permisos ----------

  @Test
  void la_matriz_permite_consultar_a_los_tres_perfiles_y_registrar_solo_al_director() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil)).contains(Permiso.CONSULTAR_MALLA);
    }
    assertThat(MatrizPermisos.permisosDe(Perfil.DIRECTOR)).contains(Permiso.ADMINISTRAR_MALLA);
    assertThat(MatrizPermisos.permisosDe(Perfil.COORDINACION))
        .doesNotContain(Permiso.ADMINISTRAR_MALLA);
    assertThat(MatrizPermisos.permisosDe(Perfil.SECRETARIA))
        .doesNotContain(Permiso.ADMINISTRAR_MALLA);
  }

  @Test
  void coordinacion_y_secretaria_consultan_pero_no_registran_y_el_rechazo_se_audita()
      throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String carrera = nombreUnico("PRB");
    long id =
        leer(registrar(director, malla(carrera)).andExpect(status().isCreated()))
            .get("version")
            .get("id")
            .asLong();

    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      MockHttpSession sesion = sesionDe(perfil);
      mvc.perform(get("/api/mallas").session(sesion)).andExpect(status().isOk());
      mvc.perform(get("/api/mallas/" + id).session(sesion))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.materias.length()").value(4));
      registrar(sesion, malla(carrera)).andExpect(status().isForbidden());
    }
    assertThat(contarVersiones(carrera)).isOne();
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM bitacora_auditoria
                WHERE accion = 'ACCESO_DENEGADO' AND detalle::text LIKE '%/api/mallas%'
                """,
                Long.class))
        .isGreaterThanOrEqualTo(2);
  }

  @Test
  void sin_sesion_o_sin_permiso_se_rechaza_por_url_y_por_metodo() throws Exception {
    mvc.perform(get("/api/mallas")).andExpect(status().isUnauthorized());
    var sinPermisos = user("sin-permisos").authorities(List.of());
    mvc.perform(get("/api/mallas").with(sinPermisos)).andExpect(status().isForbidden());
    mvc.perform(peticion(malla(nombreUnico("PRB")), pdf()).with(sinPermisos).with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void no_existen_operaciones_para_modificar_ni_borrar_una_version() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long id =
        leer(registrar(director, malla(nombreUnico("PRB"))).andExpect(status().isCreated()))
            .get("version")
            .get("id")
            .asLong();
    mvc.perform(
            put("/api/mallas/" + id)
                .session(director)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/mallas/" + id).session(director).with(csrf()))
        .andExpect(status().isForbidden());
  }

  // ---------- registro y consulta ----------

  @Test
  void el_director_registra_una_version_con_semestres_electivas_y_prerrequisitos()
      throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String carrera = nombreUnico("prb");

    JsonNode detalle = leer(registrar(director, malla(carrera)).andExpect(status().isCreated()));
    JsonNode version = detalle.get("version");
    long id = version.get("id").asLong();

    assertThat(version.get("carreraCodigo").asString()).isEqualTo(carrera.toUpperCase(Locale.ROOT));
    assertThat(version.get("numero").asInt()).isEqualTo(1);
    assertThat(version.get("fuente").asString())
        .isEqualTo("Documento fuente: resolucion-ficticia.pdf");
    assertThat(version.get("duracionAnios").asInt()).isEqualTo(3);
    assertThat(version.get("cantidadSemestres").asInt()).isEqualTo(6);
    assertThat(version.get("documento").get("nombre").asString())
        .isEqualTo("resolucion-ficticia.pdf");
    assertThat(version.get("documento").get("formato").asString()).isEqualTo("PDF");
    assertThat(version.get("documento").get("sha256").asString()).hasSize(64);
    assertThat(version.get("vigenteDesde").asString()).isEqualTo("2026-01-01");
    assertThat(version.get("materias").asInt()).isEqualTo(4);
    assertThat(version.get("electivas").asInt()).isEqualTo(1);
    assertThat(version.get("relaciones").asInt()).isEqualTo(2);
    assertThat(version.get("basadaEnId").isNull()).isTrue();

    JsonNode materias = detalle.get("materias");
    assertThat(materias.get(0).get("sigla").asString()).isEqualTo("PRB-101");
    assertThat(materias.get(0).get("semestre").asInt()).isEqualTo(1);
    assertThat(materias.get(2).get("semestre").asInt()).isEqualTo(2);
    JsonNode electiva = materias.get(3);
    assertThat(electiva.get("electiva").asBoolean()).isTrue();
    assertThat(electiva.get("semestre").isNull()).isTrue();
    assertThat(electiva.get("grupoElectivo").asString()).isEqualTo("Electivas ficticias A");

    JsonNode relaciones = detalle.get("relaciones");
    assertThat(relaciones).hasSize(2);
    assertThat(relaciones.get(0).get("tipo").asString()).isEqualTo("PRERREQUISITO");
    assertThat(relaciones.get(0).get("origen").asString()).isEqualTo("PRB-101");
    assertThat(relaciones.get(0).get("destino").asString()).isEqualTo("PRB-201");

    assertThat(detalle.get("aviso").asString())
        .contains("no acredita que sea la malla oficial vigente")
        .contains("no aplica los prerrequisitos");

    mvc.perform(get("/api/mallas/" + id).session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.relaciones.length()").value(2));
    assertThat(auditoriaDeEntidad("MALLA_VERSION_REGISTRADA", "malla_version", id)).hasSize(1);
  }

  @Test
  void una_version_nueva_basada_en_otra_no_modifica_la_anterior() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String carrera = nombreUnico("PRB");
    JsonNode v1 = leer(registrar(director, malla(carrera)).andExpect(status().isCreated()));
    long idV1 = v1.get("version").get("id").asLong();

    Map<String, Object> cambio = malla(carrera);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> materias = (List<Map<String, Object>>) cambio.get("materias");
    materias.get(0).put("nombre", "Nombre corregido ficticio");
    materias.add(materia("PRB-301", 3));
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> relaciones = (List<Map<String, Object>>) cambio.get("relaciones");
    relaciones.add(relacion("PRB-201", "PRB-301"));
    cambio.put("basadaEnId", idV1);

    JsonNode v2 = leer(registrar(director, cambio).andExpect(status().isCreated()));
    assertThat(v2.get("version").get("numero").asInt()).isEqualTo(2);
    assertThat(v2.get("version").get("basadaEnId").asLong()).isEqualTo(idV1);
    assertThat(v2.get("version").get("basadaEnNumero").asInt()).isEqualTo(1);
    assertThat(v2.get("materias")).hasSize(5);

    JsonNode v1Despues = leer(mvc.perform(get("/api/mallas/" + idV1).session(director)));
    assertThat(v1Despues).isEqualTo(v1);
    assertThat(v1Despues.get("materias").get(0).get("nombre").asString())
        .isEqualTo("Materia ficticia PRB-101");

    JsonNode lista =
        leer(mvc.perform(get("/api/mallas").param("carrera", carrera).session(director)));
    assertThat(lista.get("total").asLong()).isEqualTo(2);
    lista = lista.get("elementos");
    assertThat(lista).hasSize(2);
    assertThat(lista.get(0).get("numero").asInt()).isEqualTo(2);
    assertThat(lista.get(1).get("numero").asInt()).isEqualTo(1);
  }

  @Test
  void la_numeracion_es_independiente_por_carrera() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String carreraA = nombreUnico("PRA");
    String carreraB = nombreUnico("PRB");
    registrar(director, malla(carreraA)).andExpect(status().isCreated());
    registrar(director, malla(carreraA)).andExpect(status().isCreated());
    registrar(director, malla(carreraB))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.version.numero").value(1));
    assertThat(contarVersiones(carreraA)).isEqualTo(2);
  }

  // ---------- validaciones ----------

  @Test
  @SuppressWarnings("unchecked")
  void rechaza_datos_inconsistentes_sin_registrar_nada() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String carrera = nombreUnico("PRB");

    Map<String, Object> duplicada = malla(carrera);
    ((List<Object>) duplicada.get("materias")).add(materia("prb-101", 3));
    registrar(director, duplicada)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("SIGLA_DUPLICADA"));

    Map<String, Object> inexistente = malla(carrera);
    ((List<Object>) inexistente.get("relaciones")).add(relacion("PRB-101", "PRB-999"));
    registrar(director, inexistente)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RELACION_MATERIA_INEXISTENTE"));

    Map<String, Object> aSiMisma = malla(carrera);
    ((List<Object>) aSiMisma.get("relaciones")).add(relacion("PRB-101", "prb-101"));
    registrar(director, aSiMisma)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RELACION_A_SI_MISMA"));

    Map<String, Object> repetida = malla(carrera);
    ((List<Object>) repetida.get("relaciones")).add(relacion("prb-101", "PRB-201"));
    registrar(director, repetida)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RELACION_DUPLICADA"));

    Map<String, Object> sinSemestre = malla(carrera);
    ((List<Object>) sinSemestre.get("materias")).add(materia("PRB-401", null));
    registrar(director, sinSemestre)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("SEMESTRE_REQUERIDO"));

    Map<String, Object> grupoSinElectiva = malla(carrera);
    Map<String, Object> obligatoria = materia("PRB-402", 4);
    obligatoria.put("grupoElectivo", "Grupo ficticio");
    ((List<Object>) grupoSinElectiva.get("materias")).add(obligatoria);
    registrar(director, grupoSinElectiva)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("GRUPO_ELECTIVO_SIN_ELECTIVA"));

    Map<String, Object> baseInexistente = malla(carrera);
    baseInexistente.put("basadaEnId", Long.MAX_VALUE);
    registrar(director, baseInexistente)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("BASE_INEXISTENTE"));

    Map<String, Object> fueraDeRango = malla(carrera);
    ((List<Object>) fueraDeRango.get("materias")).add(materia("PRB-701", 7));
    registrar(director, fueraDeRango)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("SEMESTRE_FUERA_DE_RANGO"))
        .andExpect(jsonPath("$.detalles[0]").value("PRB-701"));

    Map<String, Object> sinDuracion = malla(carrera);
    sinDuracion.remove("duracionAnios");
    registrar(director, sinDuracion).andExpect(status().isBadRequest());

    Map<String, Object> sinSemestres = malla(carrera);
    sinSemestres.put("cantidadSemestres", 0);
    registrar(director, sinSemestres).andExpect(status().isBadRequest());

    Map<String, Object> sinMaterias = malla(carrera);
    sinMaterias.put("materias", List.of());
    sinMaterias.put("relaciones", List.of());
    registrar(director, sinMaterias).andExpect(status().isBadRequest());

    assertThat(contarVersiones(carrera)).isZero();
  }

  @Test
  void consultar_una_version_inexistente_devuelve_404() throws Exception {
    mvc.perform(get("/api/mallas/" + Long.MAX_VALUE).session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("MALLA_NO_ENCONTRADA"));
  }

  // ---------- documento fuente ----------

  @Test
  void sin_documento_o_con_un_formato_no_admitido_no_se_registra_y_el_rechazo_se_audita()
      throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String carrera = nombreUnico("PRB");

    registrar(director, malla(carrera), null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
    registrar(
            director,
            malla(carrera),
            new MockMultipartFile(
                "documento",
                "programa.exe",
                "application/octet-stream",
                ArchivosDePrueba.ejecutable()))
        .andExpect(status().is4xxClientError());

    assertThat(contarVersiones(carrera)).isZero();
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM bitacora_auditoria
                WHERE accion = 'MALLA_DOCUMENTO_RECHAZADO' AND detalle::text LIKE ?
                """,
                Long.class,
                "%" + carrera.toUpperCase(Locale.ROOT) + "%"))
        .isEqualTo(2);
  }

  @Test
  void los_tres_perfiles_descargan_el_documento_original_y_la_descarga_se_audita()
      throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long id =
        leer(registrar(director, malla(nombreUnico("PRB"))).andExpect(status().isCreated()))
            .get("version")
            .get("id")
            .asLong();

    for (Perfil perfil : Perfil.values()) {
      mvc.perform(get("/api/mallas/" + id + "/documento").session(sesionDe(perfil)))
          .andExpect(status().isOk())
          .andExpect(content().contentType("application/pdf"))
          .andExpect(content().bytes(ArchivosDePrueba.pdf()))
          .andExpect(header().string("Content-Security-Policy", "sandbox"))
          .andExpect(
              header()
                  .string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment")));
    }
    assertThat(auditoriaDeEntidad("MALLA_DOCUMENTO_DESCARGADO", "malla_version", id)).hasSize(3);

    mvc.perform(get("/api/mallas/" + Long.MAX_VALUE + "/documento").session(director))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_NO_ENCONTRADO"));
  }

  @Test
  void la_configuracion_del_documento_es_solo_para_quien_administra() throws Exception {
    mvc.perform(get("/api/mallas/configuracion-documento").session(sesionDe(Perfil.DIRECTOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.cargaHabilitada").value(true))
        .andExpect(jsonPath("$.extensiones").isArray());
    mvc.perform(get("/api/mallas/configuracion-documento").session(sesionDe(Perfil.COORDINACION)))
        .andExpect(status().isForbidden());
  }

  // ---------- integridad ----------

  @Test
  void la_base_de_datos_rechaza_modificar_o_borrar_la_malla() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long id =
        leer(registrar(director, malla(nombreUnico("PRB"))).andExpect(status().isCreated()))
            .get("version")
            .get("id")
            .asLong();

    assertThatThrownBy(
            () -> jdbc.update("UPDATE malla_version SET fuente = 'otra' WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(
            () -> jdbc.update("UPDATE malla_materia SET nombre = 'otro' WHERE version_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM malla_relacion WHERE version_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() ->
            jdbc.update(
                "UPDATE malla_documento SET nombre_original = 'x' WHERE version_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.execute("TRUNCATE malla_version CASCADE"))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM malla_materia WHERE version_id = ?", Long.class, id))
        .isEqualTo(4);
  }
}
