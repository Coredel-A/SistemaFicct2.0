package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
 * Incremento 5, MOD-11 (RF-22, CU-22; validación del 2026-12-11): POA cargado a mano con su PDF
 * oficial, avances por actividad y comparación entre gestiones. Los montos y el PDF solo los ve el
 * Director. Montos y textos ficticios.
 */
class PoaTests extends PruebaIntegracionApi {

  int anioLibre() {
    return jdbc.queryForObject(
        "SELECT min(y) FROM generate_series(2000, 2100) y"
            + " WHERE y NOT IN (SELECT anio FROM poa_gestion)",
        Integer.class);
  }

  static Map<String, Object> gestion(int anio) {
    Map<String, Object> g = new HashMap<>();
    g.put("anio", anio);
    g.put("presupuestoTotal", "1000.00");
    g.put("observacion", "POA ficticio");
    g.put(
        "actividades",
        List.of(
            Map.of(
                "descripcion", "Actividad ficticia A",
                "meta", "Meta ficticia A",
                "presupuestoAsignado", "600.00"),
            Map.of(
                "descripcion", "Actividad ficticia B",
                "meta", "Meta ficticia B",
                "presupuestoAsignado", "400.00")));
    g.put(
        "partidas",
        List.of(Map.of("codigo", "99900", "descripcion", "Partida ficticia", "monto", "1000.00")));
    return g;
  }

  ResultActions multiparte(
      MockHttpSession sesion, String url, Map<String, ?> datos, boolean conDocumento)
      throws Exception {
    String parte = url.equals("/api/poa") ? "firmado" : "documento";
    return enviar(sesion, url, datos, conDocumento ? List.of(parte) : List.of());
  }

  ResultActions enviar(
      MockHttpSession sesion, String url, Map<String, ?> datos, List<String> partes)
      throws Exception {
    MockMultipartHttpServletRequestBuilder peticion = multipart(url);
    peticion.file(
        new MockMultipartFile(
            "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()));
    for (String parte : partes) {
      peticion.file(
          new MockMultipartFile(parte, "poa.pdf", "application/pdf", ArchivosDePrueba.pdf()));
    }
    return mvc.perform(peticion.session(sesion).with(csrf()));
  }

  JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  ResultActions avance(
      MockHttpSession sesion,
      long actividadId,
      String fecha,
      String porcentaje,
      String monto,
      String estado,
      boolean conDocumento)
      throws Exception {
    return multiparte(
        sesion,
        "/api/poa/actividades/" + actividadId + "/avances",
        Map.of(
            "fechaCorte", fecha,
            "porcentajeAvance", porcentaje,
            "montoEjecutado", monto,
            "estado", estado),
        conDocumento);
  }

  @Test
  void solo_el_director_registra_y_ve_montos() {
    assertThat(MatrizPermisos.permisosDe(Perfil.DIRECTOR))
        .contains(Permiso.CONSULTAR_POA, Permiso.REGISTRAR_POA, Permiso.VER_MONTOS_POA);
    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      assertThat(MatrizPermisos.permisosDe(perfil))
          .contains(Permiso.CONSULTAR_POA)
          .doesNotContain(Permiso.REGISTRAR_POA, Permiso.VER_MONTOS_POA);
    }
  }

  @Test
  void el_director_registra_el_poa_y_sus_avances_y_compara_gestiones() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    int anio = anioLibre();

    multiparte(director, "/api/poa", gestion(anio), false)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").isNotEmpty());

    JsonNode creada =
        leer(
            multiparte(director, "/api/poa", gestion(anio), true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gestion.anio").value(anio))
                .andExpect(jsonPath("$.gestion.actividades").value(2))
                .andExpect(jsonPath("$.gestion.pendientes").value(2))
                .andExpect(jsonPath("$.conMontos").value(true))
                .andExpect(jsonPath("$.documentos[0].tipo").value("FIRMADO"))
                .andExpect(jsonPath("$.documentos[0].nombre").value("poa.pdf"))
                .andExpect(jsonPath("$.gestion.conAvance").value(0))
                .andExpect(jsonPath("$.partidas[0].codigo").value("99900"))
                .andExpect(jsonPath("$.actividades[0].orden").value(1))
                .andExpect(jsonPath("$.actividades[0].avance").doesNotExist()));
    long gestionId = creada.path("gestion").path("id").asLong();
    long actividadA = creada.path("actividades").path(0).path("id").asLong();
    long actividadB = creada.path("actividades").path(1).path("id").asLong();

    multiparte(director, "/api/poa", gestion(anio), true)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("GESTION_DUPLICADA"));

    avance(director, actividadA, "2026-06-30", "50", "200.00", "EN_CURSO", false)
        .andExpect(status().isCreated());
    avance(director, actividadA, "2026-06-01", "60", "250.00", "EN_CURSO", false)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_CORTE_ANTERIOR"));
    avance(director, actividadA, "2026-12-01", "100", "600.00", "CUMPLIDA", true)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.actividades[0].avance.estado").value("CUMPLIDA"))
        .andExpect(jsonPath("$.actividades[0].historial.length()").value(2))
        .andExpect(jsonPath("$.actividades[0].avance.documento.nombre").value("poa.pdf"));
    avance(director, actividadB, "2026-12-01", "101", "0", "EN_CURSO", false)
        .andExpect(status().isBadRequest());
    avance(director, 999999999L, "2026-12-01", "10", "0", "EN_CURSO", false)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("ACTIVIDAD_NO_ENCONTRADA"));

    JsonNode lista =
        leer(mvc.perform(get("/api/poa").session(director)).andExpect(status().isOk()));
    JsonNode fila = null;
    for (JsonNode g : lista) {
      if (g.path("id").asLong() == gestionId) {
        fila = g;
      }
    }
    assertThat(fila).isNotNull();
    assertThat(fila.path("cumplidas").asInt()).isEqualTo(1);
    assertThat(fila.path("pendientes").asInt()).isEqualTo(1);
    assertThat(fila.path("presupuestoAsignado").decimalValue()).isEqualByComparingTo("1000");
    assertThat(fila.path("montoEjecutado").decimalValue()).isEqualByComparingTo("600");
    assertThat(fila.path("porcentajeEjecucion").decimalValue()).isEqualByComparingTo("60");
    assertThat(fila.path("avancePromedio").decimalValue()).isEqualByComparingTo("50");

    assertThat(auditoriaDeEntidad("POA_GESTION_REGISTRADA", "poa_gestion", gestionId)).hasSize(1);
    assertThat(auditoriaDeEntidad("POA_AVANCE_REGISTRADO", "poa_actividad", actividadA)).hasSize(2);

    long documentoId = creada.path("documentos").path(0).path("id").asLong();
    mvc.perform(get("/api/poa/" + gestionId + "/documentos/" + documentoId).session(director))
        .andExpect(status().isOk());
  }

  @Test
  void coordinacion_y_secretaria_ven_el_avance_sin_montos_ni_pdf() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    JsonNode creada =
        leer(
            multiparte(director, "/api/poa", gestion(anioLibre()), true)
                .andExpect(status().isCreated()));
    long gestionId = creada.path("gestion").path("id").asLong();
    long actividad = creada.path("actividades").path(0).path("id").asLong();
    long documentoId = creada.path("documentos").path(0).path("id").asLong();
    avance(director, actividad, "2026-06-30", "40", "100.00", "EN_CURSO", true)
        .andExpect(status().isCreated());

    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      MockHttpSession sesion = sesionDe(perfil);
      mvc.perform(get("/api/poa/" + gestionId).session(sesion))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.conMontos").value(false))
          .andExpect(jsonPath("$.documentos").isEmpty())
          .andExpect(jsonPath("$.partidas").isEmpty())
          .andExpect(jsonPath("$.gestion.presupuestoTotal").doesNotExist())
          .andExpect(jsonPath("$.gestion.montoEjecutado").doesNotExist())
          .andExpect(jsonPath("$.actividades[0].presupuestoAsignado").doesNotExist())
          .andExpect(jsonPath("$.actividades[0].avance.porcentajeAvance").value(40))
          .andExpect(jsonPath("$.actividades[0].avance.montoEjecutado").doesNotExist())
          .andExpect(jsonPath("$.actividades[0].avance.documento").doesNotExist());
      String lista =
          mvc.perform(get("/api/poa").session(sesion))
              .andExpect(status().isOk())
              .andReturn()
              .getResponse()
              .getContentAsString();
      assertThat(json.readTree(lista).findValues("presupuestoTotal")).allMatch(JsonNode::isNull);
      mvc.perform(get("/api/poa/" + gestionId + "/documentos/" + documentoId).session(sesion))
          .andExpect(status().isForbidden());
      multiparte(sesion, "/api/poa", gestion(anioLibre()), true).andExpect(status().isForbidden());
      avance(sesion, actividad, "2026-07-30", "50", "0", "EN_CURSO", false)
          .andExpect(status().isForbidden());
    }
  }

  @Test
  void guarda_el_poa_digital_y_agrega_despues_el_firmado() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    JsonNode ambos =
        leer(
            enviar(director, "/api/poa", gestion(anioLibre()), List.of("firmado", "digital"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentos.length()").value(2))
                .andExpect(jsonPath("$.gestion.firmado").value(true))
                .andExpect(jsonPath("$.gestion.digital").value(true)));
    assertThat(ambos.path("documentos").findValuesAsString("tipo"))
        .containsExactlyInAnyOrder("FIRMADO", "DIGITAL");

    long id =
        leer(enviar(director, "/api/poa", gestion(anioLibre()), List.of("digital"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gestion.firmado").value(false)))
            .path("gestion")
            .path("id")
            .asLong();
    String url = "/api/poa/" + id + "/documentos?tipo=FIRMADO";
    enviar(director, url, Map.of(), List.of()).andExpect(status().isBadRequest());
    JsonNode completo =
        leer(
            enviar(director, url, Map.of(), List.of("documento"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentos[0].tipo").value("FIRMADO"))
                .andExpect(jsonPath("$.documentos.length()").value(2)));
    assertThat(auditoriaDeEntidad("POA_DOCUMENTO_AGREGADO", "poa_gestion", id)).hasSize(1);
    for (JsonNode d : completo.path("documentos")) {
      mvc.perform(get("/api/poa/" + id + "/documentos/" + d.path("id").asLong()).session(director))
          .andExpect(status().isOk());
    }
    enviar(sesionDe(Perfil.COORDINACION), url, Map.of(), List.of("documento"))
        .andExpect(status().isForbidden());
    enviar(director, "/api/poa/999999999/documentos?tipo=DIGITAL", Map.of(), List.of("documento"))
        .andExpect(status().isNotFound());
  }

  @Test
  void el_reporte_reune_las_gestiones_y_oculta_los_montos_a_los_demas_perfiles() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String nombre = "Actividad repetida " + System.nanoTime();
    int primera = anioLibre();
    for (String variante : List.of(nombre, nombre.toUpperCase() + ".")) {
      Map<String, Object> g = gestion(anioLibre());
      g.put("actividades", List.of(Map.of("descripcion", variante, "presupuestoAsignado", "1000")));
      multiparte(director, "/api/poa", g, true).andExpect(status().isCreated());
    }
    JsonNode reporte =
        leer(mvc.perform(get("/api/poa/reporte").session(director)).andExpect(status().isOk()));
    JsonNode repetida = null;
    for (JsonNode a : reporte.path("actividades")) {
      if (a.path("descripcion").asString().equals(nombre)) {
        repetida = a;
      }
    }
    assertThat(repetida).isNotNull();
    assertThat(repetida.path("gestiones")).hasSize(2);
    assertThat(repetida.path("gestiones").path(0).path("anio").asInt()).isEqualTo(primera);
    assertThat(repetida.path("gestiones").path(0).path("meta").isNull()).isTrue();
    assertThat(repetida.path("gestiones").path(0).path("estado").isNull()).isTrue();
    assertThat(reporte.path("partidas").path(0).path("gestiones").size()).isGreaterThanOrEqualTo(2);

    JsonNode sinMontos =
        leer(
            mvc.perform(get("/api/poa/reporte").session(sesionDe(Perfil.SECRETARIA)))
                .andExpect(status().isOk()));
    assertThat(sinMontos.path("conMontos").asBoolean()).isFalse();
    assertThat(sinMontos.path("partidas")).isEmpty();
    for (String campo : List.of("presupuesto", "ejecutado", "presupuestoTotal", "montoEjecutado")) {
      assertThat(sinMontos.findValues(campo)).allMatch(JsonNode::isNull);
    }
  }

  @Test
  void el_poa_es_de_solo_insercion() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long gestionId =
        leer(multiparte(director, "/api/poa", gestion(anioLibre()), true)
                .andExpect(status().isCreated()))
            .path("gestion")
            .path("id")
            .asLong();
    for (String sql :
        List.of(
            "UPDATE poa_gestion SET presupuesto_total = 0 WHERE id = ?",
            "DELETE FROM poa_actividad WHERE gestion_id = ?",
            "DELETE FROM poa_documento WHERE gestion_id = ?",
            "UPDATE poa_partida SET monto = 0 WHERE gestion_id = ?")) {
      assertThatThrownBy(() -> jdbc.update(sql, gestionId))
          .rootCause()
          .hasMessageContaining("solo inserción");
    }
  }
}
