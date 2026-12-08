package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Detalle;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudAnulacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Base provisional del 2026-12-08 (DEC-F-015, FEAT-CORR-001): campos mínimos por dirección, fecha
 * de registro automática, número y adjunto opcionales, corrección y anulación auditables,
 * indicadores derivados, bandeja de avisos con responsable y denegación de accesos no autorizados.
 * Datos ficticios.
 */
class CorrespondenciaBaseProvisionalTests extends PruebaIntegracionApi {

  @Autowired CorrespondenciaService servicio;
  @Autowired PlatformTransactionManager transacciones;

  @AfterEach
  void limpiarContexto() {
    SecurityContextHolder.clearContext();
  }

  // ---------- utilidades ----------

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

  private long registrar(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    return leer(enviar(sesion, "/api/correspondencia", datos).andExpect(status().isCreated()))
        .get("id")
        .asLong();
  }

  private JsonNode detalle(MockHttpSession sesion, long id) throws Exception {
    return leer(mvc.perform(get("/api/correspondencia/" + id).session(sesion)));
  }

  private ResultActions corregir(
      MockHttpSession sesion, long id, long version, String motivo, Map<String, ?> cambios)
      throws Exception {
    Map<String, Object> datos = new HashMap<>();
    datos.put("version", version);
    datos.put("motivo", motivo);
    datos.put("cambios", cambios);
    return enviar(sesion, "/api/correspondencia/" + id + "/correcciones", datos);
  }

  private LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), ZoneId.of("America/La_Paz"));
  }

  /** Inserta un registro como los anteriores a la base provisional (solo con el tipo). */
  private long registroAnteriorIncompleto(String tipo) {
    long autor = crearUsuario(nombreUnico("autor"), Perfil.SECRETARIA);
    return jdbc.queryForObject(
        "INSERT INTO correspondencia (tipo, creado_en, creado_por_id) VALUES (?, now(), ?)"
            + " RETURNING id",
        Long.class,
        tipo,
        autor);
  }

  /** Asigna un responsable como lo haría una operación autorizada (aún no existe en la API). */
  private void asignarResponsable(long id, long usuarioId) {
    new TransactionTemplate(transacciones)
        .executeWithoutResult(estado -> {
          jdbc.queryForObject(
              "SELECT set_config('ficct.cambio_autorizado', ?, true)",
              String.class,
              String.valueOf(id));
          jdbc.update("UPDATE correspondencia SET responsable_id = ? WHERE id = ?", usuarioId, id);
        });
  }

  /** Ejecuta como un usuario con permisos explícitos (para operaciones que nadie tiene). */
  private UsuarioAutenticado comoUsuarioCon(Permiso... permisos) {
    String nombre = nombreUnico("con-permiso");
    long id = crearUsuario(nombre, Perfil.DIRECTOR);
    UsuarioAutenticado actor =
        new UsuarioAutenticado(id, nombre, "Persona ficticia", Perfil.DIRECTOR, true, null);
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                actor,
                null,
                java.util.Arrays.stream(permisos)
                    .map(p -> new SimpleGrantedAuthority(p.autoridad()))
                    .toList()));
    return actor;
  }

  // ---------- campos mínimos por dirección ----------

  @Test
  void un_oficio_recibido_exige_asunto_fecha_de_recepcion_y_remitente() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    JsonNode error =
        leer(
            enviar(sesion, "/api/correspondencia", Map.of("tipo", "RECIBIDA"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CAMPOS_MINIMOS_INCOMPLETOS")));
    assertThat(error.get("detalles").toString())
        .contains("asunto", "fechaRecepcion", "remitente")
        .doesNotContain("destinatario", "fechaEmision");

    Map<String, Object> sinRemitente = oficioMinimo("RECIBIDA", "Falta remitente");
    sinRemitente.put("remitente", "   ");
    enviar(sesion, "/api/correspondencia", sinRemitente)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detalles.length()").value(1))
        .andExpect(jsonPath("$.detalles[0]").value(org.hamcrest.Matchers.startsWith("remitente")));

    registrar(sesion, oficioMinimo("RECIBIDA", "Completo"));
  }

  @Test
  void un_oficio_emitido_exige_asunto_fecha_de_emision_y_destinatario() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    JsonNode error =
        leer(
            enviar(
                    sesion,
                    "/api/correspondencia",
                    Map.of("tipo", "EMITIDA", "asunto", "Sin destino", "remitente", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CAMPOS_MINIMOS_INCOMPLETOS")));
    assertThat(error.get("detalles").toString())
        .contains("fechaEmision", "destinatario")
        .doesNotContain("asunto:", "remitente", "fechaRecepcion");

    registrar(sesion, oficioMinimo("EMITIDA", "Completo"));
  }

  @Test
  void la_reiterativa_exige_los_campos_minimos_de_un_oficio_emitido() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long original = registrar(sesion, oficioMinimo("EMITIDA", "Original"));
    enviar(
            sesion,
            "/api/correspondencia/" + original + "/reiterativas",
            Map.of("asunto", "Reiterativa sin destino"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CAMPOS_MINIMOS_INCOMPLETOS"));
    // El rechazo no deja rastros: ni registro nuevo ni actuación en el original.
    assertThat(detalle(sesion, original).get("historial")).hasSize(1);
  }

  // ---------- fecha de registro automática; número y adjunto opcionales ----------

  @Test
  void la_fecha_de_registro_la_genera_el_sistema_y_es_distinta_de_las_del_documento()
      throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    Map<String, Object> datos = oficioMinimo("RECIBIDA", "Fechas separadas");
    datos.put("fechaDocumento", "2026-11-20");
    datos.put("fechaRecepcion", "2026-11-25");
    // Un intento de fijar la fecha de registro desde el cliente se ignora.
    datos.put("creadoEn", "2020-01-01T00:00:00Z");
    long id = registrar(sesion, datos);

    JsonNode d = detalle(sesion, id);
    assertThat(java.time.Instant.parse(d.get("creadoEn").asString()))
        .isCloseTo(
            reloj.instant(),
            org.assertj.core.api.Assertions.within(1, java.time.temporal.ChronoUnit.MILLIS));
    assertThat(d.get("fechaDocumento").asString()).isEqualTo("2026-11-20");
    assertThat(d.get("fechaRecepcion").asString()).isEqualTo("2026-11-25");
  }

  @Test
  void el_numero_oficial_y_el_adjunto_son_opcionales_y_no_se_inventa_correlativo()
      throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    Map<String, Object> datos = oficioMinimo("EMITIDA", "Sin número ni adjunto");
    long id = registrar(sesion, datos);

    JsonNode d = detalle(sesion, id);
    assertThat(d.get("referenciaExterna").isNull() || !d.has("referenciaExterna")).isTrue();
    assertThat(d.get("adjuntos")).isEmpty();
    assertThat(d.get("camposMinimosFaltantes")).isEmpty();
  }

  // ---------- registros anteriores ----------

  @Test
  void los_registros_anteriores_incompletos_siguen_consultables_con_indicador() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long id = registroAnteriorIncompleto("RECIBIDA");

    JsonNode d = detalle(sesion, id);
    assertThat(d.get("id").asLong()).isEqualTo(id);
    assertThat(d.get("camposMinimosFaltantes").toString())
        .contains("asunto", "fechaRecepcion", "remitente");
    mvc.perform(get("/api/correspondencia").session(sesion).param("tamano", "100"))
        .andExpect(status().isOk());

    // Puede completarse por partes mediante correcciones.
    corregir(sesion, id, d.get("version").asLong(), "Completar asunto", Map.of("asunto", "Ahora"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.camposMinimosFaltantes.length()").value(2));
  }

  // ---------- corrección ----------

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void la_correccion_guarda_valor_anterior_nuevo_motivo_actor_y_fecha(Perfil perfil)
      throws Exception {
    MockHttpSession sesion = sesionDe(perfil);
    long id = registrar(sesion, oficioMinimo("RECIBIDA", "Asunto con error"));
    long version = detalle(sesion, id).get("version").asLong();

    Map<String, Object> cambios = new HashMap<>();
    cambios.put("asunto", "Asunto corregido");
    cambios.put("referenciaExterna", "CITE ficticio 7/2026");
    cambios.put("remitente", "Unidad ficticia de origen"); // igual al actual: se ignora
    JsonNode d =
        leer(
            corregir(sesion, id, version, "Error de transcripción", cambios)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.asunto").value("Asunto corregido"))
                .andExpect(jsonPath("$.referenciaExterna").value("CITE ficticio 7/2026"))
                .andExpect(jsonPath("$.version").value(version + 1)));

    JsonNode correccion = d.get("historial").get(1);
    assertThat(correccion.get("tipo").asString()).isEqualTo("CORRECCION");
    assertThat(correccion.get("descripcion").asString()).isEqualTo("Error de transcripción");
    assertThat(correccion.get("registradoPor").get("nombreCompleto").asString()).isNotBlank();
    assertThat(java.time.Instant.parse(correccion.get("registradoEn").asString()))
        .isCloseTo(
            reloj.instant(),
            org.assertj.core.api.Assertions.within(1, java.time.temporal.ChronoUnit.MILLIS));
    assertThat(correccion.get("cambios")).hasSize(2);
    assertThat(correccion.get("cambios").toString())
        .contains("\"campo\":\"asunto\"")
        .contains("\"valorAnterior\":\"Asunto con error\"")
        .contains("\"valorNuevo\":\"Asunto corregido\"")
        .contains("\"campo\":\"referenciaExterna\"");

    assertThat(
            jdbc.queryForList(
                "SELECT campo, valor_anterior, valor_nuevo, motivo FROM correspondencia_correccion"
                    + " WHERE correspondencia_id = ? ORDER BY campo",
                id))
        .hasSize(2)
        .allSatisfy(fila -> assertThat(fila.get("motivo")).isEqualTo("Error de transcripción"));
    assertThat(auditoriaDeCorrespondencia("CORRESPONDENCIA_CORREGIDA", id)).hasSize(1);
    // La bitácora indica los campos, no los valores.
    assertThat(bitacoraCompleta()).contains("referenciaExterna").doesNotContain("Asunto corregido");
  }

  @Test
  void la_correccion_rechaza_datos_invalidos_y_cambios_concurrentes() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, oficioMinimo("EMITIDA", "Original"));
    long version = detalle(sesion, id).get("version").asLong();

    corregir(sesion, id, version, " ", Map.of("asunto", "x"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    corregir(sesion, id, version, "Motivo", Map.of("tipo", "RECIBIDA"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CORRECCION_INVALIDA"));
    corregir(sesion, id, version, "Motivo", Map.of("fechaDocumento", "32/13/2026"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CORRECCION_INVALIDA"));
    corregir(sesion, id, version, "Motivo", Map.of("asunto", "a".repeat(501)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CORRECCION_INVALIDA"));
    corregir(sesion, id, version, "Motivo", Map.of("asunto", "Original"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("SIN_CAMBIOS"));
    corregir(sesion, id, version, "Motivo", Map.of("fechaRecepcion", "2026-12-01"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_NO_CORRESPONDE"));
    // No se puede vaciar un campo mínimo que tenía valor.
    Map<String, Object> vaciar = new HashMap<>();
    vaciar.put("destinatario", null);
    corregir(sesion, id, version, "Motivo", vaciar)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CAMPO_MINIMO_REQUERIDO"))
        .andExpect(jsonPath("$.detalles[0]").value("destinatario"));
    // Un campo opcional se corrige normalmente.
    corregir(sesion, id, version, "Agregar resumen", Map.of("resumen", "Resumen ficticio"))
        .andExpect(status().isOk());
    // La versión anterior ya no es válida: no se sobrescribe otro cambio.
    corregir(sesion, id, version, "Motivo", Map.of("asunto", "Otro"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("VERSION_DESACTUALIZADA"));
    corregir(sesion, 987_654, 0, "Motivo", Map.of("asunto", "x")).andExpect(status().isNotFound());

    assertThat(detalle(sesion, id).get("asunto").asString()).isEqualTo("Original");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM correspondencia_correccion WHERE correspondencia_id = ?",
                Long.class,
                id))
        .isOne();
  }

  @Test
  void la_correccion_requiere_su_permiso_por_url_y_por_metodo() throws Exception {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil)).contains(Permiso.CORREGIR_CORRESPONDENCIA);
    }
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion, oficioMinimo("RECIBIDA", "Permisos"));

    var soloRegistro =
        user("solo-registro")
            .authorities(
                new SimpleGrantedAuthority(Permiso.CONSULTAR_CORRESPONDENCIA.autoridad()),
                new SimpleGrantedAuthority(Permiso.REGISTRAR_CORRESPONDENCIA.autoridad()));
    mvc.perform(
            post("/api/correspondencia/" + id + "/correcciones")
                .with(soloRegistro)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    cuerpo(Map.of("version", 0, "motivo", "x", "cambios", Map.of("asunto", "y")))))
        .andExpect(status().isForbidden());

    UsuarioAutenticado actor =
        comoUsuarioCon(Permiso.CONSULTAR_CORRESPONDENCIA, Permiso.REGISTRAR_CORRESPONDENCIA);
    assertThatThrownBy(() ->
            servicio.corregir(
                id, new SolicitudCorreccion(0L, "x", Map.of("asunto", "y")), actor, "127.0.0.1"))
        .isInstanceOf(AccessDeniedException.class);
  }

  // ---------- anulación ----------

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void ningun_perfil_puede_anular_porque_la_matriz_no_lo_autoriza(Perfil perfil) throws Exception {
    assertThat(MatrizPermisos.permisosDe(perfil)).doesNotContain(Permiso.ANULAR_CORRESPONDENCIA);
    MockHttpSession sesion = sesionDe(perfil);
    long id = registrar(sesion, oficioMinimo("RECIBIDA", "No anulable"));

    enviar(
            sesion,
            "/api/correspondencia/" + id + "/anulacion",
            Map.of("version", 0, "motivo", "Duplicado"))
        .andExpect(status().isForbidden());
    JsonNode d = detalle(sesion, id);
    assertThat(d.get("anulacion").isNull() || !d.has("anulacion")).isTrue();
    assertThat(auditoriaDe("ACCESO_DENEGADO", d.get("creadoPor").get("id").asLong())).isNotEmpty();
  }

  @Test
  void con_permiso_explicito_la_anulacion_conserva_el_registro_y_su_evidencia() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    String asunto = nombreUnico("Duplicado ficticio");
    Map<String, Object> datos = oficioMinimo("RECIBIDA", asunto);
    datos.put("fechaSeguimiento", hoy().minusDays(1).toString());
    long id = registrar(sesion, datos);
    mvc.perform(
            multipart("/api/correspondencia/" + id + "/adjuntos")
                .file(
                    new MockMultipartFile(
                        "archivo", "oficio.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(sesion)
                .with(csrf()))
        .andExpect(status().isCreated());
    long version = detalle(sesion, id).get("version").asLong();

    UsuarioAutenticado actor = comoUsuarioCon(Permiso.ANULAR_CORRESPONDENCIA);
    assertThatThrownBy(
            () -> servicio.anular(id, new SolicitudAnulacion(version, " "), actor, "127.0.0.1"))
        .hasMessageContaining("motivo");
    Detalle anulado =
        servicio.anular(
            id, new SolicitudAnulacion(version, "Registro duplicado"), actor, "127.0.0.1");
    SecurityContextHolder.clearContext();

    assertThat(anulado.anulacion()).isNotNull();
    assertThat(anulado.anulacion().motivo()).isEqualTo("Registro duplicado");
    assertThat(anulado.anulacion().anuladaPor().id()).isEqualTo(actor.id());
    assertThat(anulado.alertaSeguimiento()).isFalse();
    // Se conservan los datos, el adjunto y el historial.
    assertThat(anulado.asunto()).isEqualTo(asunto);
    assertThat(anulado.adjuntos()).hasSize(1);
    assertThat(anulado.historial().getLast().tipo()).isEqualTo("ANULACION");
    assertThat(anulado.historial().getLast().descripcion()).isEqualTo("Registro duplicado");
    assertThat(auditoriaDeCorrespondencia("CORRESPONDENCIA_ANULADA", id)).hasSize(1);

    // Sigue consultable y visible en la búsqueda, pero fuera de la bandeja de avisos.
    mvc.perform(get("/api/correspondencia/" + id).session(sesion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.anulacion.motivo").value("Registro duplicado"));
    mvc.perform(
            get("/api/correspondencia")
                .session(sesion)
                .param("texto", asunto)
                .param("tamano", "100"))
        .andExpect(jsonPath("$.elementos[0].anulada").value(true))
        .andExpect(jsonPath("$.elementos[0].alertaSeguimiento").value(false));
    String alertas =
        mvc.perform(get("/api/correspondencia/alertas").session(sesion))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(json.readTree(alertas).valueStream().map(n -> n.get("id").asLong()))
        .doesNotContain(id);

    // No admite más cambios ni se revierte.
    enviar(sesion, "/api/correspondencia/" + id + "/actuaciones", Map.of("descripcion", "x"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CORRESPONDENCIA_ANULADA"));
    corregir(sesion, id, anulado.version(), "x", Map.of("asunto", "y"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("CORRESPONDENCIA_ANULADA"));
    mvc.perform(
            put("/api/correspondencia/" + id + "/seguimiento")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("fechaSeguimiento", "2027-01-01"))))
        .andExpect(status().isConflict());
    mvc.perform(
            multipart("/api/correspondencia/" + id + "/adjuntos")
                .file(
                    new MockMultipartFile(
                        "archivo", "otro.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(sesion)
                .with(csrf()))
        .andExpect(status().isConflict());
    UsuarioAutenticado otro = comoUsuarioCon(Permiso.ANULAR_CORRESPONDENCIA);
    assertThatThrownBy(() ->
            servicio.anular(
                id, new SolicitudAnulacion(anulado.version(), "Otra vez"), otro, "127.0.0.1"))
        .hasMessageContaining("anulado");
    SecurityContextHolder.clearContext();

    // Ni siquiera con autorización de cambio la base de datos permite revertirla o borrarla.
    assertThatThrownBy(() ->
            new TransactionTemplate(transacciones)
                .executeWithoutResult(estado -> {
                  jdbc.queryForObject(
                      "SELECT set_config('ficct.cambio_autorizado', ?, true)",
                      String.class,
                      String.valueOf(id));
                  jdbc.update(
                      "UPDATE correspondencia SET anulada_en = NULL, anulada_por_id = NULL,"
                          + " motivo_anulacion = NULL WHERE id = ?",
                      id);
                }))
        .rootCause()
        .hasMessageContaining("no se modifica ni se revierte");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM correspondencia WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("no se elimina");
    assertThatThrownBy(() -> jdbc.execute("TRUNCATE correspondencia_correccion"))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  // ---------- indicadores derivados y bandeja de avisos ----------

  @Test
  void no_hay_estado_manual_solo_indicadores_derivados() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    Map<String, Object> datos = oficioMinimo("EMITIDA", "Indicadores");
    datos.put("fechaSeguimiento", hoy().toString());
    long id = registrar(sesion, datos);

    mvc.perform(get("/api/correspondencia/" + id).session(sesion))
        .andExpect(jsonPath("$.estado").doesNotExist())
        .andExpect(jsonPath("$.alertaSeguimiento").value(true))
        .andExpect(jsonPath("$.respuestaRegistradaEn").doesNotExist());
    // Un "estado" enviado al registrar no se guarda ni se devuelve.
    Map<String, Object> conEstado = oficioMinimo("EMITIDA", "Con estado");
    conEstado.put("estado", "CERRADO");
    long otro = registrar(sesion, conEstado);
    assertThat(detalle(sesion, otro).has("estado")).isFalse();

    enviar(
            sesion,
            "/api/correspondencia/" + id + "/respuestas",
            Map.of("origenExterno", "Unidad ficticia"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.alertaSeguimiento").value(false))
        .andExpect(jsonPath("$.respuestaRegistradaEn").exists());
  }

  @Test
  void la_bandeja_identifica_al_responsable_y_filtra_sus_avisos() throws Exception {
    String nombreResponsable = nombreUnico("responsable");
    long responsableId = crearUsuario(nombreResponsable, Perfil.SECRETARIA);
    MockHttpSession sesionResponsable = iniciarSesion(nombreResponsable);
    MockHttpSession otra = sesionDe(Perfil.COORDINACION);

    Map<String, Object> asignado = oficioMinimo("RECIBIDA", "Asignado");
    asignado.put("fechaSeguimiento", hoy().toString());
    long conResponsable = registrar(otra, asignado);
    Map<String, Object> compartido = oficioMinimo("RECIBIDA", "Compartido");
    compartido.put("fechaSeguimiento", hoy().toString());
    long sinResponsable = registrar(otra, compartido);

    // Sin autorización, ni siquiera la base de datos permite asignar responsable.
    assertThatThrownBy(() ->
            jdbc.update(
                "UPDATE correspondencia SET responsable_id = ? WHERE id = ?",
                responsableId,
                conResponsable))
        .rootCause()
        .hasMessageContaining("solo cambian");
    asignarResponsable(conResponsable, responsableId);

    // Bandeja compartida: cualquier usuario autorizado ve ambos avisos; el asignado identifica
    // a su responsable.
    JsonNode todos = leer(mvc.perform(get("/api/correspondencia/alertas").session(otra)));
    List<Long> ids = todos.valueStream().map(n -> n.get("id").asLong()).toList();
    assertThat(ids).contains(conResponsable, sinResponsable);
    JsonNode aviso =
        todos.valueStream().filter(n -> n.get("id").asLong() == conResponsable).findFirst().get();
    assertThat(aviso.get("responsable").get("id").asLong()).isEqualTo(responsableId);

    JsonNode mios =
        leer(
            mvc.perform(
                get("/api/correspondencia/alertas")
                    .session(sesionResponsable)
                    .param("asignadosAMi", "true")));
    assertThat(mios.valueStream().map(n -> n.get("id").asLong()).toList())
        .contains(conResponsable)
        .doesNotContain(sinResponsable);
  }

  @Test
  void la_bandeja_y_las_operaciones_nuevas_rechazan_accesos_no_autorizados() throws Exception {
    mvc.perform(get("/api/correspondencia/alertas")).andExpect(status().isUnauthorized());
    var sinPermiso =
        user("sin-permiso")
            .authorities(new SimpleGrantedAuthority(Permiso.CONSULTAR_SESION_PROPIA.autoridad()));
    mvc.perform(get("/api/correspondencia/alertas").with(sinPermiso))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/correspondencia/1/correcciones")
                .with(sinPermiso)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("version", 0, "motivo", "x", "cambios", Map.of()))))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/correspondencia/1/anulacion")
                .with(sinPermiso)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("version", 0, "motivo", "x"))))
        .andExpect(status().isForbidden());

    comoUsuarioCon(Permiso.CONSULTAR_SESION_PROPIA);
    assertThatThrownBy(() -> servicio.alertas(null)).isInstanceOf(AccessDeniedException.class);
  }
}
