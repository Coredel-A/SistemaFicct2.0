package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 3, FEAT-SOL-001 (RF-09, RF-10, RF-11 parcial, RF-24; CU-09, CU-12, CU-13 parcial,
 * CU-34): registro interno, consulta, historial de solo inserción, versionado del catálogo de
 * requisitos, derivaciones y respuestas externas diferenciadas, documentos y permisos. Datos
 * ficticios.
 */
class SolicitudesTests extends PruebaIntegracionApi {

  @Autowired SolicitudService servicio;

  // ---------- utilidades ----------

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

  static Map<String, Object> solicitud(String tipo, String nombre) {
    Map<String, Object> datos = new HashMap<>();
    datos.put("tipoTramite", tipo);
    datos.put("estudianteNombre", nombre);
    datos.put("estudianteRegistro", "000-FICTICIO");
    datos.put("periodo", "2027-1");
    datos.put("fechaRecepcion", "2026-12-01");
    datos.put("descripcion", "Solicitud ficticia de prueba");
    return datos;
  }

  private long registrar(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    return leer(enviar(sesion, "/api/solicitudes", datos).andExpect(status().isCreated()))
        .get("id")
        .asLong();
  }

  private ResultActions detalle(MockHttpSession sesion, long id) throws Exception {
    return mvc.perform(get("/api/solicitudes/" + id).session(sesion));
  }

  // ---------- registro y consulta (CU-09, CU-12) ----------

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void los_tres_perfiles_registran_y_consultan_una_solicitud(Perfil perfil) throws Exception {
    MockHttpSession sesion = sesionDe(perfil);
    String nombre = nombreUnico("Estudiante ficticio");

    long id = registrar(sesion, solicitud("CAMBIO_CARRERA", nombre));

    detalle(sesion, id)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tipoTramite.codigo").value("CAMBIO_CARRERA"))
        .andExpect(jsonPath("$.estudianteNombre").value(nombre))
        .andExpect(jsonPath("$.periodo").value("2027-1"))
        .andExpect(jsonPath("$.fechaRecepcion").value("2026-12-01"))
        .andExpect(jsonPath("$.creadoPor.nombreCompleto").exists())
        .andExpect(jsonPath("$.historial[0].tipo").value("REGISTRO"))
        .andExpect(jsonPath("$.historial[0].ambito").value("INTERNO"))
        // El límite de materias no se extiende a otros trámites (DEC-F-003).
        .andExpect(jsonPath("$.limiteMaterias").doesNotExist())
        .andExpect(jsonPath("$.ppa").doesNotExist())
        // Sin estado ni decisión: solo hechos derivados.
        .andExpect(jsonPath("$.estado").doesNotExist())
        .andExpect(jsonPath("$.decision").doesNotExist())
        .andExpect(jsonPath("$.indicadores.derivaciones").value(0));

    mvc.perform(get("/api/solicitudes").param("texto", nombre).session(sesion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].id").value(id));

    List<Map<String, Object>> eventos = auditoriaDeEntidad("SOLICITUD_REGISTRADA", "solicitud", id);
    assertThat(eventos).hasSize(1);
    // La bitácora no guarda el nombre del estudiante.
    assertThat(bitacoraCompleta()).doesNotContain(nombre);
  }

  @Test
  void los_datos_obligatorios_tecnicos_y_las_fechas_se_validan() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);

    Map<String, Object> sinNombre = solicitud("TRASPASO", " ");
    enviar(sesion, "/api/solicitudes", sinNombre)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));

    Map<String, Object> futura = solicitud("TRASPASO", "Estudiante ficticio");
    futura.put("fechaRecepcion", hoy().plusDays(1).toString());
    enviar(sesion, "/api/solicitudes", futura)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_FUTURA"));

    enviar(sesion, "/api/solicitudes", solicitud("NO_EXISTE", "Estudiante ficticio"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("TIPO_TRAMITE_NO_ENCONTRADO"));
  }

  @Test
  void la_exencion_cup_psa_no_esta_habilitada_hasta_validar_sus_requisitos() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);

    enviar(director, "/api/solicitudes", solicitud("EXENCION_CUP_PSA", "Estudiante ficticio"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TIPO_TRAMITE_NO_HABILITADO"));
    // Tampoco se pueden cargar requisitos inferidos para ese trámite (DEC-F-008).
    enviar(
            director,
            "/api/tramites/EXENCION_CUP_PSA/requisitos",
            Map.of(
                "fuente",
                "Fuente ficticia",
                "vigenteDesde",
                hoy().toString(),
                "requisitos",
                List.of(Map.of("descripcion", "Título ficticio", "origen", "BASE"))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TIPO_TRAMITE_NO_HABILITADO"));

    mvc.perform(get("/api/tramites").session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.codigo == 'EXENCION_CUP_PSA')].habilitado").value(false));
  }

  @Test
  void ppa_y_materias_solo_se_admiten_en_casos_especiales() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    Map<String, Object> datos = solicitud("CAMBIO_RESIDENCIA", "Estudiante ficticio");
    datos.put("ppa", 70);
    enviar(sesion, "/api/solicitudes", datos)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_SOLO_CASO_ESPECIAL"));

    datos.remove("ppa");
    datos.put("materias", List.of(Map.of("materia", "MAT-FICTICIA")));
    enviar(sesion, "/api/solicitudes", datos)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_SOLO_CASO_ESPECIAL"));
  }

  // ---------- permisos ----------

  @Test
  void la_matriz_asigna_los_permisos_de_solicitudes_segun_la_fila_de_tramites() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil))
          .contains(Permiso.CONSULTAR_SOLICITUDES, Permiso.REGISTRAR_SOLICITUDES);
    }
    assertThat(MatrizPermisos.permisosDe(Perfil.DIRECTOR))
        .contains(
            Permiso.ADMINISTRAR_CATALOGO_REQUISITOS,
            Permiso.CONFIGURAR_LIMITE_MATERIAS,
            Permiso.REGISTRAR_CUPOS_REFERENCIA,
            Permiso.COMPARAR_CASOS_ESPECIALES);
    assertThat(MatrizPermisos.permisosDe(Perfil.COORDINACION))
        .contains(Permiso.COMPARAR_CASOS_ESPECIALES)
        .doesNotContain(
            Permiso.ADMINISTRAR_CATALOGO_REQUISITOS,
            Permiso.CONFIGURAR_LIMITE_MATERIAS,
            Permiso.REGISTRAR_CUPOS_REFERENCIA);
    assertThat(MatrizPermisos.permisosDe(Perfil.SECRETARIA))
        .doesNotContain(
            Permiso.COMPARAR_CASOS_ESPECIALES,
            Permiso.ADMINISTRAR_CATALOGO_REQUISITOS,
            Permiso.CONFIGURAR_LIMITE_MATERIAS,
            Permiso.REGISTRAR_CUPOS_REFERENCIA);
  }

  @Test
  void una_cuenta_sin_permisos_de_solicitudes_es_rechazada_por_url_y_por_metodo() throws Exception {
    var sinPermisos = user("sin-permisos").authorities(List.of());
    mvc.perform(get("/api/solicitudes").with(sinPermisos)).andExpect(status().isForbidden());
    mvc.perform(get("/api/tramites").with(sinPermisos)).andExpect(status().isForbidden());
    mvc.perform(
            post("/api/solicitudes")
                .with(sinPermisos)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(solicitud("TRASPASO", "Estudiante ficticio"))))
        .andExpect(status().isForbidden());
    // Sin pasar por la API, el servicio también exige autorización.
    assertThatThrownBy(
            () -> servicio.buscar(new SolicitudRepositorio.Filtro(null, null, null, 0, 20)))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
  }

  @Test
  void solo_el_director_registra_versiones_del_catalogo_de_requisitos() throws Exception {
    Map<String, Object> version =
        Map.of(
            "fuente",
            "Comunicación ficticia",
            "vigenteDesde",
            hoy().toString(),
            "requisitos",
            List.of(Map.of("descripcion", "Requisito ficticio", "origen", "LOCAL")));
    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      enviar(sesionDe(perfil), "/api/tramites/CAMBIO_CARRERA/requisitos", version)
          .andExpect(status().isForbidden());
    }
  }

  // ---------- versionado de requisitos (RF-10, CU-13) ----------

  @Test
  void cada_solicitud_conserva_la_version_de_requisitos_vigente_a_su_recepcion() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String tipo = "TRASPASO";
    JsonNode v1 =
        leer(
            enviar(
                    director,
                    "/api/tramites/" + tipo + "/requisitos",
                    Map.of(
                        "fuente",
                        "Resolución ficticia A",
                        "vigenteDesde",
                        hoy().minusDays(30).toString(),
                        "requisitos",
                        List.of(
                            Map.of("descripcion", "Requisito base ficticio", "origen", "BASE"),
                            Map.of("descripcion", "Requisito local ficticio", "origen", "LOCAL"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requisitos[0].origen").value("BASE"))
                .andExpect(jsonPath("$.requisitos[1].origen").value("LOCAL")));

    Map<String, Object> datosA = solicitud(tipo, "Estudiante ficticio A");
    datosA.put("fechaRecepcion", hoy().minusDays(10).toString());
    long a = registrar(director, datosA);
    detalle(director, a).andExpect(jsonPath("$.requisitos.id").value(v1.get("id").asLong()));

    JsonNode v2 =
        leer(
            enviar(
                    director,
                    "/api/tramites/" + tipo + "/requisitos",
                    Map.of(
                        "fuente",
                        "Resolución ficticia B",
                        "vigenteDesde",
                        hoy().minusDays(5).toString(),
                        "requisitos",
                        List.of(
                            Map.of("descripcion", "Requisito nuevo ficticio", "origen", "BASE"))))
                .andExpect(status().isCreated()));
    assertThat(v2.get("numero").asInt()).isEqualTo(v1.get("numero").asInt() + 1);

    // La solicitud anterior conserva su versión; una nueva toma la vigente a su recepción.
    detalle(director, a)
        .andExpect(jsonPath("$.requisitos.id").value(v1.get("id").asLong()))
        .andExpect(jsonPath("$.requisitos.requisitos.length()").value(2));
    Map<String, Object> datosB = solicitud(tipo, "Estudiante ficticio B");
    datosB.put("fechaRecepcion", hoy().minusDays(1).toString());
    detalle(director, registrar(director, datosB))
        .andExpect(jsonPath("$.requisitos.id").value(v2.get("id").asLong()));
    Map<String, Object> datosC = solicitud(tipo, "Estudiante ficticio C");
    datosC.put("fechaRecepcion", hoy().minusDays(20).toString());
    detalle(director, registrar(director, datosC))
        .andExpect(jsonPath("$.requisitos.id").value(v1.get("id").asLong()));

    // Ambas versiones siguen consultables; la anterior no se sobrescribió.
    mvc.perform(get("/api/tramites/" + tipo + "/requisitos").session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$[?(@.id == " + v1.get("id").asLong() + ")].fuente")
                .value("Resolución ficticia A"));
    assertThat(
            auditoriaDeEntidad(
                "REQUISITOS_VERSION_REGISTRADA", "requisitos_version", v2.get("id").asLong()))
        .hasSize(1);
  }

  @Test
  void sin_catalogo_registrado_la_solicitud_no_inventa_requisitos() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, solicitud("CARRERA_PARALELA", "Estudiante ficticio"));
    detalle(sesion, id).andExpect(jsonPath("$.requisitos").doesNotExist());
  }

  // ---------- historial (RF-11, RF-12) ----------

  @Test
  void observaciones_y_actuaciones_se_agregan_sin_alterar_el_historial_previo() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, solicitud("CAMBIO_CARRERA", "Estudiante ficticio"));
    JsonNode antes = leer(detalle(sesion, id));

    enviar(
            sesion,
            "/api/solicitudes/" + id + "/actuaciones",
            Map.of("tipo", "OBSERVACION", "descripcion", "Falta copia legible (ficticio)"))
        .andExpect(status().isCreated());
    enviar(
            sesion,
            "/api/solicitudes/" + id + "/actuaciones",
            Map.of("tipo", "ACTUACION", "descripcion", "Se revisó la documentación (ficticio)"))
        .andExpect(status().isCreated());

    JsonNode despues = leer(detalle(sesion, id));
    assertThat(despues.get("historial")).hasSize(3);
    assertThat(despues.get("historial").get(0)).isEqualTo(antes.get("historial").get(0));
    assertThat(despues.get("historial").get(1).get("tipo").asString()).isEqualTo("OBSERVACION");
    assertThat(despues.get("historial").get(2).get("tipo").asString()).isEqualTo("ACTUACION");
    assertThat(auditoriaDeEntidad("SOLICITUD_ACTUACION_REGISTRADA", "solicitud", id)).hasSize(2);
  }

  @Test
  void la_base_de_datos_rechaza_modificar_o_borrar_solicitudes_y_su_historial() throws Exception {
    long id =
        registrar(sesionDe(Perfil.DIRECTOR), solicitud("CAMBIO_CARRERA", "Estudiante ficticio"));

    assertThatThrownBy(() -> jdbc.update("UPDATE solicitud SET periodo = 'otro' WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM solicitud WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() ->
            jdbc.update(
                "UPDATE solicitud_actuacion SET descripcion = 'x' WHERE solicitud_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(
            () -> jdbc.update("DELETE FROM solicitud_actuacion WHERE solicitud_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.update("UPDATE requisitos_version SET fuente = 'x'"))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM parametro_historial"))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.execute("TRUNCATE cupo_referencia"))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM tipo_tramite WHERE codigo = 'TRASPASO'"))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  // ---------- derivaciones y respuestas externas (RF-11, CU-34) ----------

  @Test
  void derivacion_y_respuesta_externa_se_registran_como_eventos_de_otra_unidad() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, solicitud("CAMBIO_CARRERA", "Estudiante ficticio"));

    JsonNode derivado =
        leer(
            enviar(
                    sesion,
                    "/api/solicitudes/" + id + "/derivaciones",
                    Map.of(
                        "unidadDestino", "CPD (ficticio)",
                        "fechaDerivacion", hoy().minusDays(2).toString(),
                        "descripcion", "Remisión ficticia"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.indicadores.derivacionesSinRespuesta").value(1)));
    long derivacionId = derivado.get("historial").get(1).get("id").asLong();

    enviar(
            sesion,
            "/api/solicitudes/" + id + "/respuestas-externas",
            Map.of(
                "unidadOrigen",
                "CPD (ficticio)",
                "fechaRespuesta",
                hoy().toString(),
                "resultadoComunicado",
                "Observado (texto ficticio comunicado)",
                "derivacionId",
                derivacionId))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.indicadores.derivaciones").value(1))
        .andExpect(jsonPath("$.indicadores.derivacionesSinRespuesta").value(0))
        .andExpect(jsonPath("$.indicadores.respuestasExternas").value(1))
        .andExpect(jsonPath("$.historial[2].tipo").value("RESPUESTA_EXTERNA"))
        .andExpect(jsonPath("$.historial[2].ambito").value("EXTERNO"))
        .andExpect(jsonPath("$.historial[2].unidadExterna").value("CPD (ficticio)"))
        // El resultado se conserva literal; no se convierte en estado ni decisión.
        .andExpect(
            jsonPath("$.historial[2].resultadoComunicado")
                .value("Observado (texto ficticio comunicado)"))
        .andExpect(jsonPath("$.historial[2].derivacionId").value(derivacionId))
        .andExpect(jsonPath("$.estado").doesNotExist())
        .andExpect(jsonPath("$.decision").doesNotExist());

    assertThat(auditoriaDeEntidad("SOLICITUD_DERIVACION_REGISTRADA", "solicitud", id)).hasSize(1);
    assertThat(auditoriaDeEntidad("SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA", "solicitud", id))
        .hasSize(1);
  }

  @Test
  void los_eventos_externos_validan_unidad_fecha_derivacion_y_evidencia() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long id = registrar(sesion, solicitud("CAMBIO_CARRERA", "Estudiante ficticio"));
    long otra = registrar(sesion, solicitud("CAMBIO_CARRERA", "Estudiante ficticio 2"));
    long derivacionOtra =
        leer(enviar(
                sesion,
                "/api/solicitudes/" + otra + "/derivaciones",
                Map.of("unidadDestino", "Campus (ficticio)", "fechaDerivacion", hoy().toString())))
            .get("historial")
            .get(1)
            .get("id")
            .asLong();

    enviar(
            sesion,
            "/api/solicitudes/" + id + "/respuestas-externas",
            Map.of("fechaRespuesta", hoy().toString()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    enviar(
            sesion,
            "/api/solicitudes/" + id + "/derivaciones",
            Map.of(
                "unidadDestino", "CPD (ficticio)", "fechaDerivacion", hoy().plusDays(3).toString()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_FUTURA"));
    enviar(
            sesion,
            "/api/solicitudes/" + id + "/respuestas-externas",
            Map.of(
                "unidadOrigen",
                "CPD (ficticio)",
                "fechaRespuesta",
                hoy().toString(),
                "derivacionId",
                derivacionOtra))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DERIVACION_NO_VALIDA"));

    // La evidencia de una respuesta externa debe ser correspondencia recibida.
    long emitido =
        json.readTree(
                enviar(sesion, "/api/correspondencia", oficioMinimo("EMITIDA", "Oficio ficticio"))
                    .andExpect(status().isCreated())
                    .andReturn()
                    .getResponse()
                    .getContentAsString())
            .get("id")
            .asLong();
    enviar(
            sesion,
            "/api/solicitudes/" + id + "/respuestas-externas",
            Map.of(
                "unidadOrigen",
                "CPD (ficticio)",
                "fechaRespuesta",
                hoy().toString(),
                "correspondenciaId",
                emitido))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("EVIDENCIA_NO_VALIDA"));
    // En cambio, sirve como evidencia de la derivación (oficio emitido).
    enviar(
            sesion,
            "/api/solicitudes/" + id + "/derivaciones",
            Map.of(
                "unidadDestino",
                "CPD (ficticio)",
                "fechaDerivacion",
                hoy().toString(),
                "correspondenciaId",
                emitido))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.historial[1].correspondenciaId").value(emitido));
  }

  @Test
  void solicitud_inexistente_responde_404() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    detalle(sesion, 987654321L)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("SOLICITUD_NO_ENCONTRADA"));
    enviar(
            sesion,
            "/api/solicitudes/987654321/actuaciones",
            Map.of("tipo", "OBSERVACION", "descripcion", "x"))
        .andExpect(status().isNotFound());
  }

  // ---------- documentos (RF-24) ----------

  @Test
  void un_documento_se_adjunta_como_evidencia_y_se_descarga_sin_modificarlo() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, solicitud("CAMBIO_CARRERA", "Estudiante ficticio"));
    byte[] original = ArchivosDePrueba.pdf();

    long adjuntoId =
        leer(mvc.perform(
                    multipart("/api/solicitudes/" + id + "/adjuntos")
                        .file(
                            new MockMultipartFile(
                                "archivo", "carta-ficticia.pdf", "application/pdf", original))
                        .session(sesion)
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.formato").value("PDF")))
            .get("id")
            .asLong();

    detalle(sesion, id)
        .andExpect(jsonPath("$.adjuntos[0].id").value(adjuntoId))
        .andExpect(jsonPath("$.historial[1].tipo").value("DOCUMENTO_AGREGADO"));

    byte[] descargado =
        mvc.perform(
                get("/api/solicitudes/" + id + "/adjuntos/" + adjuntoId + "/contenido")
                    .session(sesionDe(Perfil.COORDINACION)))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "private, no-store"))
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    assertThat(descargado).isEqualTo(original);

    // El adjunto sirve de evidencia de una respuesta externa de la misma solicitud.
    enviar(
            sesion,
            "/api/solicitudes/" + id + "/respuestas-externas",
            Map.of(
                "unidadOrigen",
                "Campus (ficticio)",
                "fechaRespuesta",
                hoy().toString(),
                "adjuntoEvidenciaId",
                adjuntoId))
        .andExpect(status().isCreated());

    // Un ejecutable con extensión PDF se rechaza y el intento queda auditado.
    mvc.perform(
            multipart("/api/solicitudes/" + id + "/adjuntos")
                .file(
                    new MockMultipartFile(
                        "archivo", "falso.pdf", "application/pdf", ArchivosDePrueba.ejecutable()))
                .session(sesion)
                .with(csrf()))
        .andExpect(status().is4xxClientError());
    assertThat(auditoriaDeEntidad("SOLICITUD_ADJUNTO_RECHAZADO", "solicitud", id)).hasSize(1);
    assertThat(auditoriaDeEntidad("SOLICITUD_ADJUNTO_DESCARGADO", "solicitud", id)).hasSize(1);
  }
}
