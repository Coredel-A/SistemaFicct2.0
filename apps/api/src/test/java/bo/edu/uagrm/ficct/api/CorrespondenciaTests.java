package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRegistro;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaService;
import bo.edu.uagrm.ficct.api.correspondencia.TipoCorrespondencia;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FEAT-CORR-001 (RF-05..RF-08; CU-05, CU-07, CU-08): registro, consulta, historial, respuestas,
 * reiterativas, seguimiento, alertas internas, búsqueda y permisos. Datos ficticios.
 */
class CorrespondenciaTests extends PruebaIntegracionApi {

  @Autowired CorrespondenciaService servicio;

  @AfterEach
  void limpiarContexto() {
    SecurityContextHolder.clearContext();
  }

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

  private long registrar(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    String respuesta =
        enviar(sesion, "/api/correspondencia", datos)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(respuesta).get("id").asLong();
  }

  private static Map<String, Object> oficio(String tipo, String asunto) {
    return oficioMinimo(tipo, asunto);
  }

  private ResultActions detalle(MockHttpSession sesion, long id) throws Exception {
    return mvc.perform(get("/api/correspondencia/" + id).session(sesion));
  }

  // ---------- registro (CU-05) ----------

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void los_tres_perfiles_registran_y_consultan(Perfil perfil) throws Exception {
    MockHttpSession sesion = sesionDe(perfil);
    Map<String, Object> datos = oficio("RECIBIDA", "Solicitud ficticia de información");
    datos.put("referenciaExterna", "CITE: OF-ficticio N.º 0042/2026");
    datos.put("remitente", "Unidad ficticia A");
    datos.put("destinatario", "Dirección de Carrera");
    datos.put("fechaDocumento", "2026-12-01");
    datos.put("fechaRecepcion", "2026-12-03");

    long id = registrar(sesion, datos);

    detalle(sesion, id)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tipo").value("RECIBIDA"))
        // La referencia externa se conserva exactamente; no hay correlativo generado.
        .andExpect(jsonPath("$.referenciaExterna").value("CITE: OF-ficticio N.º 0042/2026"))
        .andExpect(jsonPath("$.fechaRecepcion").value("2026-12-03"))
        .andExpect(jsonPath("$.creadoPor.nombreCompleto").exists())
        .andExpect(jsonPath("$.historial[0].tipo").value("REGISTRO"))
        .andExpect(jsonPath("$.fechaSeguimiento").doesNotExist())
        .andExpect(jsonPath("$.alertaSeguimiento").value(false));

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM correspondencia WHERE id = ? AND creado_por_id IS NOT NULL",
                Long.class,
                id))
        .isOne();
    assertThat(auditoriaDeCorrespondencia("CORRESPONDENCIA_REGISTRADA", id)).hasSize(1);
  }

  @Test
  void no_se_inventa_fecha_de_seguimiento_y_el_tipo_es_obligatorio() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, oficio("EMITIDA", "Sin seguimiento"));
    detalle(sesion, id).andExpect(jsonPath("$.fechaSeguimiento").doesNotExist());

    enviar(sesion, "/api/correspondencia", Map.of("asunto", "Sin tipo"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
  }

  @Test
  void rechaza_fechas_que_no_corresponden_al_tipo_y_textos_demasiado_largos() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    Map<String, Object> emitidaConRecepcion = oficio("EMITIDA", "x");
    emitidaConRecepcion.put("fechaRecepcion", "2026-12-01");
    enviar(sesion, "/api/correspondencia", emitidaConRecepcion)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_NO_CORRESPONDE"));

    Map<String, Object> recibidaConEmision = oficio("RECIBIDA", "x");
    recibidaConEmision.put("fechaEmision", "2026-12-01");
    enviar(sesion, "/api/correspondencia", recibidaConEmision)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_NO_CORRESPONDE"));

    enviar(sesion, "/api/correspondencia", oficio("RECIBIDA", "a".repeat(501)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
  }

  // ---------- permisos ----------

  @Test
  void la_matriz_da_consulta_y_registro_de_correspondencia_a_los_tres_perfiles() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil))
          .contains(Permiso.CONSULTAR_CORRESPONDENCIA, Permiso.REGISTRAR_CORRESPONDENCIA);
    }
  }

  @Test
  void sin_sesion_se_responde_401_y_sin_csrf_403() throws Exception {
    mvc.perform(get("/api/correspondencia")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/correspondencia/alertas")).andExpect(status().isUnauthorized());

    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    mvc.perform(
            post("/api/correspondencia")
                .session(sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("tipo", "RECIBIDA"))))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
  }

  @Test
  void una_cuenta_sin_permisos_de_correspondencia_es_rechazada_por_url_y_por_metodo()
      throws Exception {
    // Usuario que solo puede consultar su sesión (como cualquier perfil futuro sin este permiso).
    var sinPermiso =
        user("sin-permiso").authorities(new SimpleGrantedAuthority("PERM_CONSULTAR_SESION_PROPIA"));
    mvc.perform(get("/api/correspondencia").with(sinPermiso)).andExpect(status().isForbidden());
    mvc.perform(
            post("/api/correspondencia")
                .with(sinPermiso)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("tipo", "RECIBIDA"))))
        .andExpect(status().isForbidden());

    // Solo consulta: puede leer, no registrar.
    var soloConsulta =
        user("solo-consulta")
            .authorities(new SimpleGrantedAuthority("PERM_CONSULTAR_CORRESPONDENCIA"));
    mvc.perform(get("/api/correspondencia").with(soloConsulta)).andExpect(status().isOk());
    mvc.perform(
            post("/api/correspondencia")
                .with(soloConsulta)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("tipo", "RECIBIDA"))))
        .andExpect(status().isForbidden());

    // La autorización también se aplica en el servicio, no solo en las URL.
    UsuarioAutenticado actor =
        new UsuarioAutenticado(
            1L, "sin-permiso", "Persona ficticia", Perfil.SECRETARIA, true, null);
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                actor, null, List.of(new SimpleGrantedAuthority("PERM_CONSULTAR_SESION_PROPIA"))));
    assertThatThrownBy(() ->
            servicio.registrar(
                new SolicitudRegistro(
                    TipoCorrespondencia.RECIBIDA,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null),
                actor,
                "127.0.0.1"))
        .isInstanceOf(AccessDeniedException.class);
  }

  // ---------- historial, respuestas y reiterativas (CU-07) ----------

  @Test
  void la_actuacion_queda_en_el_historial_con_autor_y_fecha() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, oficio("RECIBIDA", "Historial"));

    enviar(
            sesion,
            "/api/correspondencia/" + id + "/actuaciones",
            Map.of(
                "descripcion",
                "Derivado a Coordinación para revisión",
                "fechaActuacion",
                "2026-12-05"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.historial[1].tipo").value("ACTUACION"))
        .andExpect(
            jsonPath("$.historial[1].descripcion").value("Derivado a Coordinación para revisión"))
        .andExpect(jsonPath("$.historial[1].fechaActuacion").value("2026-12-05"))
        .andExpect(jsonPath("$.historial[1].registradoPor.nombreCompleto").exists())
        .andExpect(jsonPath("$.historial[1].registradoEn").exists());

    enviar(sesion, "/api/correspondencia/" + id + "/actuaciones", Map.of("descripcion", " "))
        .andExpect(status().isBadRequest());
    assertThat(auditoriaDeCorrespondencia("ACTUACION_REGISTRADA", id)).hasSize(1);
  }

  @Test
  void la_respuesta_externa_se_vincula_al_oficio_con_su_origen_y_quita_la_alerta()
      throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    Map<String, Object> datos = oficio("EMITIDA", "Consulta a unidad externa");
    datos.put("fechaSeguimiento", hoy().toString());
    long id = registrar(sesion, datos);
    detalle(sesion, id).andExpect(jsonPath("$.alertaSeguimiento").value(true));

    // El origen externo es obligatorio para identificar la respuesta.
    enviar(sesion, "/api/correspondencia/" + id + "/respuestas", Map.of("descripcion", "x"))
        .andExpect(status().isBadRequest());

    Map<String, Object> recibida = oficio("RECIBIDA", "Respuesta ficticia");
    long respuestaId = registrar(sesion, recibida);
    enviar(
            sesion,
            "/api/correspondencia/" + id + "/respuestas",
            Map.of(
                "origenExterno", "Unidad ficticia B",
                "descripcion", "Remite la información solicitada",
                "fechaRespuesta", "2026-12-06",
                "correspondenciaRespuestaId", respuestaId))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.historial[1].tipo").value("RESPUESTA_EXTERNA"))
        .andExpect(jsonPath("$.historial[1].origenExterno").value("Unidad ficticia B"))
        .andExpect(jsonPath("$.historial[1].correspondenciaRelacionadaId").value(respuestaId))
        .andExpect(jsonPath("$.respuestaRegistradaEn").exists())
        .andExpect(jsonPath("$.alertaSeguimiento").value(false))
        .andExpect(jsonPath("$.relaciones[0].correspondenciaId").value(respuestaId));

    detalle(sesion, respuestaId)
        .andExpect(jsonPath("$.relaciones[0].correspondenciaId").value(id))
        .andExpect(jsonPath("$.relaciones[0].sentido").value("SALIENTE"));
    assertThat(auditoriaDeCorrespondencia("RESPUESTA_REGISTRADA", id)).hasSize(1);
  }

  @Test
  void la_respuesta_rechaza_evidencias_y_registros_no_validos() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long id = registrar(sesion, oficio("EMITIDA", "Original"));
    long emitida = registrar(sesion, oficio("EMITIDA", "Otra emitida"));

    enviar(
            sesion,
            "/api/correspondencia/" + id + "/respuestas",
            Map.of("origenExterno", "Unidad", "correspondenciaRespuestaId", emitida))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RESPUESTA_NO_RECIBIDA"));
    enviar(
            sesion,
            "/api/correspondencia/" + id + "/respuestas",
            Map.of("origenExterno", "Unidad", "correspondenciaRespuestaId", id))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RELACION_MISMO_REGISTRO"));
    enviar(
            sesion,
            "/api/correspondencia/" + id + "/respuestas",
            Map.of("origenExterno", "Unidad", "adjuntoEvidenciaId", 999_999))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("EVIDENCIA_NO_VALIDA"));
    enviar(
            sesion,
            "/api/correspondencia/" + id + "/respuestas",
            Map.of("origenExterno", "Unidad", "correspondenciaRespuestaId", 999_999))
        .andExpect(status().isNotFound());
  }

  @Test
  void la_reiterativa_es_una_nueva_emitida_relacionada_con_el_original_y_no_se_envia()
      throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    Map<String, Object> datos = oficio("EMITIDA", "Pedido original");
    datos.put("fechaSeguimiento", hoy().minusDays(1).toString());
    long original = registrar(sesion, datos);

    String cuerpo =
        enviar(
                sesion,
                "/api/correspondencia/" + original + "/reiterativas",
                Map.of(
                    "asunto",
                    "Reiterativa del pedido",
                    "destinatario",
                    "Unidad ficticia C",
                    "fechaEmision",
                    "2026-12-04"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tipo").value("EMITIDA"))
            .andExpect(jsonPath("$.relaciones[0].tipo").value("REITERATIVA_DE"))
            .andExpect(jsonPath("$.relaciones[0].sentido").value("SALIENTE"))
            .andExpect(jsonPath("$.relaciones[0].correspondenciaId").value(original))
            // Sin fecha de seguimiento propia si no se indica: no hay plazo por defecto.
            .andExpect(jsonPath("$.fechaSeguimiento").doesNotExist())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long reiterativa = json.readTree(cuerpo).get("id").asLong();

    detalle(sesion, original)
        .andExpect(jsonPath("$.historial[1].tipo").value("REITERATIVA_REGISTRADA"))
        .andExpect(jsonPath("$.historial[1].correspondenciaRelacionadaId").value(reiterativa))
        .andExpect(jsonPath("$.relaciones[0].sentido").value("ENTRANTE"))
        // Registrar una reiterativa no registra una respuesta: la alerta sigue visible.
        .andExpect(jsonPath("$.alertaSeguimiento").value(true));
    assertThat(auditoriaDeCorrespondencia("REITERATIVA_REGISTRADA", reiterativa)).hasSize(1);

    enviar(sesion, "/api/correspondencia/999999/reiterativas", Map.of("asunto", "x"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("CORRESPONDENCIA_NO_ENCONTRADA"));
  }

  @Test
  void relaciona_registros_sin_duplicados_ni_autorrelacion() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long a = registrar(sesion, oficio("RECIBIDA", "A"));
    long b = registrar(sesion, oficio("EMITIDA", "B"));
    String ruta = "/api/correspondencia/" + a + "/relaciones";

    enviar(sesion, ruta, Map.of("correspondenciaId", b))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.relaciones[0].tipo").value("RELACIONADA_CON"));
    detalle(sesion, b)
        .andExpect(jsonPath("$.relaciones[0].correspondenciaId").value(a))
        .andExpect(jsonPath("$.historial[1].tipo").value("RELACION_REGISTRADA"));

    enviar(sesion, ruta, Map.of("correspondenciaId", b))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("RELACION_EXISTENTE"));
    enviar(sesion, "/api/correspondencia/" + b + "/relaciones", Map.of("correspondenciaId", a))
        .andExpect(status().isConflict());
    enviar(sesion, ruta, Map.of("correspondenciaId", a))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RELACION_MISMO_REGISTRO"));
    enviar(sesion, ruta, Map.of("correspondenciaId", 999_999)).andExpect(status().isNotFound());
  }

  // ---------- seguimiento y alertas (RF-08) ----------

  @Test
  void la_fecha_de_seguimiento_es_individual_y_su_cambio_queda_en_el_historial() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long id = registrar(sesion, oficio("EMITIDA", "Seguimiento"));
    String ruta = "/api/correspondencia/" + id + "/seguimiento";
    LocalDate futura = hoy().plusDays(10);

    mvc.perform(
            put(ruta)
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("fechaSeguimiento", futura.toString()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fechaSeguimiento").value(futura.toString()))
        .andExpect(jsonPath("$.alertaSeguimiento").value(false))
        .andExpect(jsonPath("$.historial[1].tipo").value("SEGUIMIENTO_ACTUALIZADO"))
        .andExpect(jsonPath("$.historial[1].valorAnterior").doesNotExist())
        .andExpect(jsonPath("$.historial[1].valorNuevo").value(futura.toString()));

    // Quitar la fecha también queda registrado.
    Map<String, Object> sinFecha = new HashMap<>();
    sinFecha.put("fechaSeguimiento", null);
    mvc.perform(
            put(ruta)
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(sinFecha)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fechaSeguimiento").doesNotExist())
        .andExpect(jsonPath("$.historial[2].valorAnterior").value(futura.toString()));
    assertThat(auditoriaDeCorrespondencia("SEGUIMIENTO_ACTUALIZADO", id)).hasSize(2);
  }

  @Test
  void las_alertas_incluyen_solo_seguimientos_alcanzados_sin_respuesta() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    Map<String, Object> vencido = oficio("EMITIDA", "Vence hoy");
    vencido.put("fechaSeguimiento", hoy().toString());
    long conAlerta = registrar(sesion, vencido);
    Map<String, Object> futuro = oficio("EMITIDA", "Vence después");
    futuro.put("fechaSeguimiento", hoy().plusDays(3).toString());
    long sinAlerta = registrar(sesion, futuro);
    long sinFecha = registrar(sesion, oficio("EMITIDA", "Sin seguimiento"));

    String alertas =
        mvc.perform(get("/api/correspondencia/alertas").session(sesion))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    List<Long> ids = json.readTree(alertas).valueStream().map(n -> n.get("id").asLong()).toList();
    assertThat(ids).contains(conAlerta).doesNotContain(sinAlerta, sinFecha);

    // Cuando llega la fecha del segundo, aparece (el reloj avanza 3 días).
    reloj.avanzar(java.time.Duration.ofDays(3));
    String despues =
        mvc.perform(get("/api/correspondencia/alertas").session(sesionDe(Perfil.COORDINACION)))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(json.readTree(despues).valueStream().map(n -> n.get("id").asLong()).toList())
        .contains(conAlerta, sinAlerta)
        .doesNotContain(sinFecha);
  }

  // ---------- búsqueda (CU-08) ----------

  @Test
  void busca_por_tipo_texto_y_alerta_con_paginacion() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    String marca = nombreUnico("marca");
    Map<String, Object> r1 = oficio("RECIBIDA", "Convenio " + marca);
    r1.put("remitente", "Unidad ficticia D");
    long recibida = registrar(sesion, r1);
    Map<String, Object> e1 = oficio("EMITIDA", "Respuesta " + marca);
    e1.put("fechaSeguimiento", hoy().minusDays(2).toString());
    long emitida = registrar(sesion, e1);
    registrar(sesion, oficio("EMITIDA", "Otro asunto sin relación"));

    mvc.perform(get("/api/correspondencia").session(sesion).param("texto", marca))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(2))
        .andExpect(jsonPath("$.elementos[0].id").value(emitida))
        .andExpect(jsonPath("$.elementos[1].id").value(recibida));
    mvc.perform(
            get("/api/correspondencia")
                .session(sesion)
                .param("texto", marca)
                .param("tipo", "RECIBIDA"))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].remitente").value("Unidad ficticia D"));
    mvc.perform(
            get("/api/correspondencia")
                .session(sesion)
                .param("texto", marca)
                .param("soloAlertas", "true"))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].alertaSeguimiento").value(true));
    mvc.perform(
            get("/api/correspondencia")
                .session(sesion)
                .param("texto", marca)
                .param("tamano", "1")
                .param("pagina", "1"))
        .andExpect(jsonPath("$.elementos.length()").value(1))
        .andExpect(jsonPath("$.elementos[0].id").value(recibida));
    // Los comodines se buscan literalmente.
    mvc.perform(get("/api/correspondencia").session(sesion).param("texto", "%"))
        .andExpect(status().isOk());
    mvc.perform(get("/api/correspondencia").session(sesion).param("tamano", "500"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PAGINACION_INVALIDA"));
    mvc.perform(get("/api/correspondencia").session(sesion).param("tipo", "OTRO"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
  }

  @Test
  void un_registro_inexistente_responde_404() throws Exception {
    detalle(sesionDe(Perfil.SECRETARIA), 987_654)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("CORRESPONDENCIA_NO_ENCONTRADA"));
  }

  // ---------- integridad del historial ----------

  @Test
  void el_historial_y_los_metadatos_no_se_alteran_ni_se_borran() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long id = registrar(sesion, oficio("RECIBIDA", "Inalterable"));

    assertThatThrownBy(
            () -> jdbc.update("UPDATE correspondencia SET asunto = 'cambiado' WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo cambian mediante una corrección");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM correspondencia WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("no se elimina");
    assertThatThrownBy(() ->
            jdbc.update(
                "UPDATE correspondencia_actuacion SET descripcion = 'x' WHERE correspondencia_id = ?",
                id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() ->
            jdbc.update("DELETE FROM correspondencia_actuacion WHERE correspondencia_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.execute("TRUNCATE correspondencia_relacion"))
        .rootCause()
        .hasMessageContaining("solo inserción");

    // No hay operación HTTP de borrado.
    mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                    "/api/correspondencia/" + id)
                .session(sesion)
                .with(csrf()))
        .andExpect(status().is4xxClientError());
    detalle(sesion, id).andExpect(jsonPath("$.asunto").value("Inalterable"));
  }
}
