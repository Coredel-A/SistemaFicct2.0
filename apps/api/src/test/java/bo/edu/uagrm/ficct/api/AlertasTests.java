package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 7, MOD-15 (RF-08, RF-29; CU-28; FEAT-ANA-001): alertas calculadas con reglas ya
 * aprobadas y atención humana que no toca el registro de origen. Datos ficticios.
 */
class AlertasTests extends PruebaIntegracionApi {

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

  /** La alerta de esa regla y registro, o nulo si no está vigente. */
  private JsonNode alerta(MockHttpSession sesion, String regla, long entidadId) throws Exception {
    JsonNode respuesta =
        leer(mvc.perform(get("/api/alertas").session(sesion)).andExpect(status().isOk()));
    for (JsonNode a : respuesta.get("alertas")) {
      if (a.get("regla").asString().equals(regla) && a.get("entidadId").asLong() == entidadId) {
        return a;
      }
    }
    return null;
  }

  private static Map<String, Object> atencion(JsonNode alerta, String estado, String nota) {
    Map<String, Object> datos = new HashMap<>();
    datos.put("regla", alerta.get("regla").asString());
    datos.put("entidadId", alerta.get("entidadId").asLong());
    datos.put("condicion", alerta.get("condicion").asString());
    datos.put("estado", estado);
    datos.put("nota", nota);
    return datos;
  }

  private ResultActions atender(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    return enviar(sesion, "/api/alertas/atenciones", datos);
  }

  private long oficio(MockHttpSession sesion, LocalDate seguimiento, String asunto)
      throws Exception {
    Map<String, Object> datos = oficioMinimo("EMITIDA", asunto);
    datos.put("fechaSeguimiento", seguimiento.toString());
    return leer(enviar(sesion, "/api/correspondencia", datos).andExpect(status().isCreated()))
        .get("id")
        .asLong();
  }

  /** Temporada cerrada ayer con una solicitud en la situación inicial; devuelve la temporada. */
  private long temporadaCerrada(String periodo) throws Exception {
    abrirTemporada("CAMBIO_CARRERA", periodo);
    Map<String, Object> datos =
        SolicitudesTests.solicitud("CAMBIO_CARRERA", "Estudiante Reservado");
    datos.put("periodo", periodo);
    enviar(sesionDe(Perfil.SECRETARIA), "/api/solicitudes", datos).andExpect(status().isCreated());
    jdbc.update(
        """
        INSERT INTO ventana_recepcion (periodo, tipo_tramite, clase, desde, hasta, registrado_en,
          registrado_por_id)
        SELECT ?, 'CAMBIO_CARRERA', 'CORRECCION', '2000-01-01', ?, now(), min(id) FROM usuarios
        """,
        periodo,
        hoy().minusDays(1));
    return jdbc.queryForObject(
        "SELECT id FROM temporada_tramite WHERE tipo_tramite = 'CAMBIO_CARRERA' AND periodo = ?",
        Long.class,
        periodo);
  }

  /** Oferta con un grupo de la capacidad indicada. */
  private long oferta(int capacidad) {
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    long malla =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', 1, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            nombreUnico("ALE"),
            autor);
    long materia =
        jdbc.queryForObject(
            """
            INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
            VALUES (?, 1, 'PRB-101', 'Materia ficticia', 1) RETURNING id
            """,
            Long.class,
            malla);
    long oferta =
        jdbc.queryForObject(
            """
            INSERT INTO oferta_version (carrera_codigo, periodo, numero, malla_version_id, fuente,
              registrado_en, registrado_por_id)
            SELECT carrera_codigo, '1-2099', 1, id, 'Fuente ficticia', now(), ?
            FROM malla_version WHERE id = ? RETURNING id
            """,
            Long.class,
            autor,
            malla);
    jdbc.update(
        """
        INSERT INTO oferta_grupo (oferta_id, malla_version_id, materia_id, orden, codigo, modalidad,
          capacidad, capacidad_origen)
        VALUES (?, ?, ?, 1, 'SA', 'PRESENCIAL', ?, 'Dato ficticio')
        """,
        oferta,
        malla,
        materia,
        capacidad);
    return oferta;
  }

  // ---------- permisos ----------

  @Test
  void la_matriz_asigna_los_permisos_del_incremento() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil))
          .contains(
              Permiso.CONSULTAR_ALERTAS,
              Permiso.ATENDER_ALERTAS,
              Permiso.CONSULTAR_REPORTES,
              Permiso.EXPORTAR_REPORTES);
      assertThat(MatrizPermisos.tienePermiso(perfil, Permiso.CONSULTAR_ESTIMACIONES))
          .isEqualTo(perfil != Perfil.SECRETARIA);
    }
  }

  @Test
  void sin_sesion_no_hay_alertas_ni_atenciones() throws Exception {
    mvc.perform(get("/api/alertas")).andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/alertas/atenciones")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isUnauthorized());
  }

  // ---------- reglas ----------

  @Test
  void un_seguimiento_vencido_explica_su_motivo_sin_datos_personales() throws Exception {
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    String asunto = nombreUnico("Asunto reservado");
    long vencido = oficio(secretaria, hoy().minusDays(3), asunto);
    long futuro = oficio(secretaria, hoy().plusDays(3), asunto);

    JsonNode a = alerta(secretaria, "SEGUIMIENTO_VENCIDO", vencido);
    assertThat(a).isNotNull();
    assertThat(a.get("estado").asString()).isEqualTo("PENDIENTE");
    assertThat(a.get("desde").asString()).isEqualTo(hoy().minusDays(3).toString());
    for (String campo : List.of("titulo", "motivo", "fuente", "periodo", "limitacion")) {
      assertThat(a.get(campo).asString()).as(campo).isNotBlank();
    }
    assertThat(a.get("factores").size()).isPositive();
    assertThat(a.toString()).doesNotContain(asunto);
    assertThat(alerta(secretaria, "SEGUIMIENTO_VENCIDO", futuro)).isNull();
  }

  @Test
  void una_recepcion_cerrada_avisa_de_las_solicitudes_sin_resultado() throws Exception {
    String periodo = nombreUnico("A");
    long temporada = temporadaCerrada(periodo);

    JsonNode a = alerta(sesionDe(Perfil.COORDINACION), "SOLICITUDES_SIN_RESULTADO", temporada);
    assertThat(a.get("motivo").asString()).contains("queda 1 solicitud sin resultado");
    assertThat(a.get("periodo").asString()).contains(periodo);
    assertThat(a.get("puedeAtender").asBoolean()).isTrue();
    assertThat(a.toString()).doesNotContain("Reservado");

    // Secretaría la ve, pero no revisa solicitudes: no puede atenderla, tampoco a mano.
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    JsonNode suya = alerta(secretaria, "SOLICITUDES_SIN_RESULTADO", temporada);
    assertThat(suya.get("puedeAtender").asBoolean()).isFalse();
    atender(secretaria, atencion(suya, "ATENDIDA", "Intento")).andExpect(status().isForbidden());
  }

  @Test
  void una_temporada_abierta_no_avisa() throws Exception {
    String periodo = nombreUnico("A");
    abrirTemporada("CAMBIO_CARRERA", periodo);
    Map<String, Object> datos = SolicitudesTests.solicitud("CAMBIO_CARRERA", "Estudiante");
    datos.put("periodo", periodo);
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    enviar(director, "/api/solicitudes", datos).andExpect(status().isCreated());
    long temporada =
        jdbc.queryForObject(
            "SELECT id FROM temporada_tramite WHERE periodo = ?", Long.class, periodo);
    assertThat(alerta(director, "SOLICITUDES_SIN_RESULTADO", temporada)).isNull();
  }

  @Test
  void la_capacidad_avisa_solo_por_encima_del_limite_configurado() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long excedida = oferta(120);
    long dentro = oferta(100);

    JsonNode a = alerta(director, "CAPACIDAD_SOBRE_LIMITE", excedida);
    assertThat(a.get("factores").toString()).contains("PRB-101 grupo SA: capacidad de 120");
    assertThat(a.get("limitacion").asString()).contains("no la cantidad de inscritos");
    assertThat(alerta(director, "CAPACIDAD_SOBRE_LIMITE", dentro)).isNull();
  }

  // ---------- atención ----------

  @Test
  void atender_deja_constancia_y_no_cambia_el_oficio() throws Exception {
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    long id = oficio(secretaria, hoy().minusDays(1), "Oficio ficticio");
    Map<String, Object> antes = jdbc.queryForMap("SELECT * FROM correspondencia WHERE id = ?", id);
    JsonNode a = alerta(secretaria, "SEGUIMIENTO_VENCIDO", id);

    atender(secretaria, atencion(a, "ATENDIDA", "  ")).andExpect(status().isBadRequest());
    atender(secretaria, atencion(a, "PENDIENTE", "Sin cambio"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("ALERTA_SIN_CAMBIO"));
    atender(secretaria, atencion(a, "ATENDIDA", "Se llamó a la unidad"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.estado").value("ATENDIDA"))
        .andExpect(jsonPath("$.atenciones[0].nota").value("Se llamó a la unidad"))
        .andExpect(jsonPath("$.atenciones[0].registradoPor.nombreCompleto").isNotEmpty());

    // Sigue vigente, atendida; se puede devolver a pendiente y se conserva lo anterior.
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    assertThat(alerta(director, "SEGUIMIENTO_VENCIDO", id).get("estado").asString())
        .isEqualTo("ATENDIDA");
    atender(director, atencion(a, "PENDIENTE", "Falta la respuesta"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.estado").value("PENDIENTE"))
        .andExpect(jsonPath("$.atenciones.length()").value(2));

    assertThat(jdbc.queryForMap("SELECT * FROM correspondencia WHERE id = ?", id)).isEqualTo(antes);
    List<Long> atenciones =
        jdbc.queryForList(
            "SELECT id FROM alerta_atencion WHERE entidad_id = ? AND regla = 'SEGUIMIENTO_VENCIDO'",
            Long.class,
            id);
    assertThat(
            auditoriaDeEntidad(
                "ALERTA_ATENCION_REGISTRADA", "alerta_atencion", atenciones.getFirst()))
        .hasSize(1);
    assertThat(bitacoraCompleta()).doesNotContain("Se llamó a la unidad");
    assertThatThrownBy(
            () -> jdbc.update("DELETE FROM alerta_atencion WHERE id = ?", atenciones.getFirst()))
        .hasMessageContaining("alerta_atencion");
  }

  @Test
  void si_cambia_el_hecho_la_alerta_vuelve_a_estar_pendiente() throws Exception {
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    long id = oficio(secretaria, hoy().minusDays(5), "Oficio ficticio");
    JsonNode a = alerta(secretaria, "SEGUIMIENTO_VENCIDO", id);
    atender(secretaria, atencion(a, "ATENDIDA", "Se amplió el plazo"))
        .andExpect(status().isCreated());

    jdbc.update(
        "UPDATE correspondencia SET fecha_seguimiento = ? WHERE id = ?", hoy().minusDays(1), id);

    assertThat(alerta(secretaria, "SEGUIMIENTO_VENCIDO", id).get("estado").asString())
        .isEqualTo("PENDIENTE");
    // La condición anterior ya no existe: no se atiende una alerta que dejó de cumplirse.
    atender(secretaria, atencion(a, "PENDIENTE", "Tarde"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("ALERTA_NO_VIGENTE"));
  }
}
