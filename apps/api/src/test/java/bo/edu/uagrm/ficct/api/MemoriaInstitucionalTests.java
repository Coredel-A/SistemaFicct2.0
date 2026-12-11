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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 5, MOD-12 (RF-23, CU-23; validación del 2026-12-11): titulados con acta, trabajos de
 * grado e investigaciones, pasantías con visto bueno del Director y eventos con asistencia mínima y
 * certificados vinculados. Personas, registros y archivos ficticios.
 */
class MemoriaInstitucionalTests extends PruebaIntegracionApi {

  static String registro() {
    return "F" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
  }

  ResultActions enviarJson(MockHttpSession sesion, String url, Map<String, ?> datos)
      throws Exception {
    return mvc.perform(
        post(url)
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  ResultActions multiparte(
      MockHttpSession sesion, String url, Map<String, ?> datos, boolean conDocumento)
      throws Exception {
    MockMultipartHttpServletRequestBuilder peticion = multipart(url);
    peticion.file(
        new MockMultipartFile(
            "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()));
    if (conDocumento) {
      peticion.file(
          new MockMultipartFile(
              "documento", "respaldo.pdf", "application/pdf", ArchivosDePrueba.pdf()));
    }
    return mvc.perform(peticion.session(sesion).with(csrf()));
  }

  JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  Map<String, Object> titulado(String registro, String fechaDefensa) {
    Map<String, Object> t = new HashMap<>();
    t.put("estudianteNombre", "Estudiante Ficticio " + registro);
    t.put("estudianteRegistro", registro);
    t.put("modalidad", "Modalidad ficticia");
    t.put("fechaDefensa", fechaDefensa);
    t.put("notaFinal", "85.5");
    return t;
  }

  long docente(MockHttpSession director) throws Exception {
    return leer(enviarJson(
                director,
                "/api/docentes",
                DirectorioDocentesTests.docente("Docente tutor ficticio", null))
            .andExpect(status().isCreated()))
        .path("docente")
        .path("id")
        .asLong();
  }

  @Test
  void la_memoria_la_consultan_y_registran_los_tres_perfiles() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil))
          .contains(Permiso.CONSULTAR_MEMORIA, Permiso.REGISTRAR_MEMORIA);
    }
    assertThat(MatrizPermisos.tienePermiso(Perfil.DIRECTOR, Permiso.DAR_VISTO_BUENO_PASANTIAS))
        .isTrue();
    assertThat(MatrizPermisos.tienePermiso(Perfil.COORDINACION, Permiso.DAR_VISTO_BUENO_PASANTIAS))
        .isFalse();
    assertThat(MatrizPermisos.tienePermiso(Perfil.SECRETARIA, Permiso.DAR_VISTO_BUENO_PASANTIAS))
        .isFalse();
  }

  @Test
  void el_titulado_se_registra_con_acta_y_el_numero_de_titulo_una_vez() throws Exception {
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    String registro = registro();

    multiparte(secretaria, "/api/titulados", titulado(registro, "2024-05-10"), false)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
    long id =
        leer(multiparte(secretaria, "/api/titulados", titulado(registro, "2024-05-10"), true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estudianteRegistro").value(registro))
                .andExpect(jsonPath("$.numeroTitulo").doesNotExist())
                .andExpect(jsonPath("$.acta.nombre").value("respaldo.pdf")))
            .path("id")
            .asLong();
    multiparte(secretaria, "/api/titulados", titulado(registro.toLowerCase(), "2024-06-10"), true)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TITULADO_DUPLICADO"));

    enviarJson(secretaria, "/api/titulados/" + id + "/titulo", Map.of("numero", "T-0001 ficticio"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.numeroTitulo").value("T-0001 ficticio"));
    enviarJson(secretaria, "/api/titulados/" + id + "/titulo", Map.of("numero", "T-0002 ficticio"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TITULO_YA_REGISTRADO"));

    mvc.perform(get("/api/titulados/" + id + "/acta").session(sesionDe(Perfil.COORDINACION)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/titulados").param("texto", registro).session(secretaria))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1));
    assertThat(auditoriaDeEntidad("TITULADO_REGISTRADO", "titulado", id)).hasSize(1);
    assertThat(auditoriaDeEntidad("TITULADO_TITULO_REGISTRADO", "titulado", id)).hasSize(1);
    assertThat(bitacoraCompleta()).doesNotContain("Estudiante Ficticio " + registro);
  }

  @Test
  void el_resumen_cuenta_titulados_por_anio_y_modalidad() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    String modalidad = "Modalidad " + registro();
    for (String fecha : List.of("2022-03-01", "2022-08-01", "2023-01-15")) {
      Map<String, Object> t = titulado(registro(), fecha);
      t.put("modalidad", modalidad);
      multiparte(coordinacion, "/api/titulados", t, true).andExpect(status().isCreated());
    }
    JsonNode resumen =
        leer(
            mvc.perform(get("/api/titulados/resumen").session(coordinacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.desde").value(2021))
                .andExpect(jsonPath("$.hasta").value(2026)));
    Map<Integer, Long> porAnio = new HashMap<>();
    for (JsonNode fila : resumen.path("filas")) {
      if (fila.path("modalidad").asText().equals(modalidad)) {
        porAnio.put(fila.path("anio").asInt(), fila.path("cantidad").asLong());
      }
    }
    assertThat(porAnio).containsExactlyInAnyOrderEntriesOf(Map.of(2022, 2L, 2023, 1L));
    mvc.perform(get("/api/titulados/modalidades").session(coordinacion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@ == '" + modalidad + "')]").exists());
    mvc.perform(
            get("/api/titulados/resumen")
                .param("desde", "2026")
                .param("hasta", "2020")
                .session(coordinacion))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PERIODO_INVALIDO"));
  }

  @Test
  void el_trabajo_de_grado_exige_estudiante_salvo_investigacion_docente() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long tutor = docente(director);

    Map<String, Object> tesis = new HashMap<>();
    tesis.put("titulo", "Tesis ficticia");
    tesis.put("tipo", "TESIS");
    tesis.put("docenteTutorId", tutor);
    tesis.put("lineaInvestigacion", "Línea ficticia");
    tesis.put("fechaRegistro", "2026-03-01");
    enviarJson(coordinacion, "/api/trabajos-grado", tesis)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("ESTUDIANTE_REQUERIDO"));

    Map<String, Object> investigacion = new HashMap<>(tesis);
    investigacion.put("tipo", "INVESTIGACION_DOCENTE");
    investigacion.put("titulo", "Investigación ficticia");
    enviarJson(coordinacion, "/api/trabajos-grado", investigacion)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.trabajo.estudianteNombre").doesNotExist());

    Map<String, Object> sinTutor = new HashMap<>(investigacion);
    sinTutor.put("docenteTutorId", 999999999L);
    enviarJson(coordinacion, "/api/trabajos-grado", sinTutor)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCENTE_INEXISTENTE"));

    tesis.put("estudianteNombre", "Estudiante Ficticio");
    tesis.put("estudianteRegistro", registro());
    long id =
        leer(enviarJson(coordinacion, "/api/trabajos-grado", tesis)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trabajo.estado").value("EN_CURSO"))
                .andExpect(jsonPath("$.trabajo.tutor.id").value(tutor)))
            .path("trabajo")
            .path("id")
            .asLong();
    enviarJson(
            coordinacion,
            "/api/trabajos-grado/" + id + "/estado",
            Map.of("estado", "CONCLUIDO", "observacion", "Defendida (ficticio)"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.trabajo.estado").value("CONCLUIDO"))
        .andExpect(jsonPath("$.historial.length()").value(2));
    enviarJson(coordinacion, "/api/trabajos-grado/" + id + "/estado", Map.of("estado", "CANCELADO"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TRANSICION_NO_PERMITIDA"));
    assertThat(auditoriaDeEntidad("TRABAJO_GRADO_ESTADO_CAMBIADO", "trabajo_grado", id)).hasSize(1);
  }

  @Test
  void la_pasantia_sigue_su_flujo_y_solo_el_director_da_el_visto_bueno() throws Exception {
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    Map<String, Object> datos =
        Map.of(
            "tipo", "PASANTIA",
            "estudianteNombre", "Estudiante Ficticio",
            "estudianteRegistro", registro(),
            "empresaDestino", "Empresa Ficticia S.A.",
            "fechaSolicitud", "2026-09-01");

    multiparte(secretaria, "/api/pasantias", datos, false)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
    long id =
        leer(multiparte(secretaria, "/api/pasantias", datos, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pasantia.estado").value("SOLICITADA"))
                .andExpect(jsonPath("$.carta.nombre").value("respaldo.pdf")))
            .path("pasantia")
            .path("id")
            .asLong();
    String estado = "/api/pasantias/" + id + "/estado";

    multiparte(secretaria, estado, Map.of("estado", "ACEPTADA_POR_EMPRESA"), false)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TRANSICION_NO_PERMITIDA"));
    multiparte(secretaria, estado, Map.of("estado", "CARTA_ENVIADA"), false)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
    multiparte(secretaria, estado, Map.of("estado", "CARTA_ENVIADA"), true)
        .andExpect(status().isCreated());
    multiparte(coordinacion, estado, Map.of("estado", "ACEPTADA_POR_EMPRESA"), false)
        .andExpect(status().isCreated());

    multiparte(coordinacion, estado, Map.of("estado", "CON_VISTO_BUENO"), false)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.codigo").value("VISTO_BUENO_SOLO_DIRECTOR"));
    JsonNode final_ =
        leer(
            multiparte(
                    director,
                    estado,
                    Map.of("estado", "CON_VISTO_BUENO", "observacion", "Entrevista realizada"),
                    false)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pasantia.estado").value("CON_VISTO_BUENO"))
                .andExpect(jsonPath("$.historial.length()").value(4)));

    // La carta enviada quedó en el historial y se descarga de forma auditada.
    long cartaEnviada = -1;
    for (JsonNode cambio : final_.path("historial")) {
      if (cambio.path("estado").asText().equals("CARTA_ENVIADA")) {
        cartaEnviada = cambio.path("documento").path("id").asLong();
      }
    }
    assertThat(cartaEnviada).isPositive();
    mvc.perform(get("/api/pasantias/" + id + "/documentos/" + cartaEnviada).session(secretaria))
        .andExpect(status().isOk());
    mvc.perform(get("/api/pasantias/" + id + "/documentos/999999999").session(secretaria))
        .andExpect(status().isNotFound());
    assertThat(auditoriaDeEntidad("PASANTIA_ESTADO_CAMBIADO", "pasantia", id)).hasSize(3);
  }

  @Test
  void el_evento_registra_asistencia_minima_y_certificados_vinculados() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    Map<String, Object> evento = new HashMap<>();
    evento.put("nombre", "Seminario ficticio " + registro());
    evento.put("tipo", "Seminario");
    evento.put("fechaInicio", "2026-10-05");
    evento.put("fechaFin", "2026-10-04");
    evento.put("lugarOEnlace", "Auditorio ficticio");
    evento.put("expositor", "Expositor Ficticio");
    evento.put("participantesEstimados", 40);
    enviarJson(coordinacion, "/api/eventos", evento)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHAS_INVALIDAS"));
    evento.put("fechaFin", "2026-10-05");
    long id =
        leer(enviarJson(coordinacion, "/api/eventos", evento)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.evento.asistentes").value(0))
                .andExpect(jsonPath("$.aviso").isNotEmpty()))
            .path("evento")
            .path("id")
            .asLong();
    String participantes = "/api/eventos/" + id + "/participantes";

    Map<String, Object> asistente = new HashMap<>();
    asistente.put("nombreCompleto", "Asistente Ficticio");
    asistente.put("correo", "asistente.ficticio@example.org");
    long participante =
        leer(enviarJson(coordinacion, participantes, asistente)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registroUniversitario").doesNotExist())
                .andExpect(jsonPath("$.celular").doesNotExist()))
            .path("id")
            .asLong();
    asistente.put("correo", "ASISTENTE.ficticio@example.org");
    enviarJson(coordinacion, participantes, asistente)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("PARTICIPANTE_DUPLICADO"));
    asistente.put("correo", "sin-arroba");
    enviarJson(coordinacion, participantes, asistente).andExpect(status().isBadRequest());

    String documentos = "/api/eventos/" + id + "/documentos";
    multiparte(
            coordinacion,
            documentos,
            Map.of("tipo", "LISTA_ASISTENCIA", "participanteId", participante),
            true)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PARTICIPANTE_NO_APLICA"));
    multiparte(coordinacion, documentos, Map.of("tipo", "LISTA_ASISTENCIA"), true)
        .andExpect(status().isCreated());
    multiparte(
            coordinacion,
            documentos,
            Map.of("tipo", "CERTIFICADO", "participanteId", 999999999L),
            true)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PARTICIPANTE_INEXISTENTE"));
    JsonNode detalle =
        leer(
            multiparte(
                    coordinacion,
                    documentos,
                    Map.of("tipo", "CERTIFICADO", "participanteId", participante),
                    true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentos.length()").value(2))
                .andExpect(jsonPath("$.evento.asistentes").value(1)));
    long certificado = -1;
    for (JsonNode d : detalle.path("documentos")) {
      if (d.path("tipo").asText().equals("CERTIFICADO")) {
        assertThat(d.path("participanteId").asLong()).isEqualTo(participante);
        certificado = d.path("documento").path("id").asLong();
      }
    }
    mvc.perform(get(documentos + "/" + certificado).session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk());
    mvc.perform(get(participantes).session(coordinacion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].certificados").value(1));

    // El correo del asistente no llega a la bitácora y no se envía nada automáticamente.
    assertThat(bitacoraCompleta()).doesNotContain("asistente.ficticio@example.org");
    assertThat(auditoriaDeEntidad("EVENTO_PARTICIPANTE_REGISTRADO", "evento", id)).hasSize(1);
    assertThat(auditoriaDeEntidad("EVENTO_DOCUMENTO_AGREGADO", "evento", id)).hasSize(2);
  }

  @Test
  void la_meta_de_eventos_se_compara_por_mes() throws Exception {
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    int anio =
        jdbc.queryForObject(
            "SELECT min(y) FROM generate_series(2030, 2099) y WHERE NOT EXISTS"
                + " (SELECT 1 FROM evento WHERE extract(year FROM fecha_inicio) = y)",
            Integer.class);
    for (String fecha : List.of(anio + "-03-02", anio + "-03-20", anio + "-07-01")) {
      enviarJson(
              secretaria,
              "/api/eventos",
              Map.of(
                  "nombre", "Evento ficticio",
                  "tipo", "Charla",
                  "fechaInicio", fecha,
                  "fechaFin", fecha,
                  "lugarOEnlace", "Enlace ficticio",
                  "expositor", "Expositor Ficticio"))
          .andExpect(status().isCreated());
    }
    mvc.perform(get("/api/eventos/meta").param("anio", String.valueOf(anio)).session(secretaria))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.meta").value(2))
        .andExpect(jsonPath("$.meses.length()").value(12))
        .andExpect(jsonPath("$.meses[2].mes").value(3))
        .andExpect(jsonPath("$.meses[2].eventos").value(2))
        .andExpect(jsonPath("$.meses[6].eventos").value(1))
        .andExpect(jsonPath("$.meses[0].eventos").value(0));
    mvc.perform(get("/api/eventos/tipos").session(secretaria))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@ == 'Charla')]").exists());
  }

  @Test
  void la_memoria_exige_sesion_y_es_de_solo_insercion() throws Exception {
    for (String url :
        List.of("/api/titulados", "/api/trabajos-grado", "/api/pasantias", "/api/eventos")) {
      mvc.perform(get(url)).andExpect(status().isUnauthorized());
    }
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long id =
        leer(multiparte(coordinacion, "/api/titulados", titulado(registro(), "2025-01-10"), true)
                .andExpect(status().isCreated()))
            .path("id")
            .asLong();
    for (String sql :
        List.of(
            "UPDATE titulado SET nota_final = 100 WHERE id = ?",
            "DELETE FROM titulado WHERE id = ?")) {
      assertThatThrownBy(() -> jdbc.update(sql, id))
          .rootCause()
          .hasMessageContaining("solo inserción");
    }
  }
}
