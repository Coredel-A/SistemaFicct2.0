package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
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
 * Incremento 5, primer recorrido de MOD-10 (RF-21, CU-21 parciales; DEC-F-014, DEC-F-024):
 * convocatoria con fechas y criterios propios, y postulación registrada junto con su CV PDF, todo
 * restringido a Dirección y separado del directorio de docentes activos. Nombres, criterios y
 * archivos ficticios.
 */
class PostulantesDocentesTests extends PruebaIntegracionApi {

  static Map<String, Object> convocatoria(String titulo) {
    Map<String, Object> c = new HashMap<>();
    c.put("titulo", titulo);
    c.put("fechaInicio", "2026-11-02");
    c.put("fechaCierre", "2026-11-20");
    c.put("criterios", "Criterio ficticio A.\nCriterio ficticio B.");
    return c;
  }

  static Map<String, Object> postulacion(String nombre, String recepcion) {
    Map<String, Object> p = new HashMap<>();
    p.put("nombrePostulante", nombre);
    p.put("ci", "0000000 FIC");
    p.put("correo", "postulante.ficticio@example.org");
    p.put("telefono", "70000000");
    p.put("tieneDiplomado", true);
    p.put("tieneMaestria", false);
    p.put("areaInteres", "Bases de datos (área ficticia)");
    p.put("fechaRecepcion", recepcion);
    p.put("observacion", "Recibida por correo oficial (dato ficticio)");
    return p;
  }

  /** Petición de registro de postulación: datos en JSON y, si se indica, el CV. */
  static MockMultipartHttpServletRequestBuilder peticionPostulacion(
      long convocatoriaId, String datosJson, String archivo, byte[] bytes) {
    MockMultipartHttpServletRequestBuilder peticion =
        multipart("/api/convocatorias-docentes/" + convocatoriaId + "/postulaciones");
    peticion.file(
        new MockMultipartFile("datos", "", MediaType.APPLICATION_JSON_VALUE, datosJson.getBytes()));
    if (bytes != null) {
      peticion.file(new MockMultipartFile("curriculum", archivo, "application/pdf", bytes));
    }
    return peticion;
  }

  ResultActions enviar(MockHttpSession sesion, String url, Map<String, ?> datos) throws Exception {
    return mvc.perform(
        post(url)
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  ResultActions postular(
      MockHttpSession sesion,
      long convocatoriaId,
      Map<String, ?> datos,
      String archivo,
      byte[] bytes)
      throws Exception {
    return mvc.perform(
        peticionPostulacion(convocatoriaId, cuerpo(datos), archivo, bytes)
            .session(sesion)
            .with(csrf()));
  }

  JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  long crearConvocatoria(MockHttpSession director) throws Exception {
    long id =
        leer(enviar(director, "/api/convocatorias-docentes", convocatoria(nombreUnico("Conv")))
                .andExpect(status().isCreated()))
            .path("convocatoria")
            .path("id")
            .asLong();
    abrir(director, id);
    return id;
  }

  /** Las convocatorias nacen en borrador; solo reciben postulaciones una vez abiertas. */
  void abrir(MockHttpSession director, long convocatoriaId) throws Exception {
    cambiarConvocatoria(director, convocatoriaId, "ABIERTA").andExpect(status().isCreated());
  }

  ResultActions cambiarConvocatoria(MockHttpSession sesion, long convocatoriaId, String estado)
      throws Exception {
    return enviar(
        sesion,
        "/api/convocatorias-docentes/" + convocatoriaId + "/estado",
        Map.of("estado", estado));
  }

  JsonNode crearPostulacion(MockHttpSession director, long convocatoriaId, String nombre)
      throws Exception {
    return leer(
        postular(
                director,
                convocatoriaId,
                postulacion(nombre, "2026-11-10"),
                "cv.pdf",
                ArchivosDePrueba.pdf())
            .andExpect(status().isCreated()));
  }

  long postulacionCount() {
    return jdbc.queryForObject("SELECT count(*) FROM postulacion_docente", Long.class);
  }

  @Test
  void solo_el_director_tiene_los_permisos_de_postulantes_y_cv() {
    List<Permiso> propios =
        List.of(
            Permiso.CONSULTAR_POSTULANTES,
            Permiso.REGISTRAR_POSTULANTES,
            Permiso.GESTIONAR_CV_POSTULANTES);
    assertThat(MatrizPermisos.permisosDe(Perfil.DIRECTOR)).containsAll(propios);
    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      assertThat(MatrizPermisos.permisosDe(perfil)).doesNotContainAnyElementsOf(propios);
    }
  }

  @Test
  void direccion_registra_convocatoria_y_postulacion_con_cv_y_descarga_el_original()
      throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String titulo = nombreUnico("Convocatoria ficticia");
    JsonNode creada =
        leer(
            enviar(director, "/api/convocatorias-docentes", convocatoria(titulo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.convocatoria.titulo").value(titulo))
                .andExpect(jsonPath("$.convocatoria.postulaciones").value(0))
                .andExpect(
                    jsonPath("$.criterios").value("Criterio ficticio A.\nCriterio ficticio B."))
                .andExpect(jsonPath("$.fuente").doesNotExist())
                .andExpect(jsonPath("$.aviso").isNotEmpty()));
    long convocatoriaId = creada.path("convocatoria").path("id").asLong();
    assertThat(creada.path("convocatoria").path("estado").asText()).isEqualTo("BORRADOR");
    abrir(director, convocatoriaId);

    String nombre = nombreUnico("Postulante Ficticio");
    byte[] pdf = ArchivosDePrueba.pdf();
    String archivo = nombreUnico("cv-ficticio") + ".pdf";
    JsonNode registrada =
        leer(
            postular(director, convocatoriaId, postulacion(nombre, "2026-11-10"), archivo, pdf)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.postulacion.nombrePostulante").value(nombre))
                .andExpect(jsonPath("$.postulacion.curriculums").value(1))
                .andExpect(jsonPath("$.curriculums.length()").value(1))
                .andExpect(jsonPath("$.curriculums[0].formato").value("PDF"))
                .andExpect(jsonPath("$.curriculums[0].nombre").value(archivo)));
    long postulacionId = registrada.path("postulacion").path("id").asLong();
    long cvId = registrada.path("curriculums").path(0).path("id").asLong();
    // La clave de almacenamiento nunca sale de la API.
    assertThat(registrada.toString()).doesNotContain("clave");

    mvc.perform(
            get("/api/postulaciones-docentes/" + postulacionId + "/curriculums/" + cvId)
                .session(director))
        .andExpect(status().isOk())
        .andExpect(content().bytes(pdf))
        .andExpect(header().string("Cache-Control", "private, no-store"))
        .andExpect(header().string("Content-Security-Policy", "sandbox"));

    mvc.perform(
            get("/api/convocatorias-docentes/" + convocatoriaId + "/postulaciones")
                .session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].nombrePostulante").value(nombre))
        .andExpect(jsonPath("$.elementos[0].recibidaFueraDeFechas").value(false))
        .andExpect(jsonPath("$.elementos[0].estado").value("RECIBIDA"));

    assertThat(
            auditoriaDeEntidad(
                "CONVOCATORIA_DOCENTE_REGISTRADA", "convocatoria_docente", convocatoriaId))
        .hasSize(1);
    assertThat(
            auditoriaDeEntidad(
                "POSTULACION_DOCENTE_REGISTRADA", "postulacion_docente", postulacionId))
        .hasSize(1);
    assertThat(auditoriaDeEntidad("POSTULACION_CV_AGREGADO", "postulacion_docente", postulacionId))
        .hasSize(1);
    assertThat(
            auditoriaDeEntidad("POSTULACION_CV_DESCARGADO", "postulacion_docente", postulacionId))
        .hasSize(1);
    // La bitácora no guarda el nombre del postulante ni el del archivo.
    assertThat(bitacoraCompleta()).doesNotContain(nombre).doesNotContain(archivo);
  }

  @Test
  void coordinacion_y_secretaria_no_acceden_a_postulaciones_ni_al_cv() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoriaId = crearConvocatoria(director);
    JsonNode registrada =
        crearPostulacion(director, convocatoriaId, nombreUnico("Postulante Ficticio"));
    long postulacionId = registrada.path("postulacion").path("id").asLong();
    long cvId = registrada.path("curriculums").path(0).path("id").asLong();

    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      MockHttpSession sesion = sesionDe(perfil);
      List<String> urls =
          new java.util.ArrayList<>(
              List.of(
                  "/api/convocatorias-docentes/" + convocatoriaId + "/postulaciones",
                  "/api/postulaciones-docentes/" + postulacionId,
                  "/api/postulaciones-docentes/" + postulacionId + "/curriculums/" + cvId));
      if (perfil == Perfil.COORDINACION) {
        // Secretaría ve las convocatorias para registrar recepciones físicas (DEC Inc. 5).
        urls.add("/api/convocatorias-docentes");
        urls.add("/api/convocatorias-docentes/" + convocatoriaId);
        urls.add("/api/postulaciones-docentes/configuracion-cv");
      }
      for (String url : urls) {
        mvc.perform(get(url).session(sesion))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
      }
      for (String url :
          List.of(
              "/api/convocatorias-docentes/" + convocatoriaId + "/estado",
              "/api/postulaciones-docentes/" + postulacionId + "/estado")) {
        enviar(sesion, url, Map.of("estado", "CERRADA")).andExpect(status().isForbidden());
      }
      enviar(sesion, "/api/convocatorias-docentes", convocatoria("Intento"))
          .andExpect(status().isForbidden());
      postular(
              sesion,
              convocatoriaId,
              postulacion("Intento", "2026-11-10"),
              "cv.pdf",
              ArchivosDePrueba.pdf())
          .andExpect(status().isForbidden());
    }
    assertThat(
            auditoriaDeEntidad("POSTULACION_CV_DESCARGADO", "postulacion_docente", postulacionId))
        .isEmpty();
    mvc.perform(get("/api/postulaciones-docentes/" + postulacionId + "/curriculums/" + cvId))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void un_postulante_no_se_convierte_en_docente_activo() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    Long docentesAntes = jdbc.queryForObject("SELECT count(*) FROM docente", Long.class);
    Long vigenciasAntes = jdbc.queryForObject("SELECT count(*) FROM docente_vigencia", Long.class);

    String nombre = nombreUnico("Postulante Separado");
    crearPostulacion(director, crearConvocatoria(director), nombre);

    assertThat(jdbc.queryForObject("SELECT count(*) FROM docente", Long.class))
        .isEqualTo(docentesAntes);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM docente_vigencia", Long.class))
        .isEqualTo(vigenciasAntes);
    mvc.perform(get("/api/docentes").param("texto", nombre).session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(0));

    // Ninguna tabla de postulantes referencia al directorio de docentes.
    Long referencias =
        jdbc.queryForObject(
            """
            SELECT count(*) FROM information_schema.referential_constraints r
            JOIN information_schema.table_constraints o
              ON o.constraint_name = r.constraint_name
            JOIN information_schema.table_constraints d
              ON d.constraint_name = r.unique_constraint_name
            WHERE o.table_name IN ('convocatoria_docente', 'postulacion_docente', 'postulacion_cv')
              AND d.table_name IN ('docente', 'docente_vigencia')
            """,
            Long.class);
    assertThat(referencias).isZero();
  }

  @Test
  void sin_un_cv_pdf_valido_no_se_registra_la_postulacion() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoriaId = crearConvocatoria(director);
    Map<String, Object> datos = postulacion(nombreUnico("Postulante Ficticio"), "2026-11-10");
    long antes = postulacionCount();

    postular(director, convocatoriaId, datos, null, null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CV_REQUERIDO"));
    postular(director, convocatoriaId, datos, "foto.png", ArchivosDePrueba.png())
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.codigo").value("CV_NO_PDF"));
    postular(director, convocatoriaId, datos, "cv.pdf", ArchivosDePrueba.ejecutable())
        .andExpect(status().isUnsupportedMediaType());
    postular(director, convocatoriaId, datos, "cv.pdf", ArchivosDePrueba.pdfCifrado())
        .andExpect(status().is4xxClientError());
    postular(director, convocatoriaId, datos, "grande.pdf", ArchivosDePrueba.tamano(64 * 1024 + 1))
        .andExpect(status().isContentTooLarge())
        .andExpect(jsonPath("$.codigo").value("ARCHIVO_DEMASIADO_GRANDE"));

    assertThat(postulacionCount()).isEqualTo(antes);
    // Los rechazos quedan en la bitácora asociados a la convocatoria, sin datos del archivo.
    assertThat(
            auditoriaDeEntidad("POSTULACION_CV_RECHAZADO", "convocatoria_docente", convocatoriaId))
        .hasSize(5);

    // Justo en el límite se admite.
    postular(director, convocatoriaId, datos, "cv.pdf", ArchivosDePrueba.tamano(64 * 1024))
        .andExpect(status().isCreated());
  }

  @Test
  void valida_fechas_y_senala_recepciones_fuera_de_la_convocatoria_sin_rechazarlas()
      throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    Map<String, Object> invertida = convocatoria("Fechas invertidas");
    invertida.put("fechaInicio", "2026-11-20");
    invertida.put("fechaCierre", "2026-11-02");
    enviar(director, "/api/convocatorias-docentes", invertida)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHAS_INVALIDAS"));
    Map<String, Object> sinCriterios = convocatoria("Sin criterios");
    sinCriterios.put("criterios", " ");
    enviar(director, "/api/convocatorias-docentes", sinCriterios)
        .andExpect(status().isBadRequest());

    long convocatoriaId = crearConvocatoria(director);
    postular(
            director,
            convocatoriaId,
            postulacion("Postulante Tardío Ficticio", "2026-11-25"),
            "cv.pdf",
            ArchivosDePrueba.pdf())
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.postulacion.recibidaFueraDeFechas").value(true))
        .andExpect(jsonPath("$.postulacion.estado").value("FUERA_DE_PLAZO"));
    postular(
            director,
            999999999L,
            postulacion("Postulante Ficticio", "2026-11-10"),
            "cv.pdf",
            ArchivosDePrueba.pdf())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("CONVOCATORIA_NO_ENCONTRADA"));
  }

  @Test
  void los_registros_de_postulantes_son_de_solo_insercion() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoriaId = crearConvocatoria(director);
    long postulacionId =
        crearPostulacion(director, convocatoriaId, nombreUnico("Postulante Ficticio"))
            .path("postulacion")
            .path("id")
            .asLong();

    for (String sql :
        List.of(
            "UPDATE convocatoria_docente SET criterios = 'otro' WHERE id = ?",
            "UPDATE postulacion_docente SET nombre_postulante = 'otro' WHERE id = ?",
            "DELETE FROM postulacion_cv WHERE postulacion_id = ?")) {
      long id = sql.contains("convocatoria_docente") ? convocatoriaId : postulacionId;
      assertThatThrownBy(() -> jdbc.update(sql, id))
          .rootCause()
          .hasMessageContaining("solo inserción");
    }
  }

  @Test
  void la_configuracion_del_cv_solo_admite_pdf() throws Exception {
    mvc.perform(
            get("/api/postulaciones-docentes/configuracion-cv").session(sesionDe(Perfil.DIRECTOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.cargaHabilitada").value(true))
        .andExpect(jsonPath("$.extensiones.length()").value(1))
        .andExpect(jsonPath("$.extensiones[0]").value("pdf"))
        .andExpect(jsonPath("$.tamanoMaximoBytes").value(64 * 1024));
  }
}
