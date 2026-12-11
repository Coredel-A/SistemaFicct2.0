package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import java.time.LocalDate;
import java.time.ZoneId;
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
 * Incremento 4 (MOD-06, MOD-07, MOD-09; RF-17 a RF-19 y CU-17 a CU-19 parciales): estados de los
 * planes, documentos de la oferta, materias compartidas, cartas de mesa extraordinaria y cobertura
 * docente. Datos ficticios.
 */
class PlanesYCoberturaTests extends PruebaIntegracionApi {

  private long malla() {
    long id =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', 1, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            nombreUnico("PRB"),
            crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR));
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

  private ResultActions enviar(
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

  private long docente(MockHttpSession sesion) throws Exception {
    return leer(enviarJson(
            "/api/docentes",
            sesion,
            DirectorioDocentesTests.docente("Docente ficticio", nombreUnico("DOC"))))
        .at("/docente/id")
        .asLong();
  }

  private Map<String, Object> sesionMesa() {
    return MesasYCursosTests.sesion("PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of());
  }

  private long mesa(MockHttpSession sesion) throws Exception {
    return leer(enviar(
                "/api/mesas-cursos",
                sesion,
                MesasYCursosTests.registro("MESA_EXAMINADORA", malla(), List.of(sesionMesa())),
                null)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registro.estado").value("BORRADOR")))
        .at("/registro/id")
        .asLong();
  }

  private ResultActions estadoMesa(
      MockHttpSession sesion, long id, int version, Map<String, ?> datos, byte[] documento)
      throws Exception {
    return enviar(
        "/api/mesas-cursos/" + id + "/versiones/" + version + "/estado", sesion, datos, documento);
  }

  private ResultActions versionMesa(MockHttpSession sesion, long id, int basadaEn)
      throws Exception {
    return enviar(
        "/api/mesas-cursos/" + id + "/versiones",
        sesion,
        Map.of(
            "basadaEnNumero",
            basadaEn,
            "motivoCambio",
            "Corrección ficticia",
            "sesiones",
            List.of(sesionMesa())),
        null);
  }

  @Test
  void la_matriz_asigna_los_permisos_nuevos() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil))
          .contains(
              Permiso.CONSULTAR_CARTAS_MESA,
              Permiso.REGISTRAR_CARTAS_MESA,
              Permiso.CONSULTAR_COBERTURA);
      assertThat(MatrizPermisos.tienePermiso(perfil, Permiso.REGISTRAR_COBERTURA))
          .isEqualTo(perfil != Perfil.SECRETARIA);
    }
  }

  @Test
  void un_plan_se_envia_se_observa_se_corrige_y_se_acepta() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    long id = mesa(coordinacion);

    // Secretaría no ve lo que aún no fue aceptado ni cambia estados.
    mvc.perform(get("/api/mesas-cursos/" + id).session(secretaria))
        .andExpect(status().isNotFound());
    estadoMesa(secretaria, id, 1, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isForbidden());

    // Un borrador no se acepta sin enviarlo.
    estadoMesa(coordinacion, id, 1, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.pdf())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CAMBIO_ESTADO_INVALIDO"));

    estadoMesa(coordinacion, id, 1, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.registro.estado").value("EN_ESPERA"));

    // Enviado, queda fijo hasta la respuesta.
    versionMesa(coordinacion, id, 1)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("PLAN_EN_ESPERA"));
    estadoMesa(coordinacion, id, 1, Map.of("estado", "OBSERVADO"), null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("OBSERVACION_REQUERIDA"));
    estadoMesa(
            coordinacion,
            id,
            1,
            Map.of("estado", "OBSERVADO", "observacion", "Cambiar la fecha"),
            null)
        .andExpect(status().isCreated())
        .andExpect(
            jsonPath("$.seleccionada.version.cambios[1].observacion").value("Cambiar la fecha"));

    // Corregir crea una versión nueva en borrador; la observada se conserva.
    versionMesa(coordinacion, id, 1)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.registro.estado").value("BORRADOR"))
        .andExpect(jsonPath("$.historial[1].estado").value("OBSERVADO"));
    estadoMesa(coordinacion, id, 2, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isCreated());
    estadoMesa(coordinacion, id, 2, Map.of("estado", "ACEPTADO"), null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
    estadoMesa(coordinacion, id, 2, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.png())
        .andExpect(status().is4xxClientError());
    JsonNode aceptado =
        leer(
            estadoMesa(coordinacion, id, 2, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.pdf())
                .andExpect(status().isCreated()));
    long respuestaId = aceptado.at("/seleccionada/version/cambios/1/documento/id").asLong();

    // Un cambio posterior vuelve a borrador, y Secretaría sigue viendo solo la aceptada.
    versionMesa(coordinacion, id, 2).andExpect(status().isCreated());
    mvc.perform(get("/api/mesas-cursos/" + id).session(secretaria))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.registro.ultimaVersion").value(2))
        .andExpect(jsonPath("$.registro.estado").value("ACEPTADO"))
        .andExpect(jsonPath("$.historial.length()").value(1));
    mvc.perform(get("/api/mesas-cursos/" + id).param("version", "3").session(secretaria))
        .andExpect(status().isNotFound());
    mvc.perform(get("/api/mesas-cursos").param("tamano", "100").session(secretaria))
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")].ultimaVersion").value(2));
    mvc.perform(get("/api/mesas-cursos/" + id + "/respuestas/" + respuestaId).session(secretaria))
        .andExpect(status().isOk())
        .andExpect(content().bytes(ArchivosDePrueba.pdf()));
    mvc.perform(get("/api/mesas-cursos/" + id + "/respuestas/999999").session(coordinacion))
        .andExpect(status().isNotFound());

    // Una versión anterior a la última ya no cambia de estado.
    long otra = mesa(coordinacion);
    versionMesa(coordinacion, otra, 1).andExpect(status().isCreated());
    estadoMesa(coordinacion, otra, 1, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("VERSION_DESACTUALIZADA"));
    estadoMesa(coordinacion, otra, 2, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isCreated());
    estadoMesa(
            coordinacion, otra, 2, Map.of("estado", "RECHAZADO", "observacion", "No procede"), null)
        .andExpect(status().isCreated());
    versionMesa(coordinacion, otra, 2)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("PLAN_RECHAZADO"));
    assertThatThrownBy(() -> jdbc.update("UPDATE planificacion_estado SET observacion = 'X'"))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  @Test
  void el_curso_de_verano_se_propone_sin_documento_horario_ni_docentes() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long mallaId = malla();
    Map<String, Object> sinHorario = sesionMesa();
    sinHorario.put("fecha", null);
    sinHorario.put("horaInicio", null);
    enviar(
            "/api/mesas-cursos",
            director,
            MesasYCursosTests.registro("CURSO_VERANO", mallaId, List.of(sinHorario)),
            null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.seleccionada.sesiones[0].fecha").isEmpty())
        .andExpect(jsonPath("$.seleccionada.sesiones[0].diaSemana").isEmpty());
    enviar(
            "/api/mesas-cursos",
            director,
            MesasYCursosTests.registro("MESA_EXAMINADORA", mallaId, List.of(sinHorario)),
            null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("HORARIO_REQUERIDO"));
    sinHorario.put("horaFin", "10:00");
    enviar(
            "/api/mesas-cursos",
            director,
            MesasYCursosTests.registro("CURSO_VERANO", mallaId, List.of(sinHorario)),
            null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("HORARIO_INVALIDO"));
  }

  private Map<String, Object> grupo(String sigla, Long docenteId, String inicio, String fin) {
    Map<String, Object> g = new HashMap<>();
    g.put("materiaSigla", sigla);
    g.put("codigo", "SA");
    g.put("modalidad", "PRESENCIAL");
    g.put("docenteId", docenteId);
    g.put("sesiones", List.of(Map.of("dia", 1, "horaInicio", inicio, "horaFin", fin)));
    return g;
  }

  private JsonNode oferta(MockHttpSession sesion, List<Map<String, Object>> grupos)
      throws Exception {
    return leer(
        enviarJson(
                "/api/ofertas",
                sesion,
                Map.of(
                    "periodo",
                    "1-2027",
                    "mallaVersionId",
                    malla(),
                    "fuente",
                    "Planificación ficticia",
                    "grupos",
                    grupos))
            .andExpect(status().isCreated()));
  }

  @Test
  void la_oferta_tiene_estados_documentos_y_grupos_compartidos() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    Map<String, Object> compartido = grupo("PRB-101", null, "07:00", "08:30");
    compartido.put("compartido", Map.of("unidad", "Facultad ficticia", "dicta", "OTRA_UNIDAD"));
    JsonNode creada =
        oferta(coordinacion, List.of(compartido, grupo("PRB-201", null, "09:00", "10:00")));
    assertThat(creada.at("/oferta/estado").asString()).isEqualTo("BORRADOR");
    assertThat(creada.at("/grupos/0/compartido/unidad").asString()).isEqualTo("Facultad ficticia");
    assertThat(creada.at("/grupos/0/compartido/dicta").asString()).isEqualTo("OTRA_UNIDAD");
    assertThat(creada.at("/grupos/1/compartido").isNull()).isTrue();
    String ruta = "/api/ofertas/" + creada.at("/oferta/id").asLong();

    JsonNode conCronograma =
        leer(
            enviar(
                    ruta + "/documentos",
                    coordinacion,
                    Map.of("tipo", "CRONOGRAMA"),
                    ArchivosDePrueba.pdf())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentos[0].tipo").value("CRONOGRAMA")));
    enviar(ruta + "/documentos", coordinacion, Map.of("tipo", "AUTORIZACION"), null)
        .andExpect(status().isBadRequest());
    enviar(ruta + "/documentos", secretaria, Map.of("tipo", "AUTORIZACION"), ArchivosDePrueba.pdf())
        .andExpect(status().isForbidden());
    mvc.perform(
            get(ruta + "/documentos/" + conCronograma.at("/documentos/0/documento/id").asLong())
                .session(secretaria))
        .andExpect(status().isOk());
    mvc.perform(get(ruta + "/documentos/999999").session(secretaria))
        .andExpect(status().isNotFound());

    enviar(ruta + "/estado", secretaria, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isForbidden());
    enviar(ruta + "/estado", coordinacion, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isCreated());
    enviar(ruta + "/estado", coordinacion, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.pdf())
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.oferta.estado").value("ACEPTADO"))
        .andExpect(jsonPath("$.cambios.length()").value(2));
  }

  @Test
  void los_tres_perfiles_registran_y_buscan_cartas_de_mesa_extraordinaria() throws Exception {
    String marca = nombreUnico("Apellido");
    for (Perfil perfil : Perfil.values()) {
      MockHttpSession sesion = sesionDe(perfil);
      String registro = nombreUnico("R");
      Map<String, Object> carta =
          Map.of(
              "estudianteNombre",
              "Estudiánte " + marca,
              "estudianteRegistro",
              registro,
              "fecha",
              "2026-12-10");
      enviar("/api/cartas-mesa", sesion, carta, null)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
      long id =
          leer(enviar("/api/cartas-mesa", sesion, carta, ArchivosDePrueba.pdf())
                  .andExpect(status().isCreated()))
              .get("id")
              .asLong();
      assertThat(auditoriaDeEntidad("CARTA_MESA_REGISTRADA", "mesa_extraordinaria_carta", id))
          .hasSize(1);
      mvc.perform(get("/api/cartas-mesa").param("texto", registro).session(sesion))
          .andExpect(jsonPath("$.total").value(1));
      mvc.perform(get("/api/cartas-mesa/" + id + "/documento").session(sesion))
          .andExpect(status().isOk());
    }
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    mvc.perform(get("/api/cartas-mesa").param("texto", "estudiante " + marca).session(secretaria))
        .andExpect(jsonPath("$.total").value(3));
    mvc.perform(
            get("/api/cartas-mesa")
                .param("texto", marca)
                .param("desde", "2026-12-11")
                .session(secretaria))
        .andExpect(jsonPath("$.total").value(0));
    assertThat(bitacoraCompleta()).doesNotContain(marca);
  }

  @Test
  void una_cobertura_se_propone_se_designa_con_resolucion_y_se_finaliza() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    long ausente = docente(coordinacion);
    long reemplazo = docente(coordinacion);
    JsonNode oferta =
        oferta(
            coordinacion,
            List.of(
                grupo("PRB-101", ausente, "07:00", "08:30"),
                grupo("PRB-201", reemplazo, "08:00", "09:00")));
    long grupoId = oferta.at("/grupos/0/id").asLong();
    LocalDate hoy = LocalDate.now(reloj.withZone(ZoneId.of("America/La_Paz")));

    Map<String, Object> datos = new HashMap<>();
    datos.put("tipo", "SUPLENCIA");
    datos.put("grupoId", grupoId);
    datos.put("desde", hoy.toString());
    datos.put("hasta", hoy.plusDays(5).toString());
    enviarJson("/api/coberturas", coordinacion, datos)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCENTE_AUSENTE_REQUERIDO"));
    datos.put("docenteAusenteId", ausente);
    enviarJson("/api/coberturas", secretaria, datos).andExpect(status().isForbidden());
    JsonNode creada =
        leer(
            enviarJson("/api/coberturas", coordinacion, datos)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cobertura.estado").value("POR_CUBRIR"))
                .andExpect(jsonPath("$.cobertura.advertencias[0].tipo").value("SIN_REEMPLAZO"))
                .andExpect(jsonPath("$.cobertura.advertencias[1].tipo").value("POR_TERMINAR")));
    long id = creada.at("/cobertura/id").asLong();
    String ruta = "/api/coberturas/" + id;

    enviar(ruta + "/estado", coordinacion, Map.of("estado", "DESIGNADO"), ArchivosDePrueba.pdf())
        .andExpect(status().isConflict());
    enviar(ruta + "/estado", coordinacion, Map.of("estado", "PROPUESTO"), null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("REEMPLAZO_REQUERIDO"));
    enviar(
            ruta + "/estado",
            coordinacion,
            Map.of("estado", "PROPUESTO", "reemplazoId", ausente),
            null)
        .andExpect(status().isBadRequest());
    // El reemplazo ya dicta a una hora que se cruza: se advierte, pero no se impide.
    enviar(
            ruta + "/estado",
            coordinacion,
            Map.of("estado", "PROPUESTO", "reemplazoId", reemplazo),
            null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.cobertura.reemplazo.id").value(reemplazo))
        .andExpect(
            jsonPath("$.cobertura.advertencias[?(@.tipo == 'CHOQUE_HORARIO')].mensaje")
                .isNotEmpty());
    enviar(ruta + "/estado", coordinacion, Map.of("estado", "DESIGNADO"), null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
    JsonNode designada =
        leer(
            enviar(
                    ruta + "/estado",
                    coordinacion,
                    Map.of("estado", "DESIGNADO"),
                    ArchivosDePrueba.pdf())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cobertura.reemplazo.id").value(reemplazo)));
    mvc.perform(
            get(ruta + "/documentos/" + designada.at("/cambios/1/documento/id").asLong())
                .session(secretaria))
        .andExpect(status().isOk());
    enviar(ruta + "/estado", coordinacion, Map.of("estado", "FINALIZADO"), null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.cobertura.advertencias.length()").value(0));
    mvc.perform(get("/api/coberturas").param("estado", "FINALIZADO").session(secretaria))
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")]").isNotEmpty());

    // La oferta no cambia.
    mvc.perform(get("/api/ofertas/" + oferta.at("/oferta/id").asLong()).session(secretaria))
        .andExpect(jsonPath("$.grupos[0].docente.id").value(ausente));
  }

  @Test
  void dos_coberturas_del_mismo_reemplazo_que_se_cruzan_se_advierten() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long reemplazo = docente(director);
    JsonNode oferta =
        oferta(
            director,
            List.of(
                grupo("PRB-101", null, "07:00", "08:30"),
                grupo("PRB-201", null, "08:00", "09:00")));
    JsonNode ultima = null;
    for (int i = 0; i < 2; i++) {
      long id =
          leer(enviarJson(
                  "/api/coberturas",
                  director,
                  Map.of(
                      "tipo",
                      "INTERINATO",
                      "grupoId",
                      oferta.at("/grupos/" + i + "/id").asLong(),
                      "desde",
                      "2027-02-01")))
              .at("/cobertura/id")
              .asLong();
      ultima =
          leer(
              enviar(
                      "/api/coberturas/" + id + "/estado",
                      director,
                      Map.of("estado", "PROPUESTO", "reemplazoId", reemplazo),
                      null)
                  .andExpect(status().isCreated())
                  .andExpect(jsonPath("$.cobertura.advertencias.length()").value(i)));
    }
    assertThat(ultima.at("/cobertura/advertencias/0/tipo").asString()).isEqualTo("CHOQUE_HORARIO");
  }

  @Test
  void sin_sesion_se_rechaza() throws Exception {
    for (String ruta : List.of("/api/cartas-mesa", "/api/coberturas")) {
      mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
    }
  }
}
