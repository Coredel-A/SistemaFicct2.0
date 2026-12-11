package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import tools.jackson.databind.JsonNode;

/**
 * Incremento 5, validación del 2026-12-11 (RF-21, CU-21; DEC-F-014): estados de convocatoria y
 * postulación, datos mínimos, recepción física por Secretaría sin acceso al CV, postulaciones fuera
 * de plazo y reemplazo auditado del CV. Datos y archivos ficticios.
 */
class FlujoPostulantesTests extends PruebaIntegracionApi {

  ResultActions enviar(MockHttpSession sesion, String url, Map<String, ?> datos) throws Exception {
    return mvc.perform(
        post(url)
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  long convocatoriaEn(MockHttpSession director, String... estados) throws Exception {
    long id =
        leer(enviar(
                    director,
                    "/api/convocatorias-docentes",
                    PostulantesDocentesTests.convocatoria(nombreUnico("Conv")))
                .andExpect(status().isCreated()))
            .path("convocatoria")
            .path("id")
            .asLong();
    for (String estado : estados) {
      estadoConvocatoria(director, id, estado).andExpect(status().isCreated());
    }
    return id;
  }

  ResultActions estadoConvocatoria(MockHttpSession sesion, long id, String estado)
      throws Exception {
    return enviar(
        sesion, "/api/convocatorias-docentes/" + id + "/estado", Map.of("estado", estado));
  }

  ResultActions estadoPostulacion(MockHttpSession sesion, long id, String estado, String resultado)
      throws Exception {
    Map<String, Object> datos = new HashMap<>();
    datos.put("estado", estado);
    datos.put("resultado", resultado);
    return enviar(sesion, "/api/postulaciones-docentes/" + id + "/estado", datos);
  }

  ResultActions postular(MockHttpSession sesion, long convocatoriaId, String recepcion)
      throws Exception {
    return mvc.perform(
        PostulantesDocentesTests.peticionPostulacion(
                convocatoriaId,
                cuerpo(
                    PostulantesDocentesTests.postulacion(
                        nombreUnico("Postulante Ficticio"), recepcion)),
                "cv.pdf",
                ArchivosDePrueba.pdf())
            .session(sesion)
            .with(csrf()));
  }

  ResultActions recibir(MockHttpSession sesion, long convocatoriaId, String recepcion)
      throws Exception {
    return mvc.perform(
        multipart("/api/convocatorias-docentes/" + convocatoriaId + "/recepciones")
            .file(
                new MockMultipartFile(
                    "datos",
                    "",
                    MediaType.APPLICATION_JSON_VALUE,
                    cuerpo(
                            PostulantesDocentesTests.postulacion(
                                nombreUnico("Postulante Ficticio"), recepcion))
                        .getBytes()))
            .file(
                new MockMultipartFile(
                    "curriculum", "cv.pdf", "application/pdf", ArchivosDePrueba.pdf()))
            .session(sesion)
            .with(csrf()));
  }

  long idPostulacion(ResultActions resultado) throws Exception {
    return leer(resultado.andExpect(status().isCreated())).path("postulacion").path("id").asLong();
  }

  @Test
  void la_convocatoria_sigue_borrador_abierta_cerrada_finalizada() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long id = convocatoriaEn(director);

    // En borrador no recibe postulaciones ni puede saltar estados.
    postular(director, id, "2026-11-10")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CONVOCATORIA_NO_RECIBE"));
    estadoConvocatoria(director, id, "CERRADA")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TRANSICION_NO_PERMITIDA"));

    estadoConvocatoria(director, id, "ABIERTA")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.convocatoria.estado").value("ABIERTA"));
    estadoConvocatoria(director, id, "CERRADA").andExpect(status().isCreated());
    estadoConvocatoria(director, id, "ABIERTA")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TRANSICION_NO_PERMITIDA"));
    estadoConvocatoria(director, id, "FINALIZADA")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.convocatoria.estado").value("FINALIZADA"))
        .andExpect(jsonPath("$.historial.length()").value(4));

    postular(director, id, "2026-11-10")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CONVOCATORIA_NO_RECIBE"));
    assertThat(auditoriaDeEntidad("CONVOCATORIA_ESTADO_CAMBIADO", "convocatoria_docente", id))
        .hasSize(3);
  }

  @Test
  void la_evaluacion_exige_convocatoria_cerrada_y_resultado() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoria = convocatoriaEn(director, "ABIERTA");
    long postulacion = idPostulacion(postular(director, convocatoria, "2026-11-10"));

    estadoPostulacion(director, postulacion, "EN_EVALUACION", null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CONVOCATORIA_NO_CERRADA"));

    estadoConvocatoria(director, convocatoria, "CERRADA").andExpect(status().isCreated());
    estadoPostulacion(director, postulacion, "SELECCIONADA", "Seleccionada")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TRANSICION_NO_PERMITIDA"));
    estadoPostulacion(director, postulacion, "EN_EVALUACION", null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.postulacion.estado").value("EN_EVALUACION"));

    // Con una postulación pendiente no se finaliza la convocatoria.
    estadoConvocatoria(director, convocatoria, "FINALIZADA")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("POSTULACIONES_PENDIENTES"));

    estadoPostulacion(director, postulacion, "NO_SELECCIONADA", " ")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RESULTADO_REQUERIDO"));
    estadoPostulacion(
            director, postulacion, "NO_SELECCIONADA", "Comunicado por correo (texto ficticio)")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.postulacion.estado").value("NO_SELECCIONADA"))
        .andExpect(jsonPath("$.historial.length()").value(3))
        .andExpect(jsonPath("$.historial[0].resultado").isNotEmpty());

    estadoConvocatoria(director, convocatoria, "FINALIZADA").andExpect(status().isCreated());
    assertThat(
            auditoriaDeEntidad("POSTULACION_ESTADO_CAMBIADO", "postulacion_docente", postulacion))
        .hasSize(2);
  }

  @Test
  void la_postulacion_fuera_de_plazo_no_pasa_a_evaluacion_ni_bloquea_el_cierre() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoria = convocatoriaEn(director, "ABIERTA", "CERRADA");
    long tardia =
        leer(postular(director, convocatoria, "2026-11-25")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.postulacion.estado").value("FUERA_DE_PLAZO")))
            .path("postulacion")
            .path("id")
            .asLong();

    estadoPostulacion(director, tardia, "EN_EVALUACION", null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TRANSICION_NO_PERMITIDA"));
    estadoConvocatoria(director, convocatoria, "FINALIZADA").andExpect(status().isCreated());
  }

  @Test
  void los_datos_minimos_se_validan_y_se_muestran_al_director() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoria = convocatoriaEn(director, "ABIERTA");

    Map<String, Object> incompleta =
        PostulantesDocentesTests.postulacion(nombreUnico("Postulante Ficticio"), "2026-11-10");
    incompleta.remove("tieneMaestria");
    incompleta.put("correo", "no-es-correo");
    mvc.perform(
            PostulantesDocentesTests.peticionPostulacion(
                    convocatoria, cuerpo(incompleta), "cv.pdf", ArchivosDePrueba.pdf())
                .session(director)
                .with(csrf()))
        .andExpect(status().isBadRequest());

    long id = idPostulacion(postular(director, convocatoria, "2026-11-10"));
    mvc.perform(get("/api/postulaciones-docentes/" + id).session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.datos.ci").value("0000000 FIC"))
        .andExpect(jsonPath("$.datos.correo").value("postulante.ficticio@example.org"))
        .andExpect(jsonPath("$.datos.tieneDiplomado").value(true))
        .andExpect(jsonPath("$.datos.tieneMaestria").value(false))
        .andExpect(jsonPath("$.datos.areaInteres").isNotEmpty())
        .andExpect(jsonPath("$.convocatoriaEstado").value("ABIERTA"))
        .andExpect(jsonPath("$.historial[0].estado").value("RECIBIDA"));
    // Los datos personales no llegan a la bitácora.
    assertThat(bitacoraCompleta())
        .doesNotContain("0000000 FIC")
        .doesNotContain("postulante.ficticio@example.org");
  }

  @Test
  void secretaria_registra_la_recepcion_fisica_sin_ver_cv_ni_evaluar() throws Exception {
    assertThat(MatrizPermisos.tienePermiso(Perfil.SECRETARIA, Permiso.RECIBIR_POSTULACIONES))
        .isTrue();
    assertThat(MatrizPermisos.tienePermiso(Perfil.COORDINACION, Permiso.RECIBIR_POSTULACIONES))
        .isFalse();

    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    long convocatoria = convocatoriaEn(director, "ABIERTA");

    mvc.perform(get("/api/convocatorias-docentes").session(secretaria)).andExpect(status().isOk());
    mvc.perform(get("/api/convocatorias-docentes/" + convocatoria).session(secretaria))
        .andExpect(status().isOk());

    JsonNode recepcion =
        leer(
            recibir(secretaria, convocatoria, "2026-11-10")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("RECIBIDA"))
                .andExpect(jsonPath("$.nombrePostulante").doesNotExist())
                .andExpect(jsonPath("$.curriculums").doesNotExist()));
    long id = recepcion.path("id").asLong();

    mvc.perform(get("/api/postulaciones-docentes/" + id).session(secretaria))
        .andExpect(status().isForbidden());
    mvc.perform(
            multipart("/api/postulaciones-docentes/" + id + "/curriculums")
                .file(
                    new MockMultipartFile(
                        "curriculum", "cv.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(secretaria)
                .with(csrf()))
        .andExpect(status().isForbidden());
    estadoPostulacion(secretaria, id, "EN_EVALUACION", null).andExpect(status().isForbidden());
    // Coordinación no registra recepciones.
    recibir(sesionDe(Perfil.COORDINACION), convocatoria, "2026-11-10")
        .andExpect(status().isForbidden());
    // Secretaría tampoco recibe en una convocatoria en borrador.
    recibir(secretaria, convocatoriaEn(director), "2026-11-10")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CONVOCATORIA_NO_RECIBE"));

    // El Director ve la postulación recibida, con su canal auditado.
    mvc.perform(get("/api/postulaciones-docentes/" + id).session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.curriculums.length()").value(1));
    assertThat(auditoriaDeEntidad("POSTULACION_DOCENTE_REGISTRADA", "postulacion_docente", id))
        .singleElement()
        .asString()
        .contains("RECEPCION_FISICA");
  }

  @Test
  void el_cv_se_reemplaza_solo_con_la_convocatoria_abierta() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoria = convocatoriaEn(director, "ABIERTA");
    long id = idPostulacion(postular(director, convocatoria, "2026-11-10"));

    mvc.perform(
            multipart("/api/postulaciones-docentes/" + id + "/curriculums")
                .file(
                    new MockMultipartFile(
                        "curriculum", "cv-nuevo.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(director)
                .with(csrf()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.curriculums.length()").value(2))
        .andExpect(jsonPath("$.postulacion.curriculums").value(2));
    assertThat(auditoriaDeEntidad("POSTULACION_CV_REEMPLAZADO", "postulacion_docente", id))
        .hasSize(1);

    estadoConvocatoria(director, convocatoria, "CERRADA").andExpect(status().isCreated());
    mvc.perform(
            multipart("/api/postulaciones-docentes/" + id + "/curriculums")
                .file(
                    new MockMultipartFile(
                        "curriculum", "cv-otro.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(director)
                .with(csrf()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CONVOCATORIA_NO_ABIERTA"));
  }

  @Test
  void los_estados_son_de_solo_insercion() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long convocatoria = convocatoriaEn(director, "ABIERTA");
    long postulacion = idPostulacion(postular(director, convocatoria, "2026-11-10"));
    for (Map.Entry<String, Long> caso :
        List.of(
            Map.entry(
                "UPDATE convocatoria_estado SET estado = 'FINALIZADA' WHERE convocatoria_id = ?",
                convocatoria),
            Map.entry("DELETE FROM postulacion_estado WHERE postulacion_id = ?", postulacion))) {
      assertThatThrownBy(() -> jdbc.update(caso.getKey(), caso.getValue()))
          .rootCause()
          .hasMessageContaining("solo inserción");
    }
  }
}
