package bo.edu.uagrm.ficct.api;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.ocr.MotorOcr;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.FalloOcr;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 3, FEAT-SOL-001 v0.3 (RF-09 a RF-12; CU-09, CU-11, CU-13; DEC-F-020): temporadas de
 * recepción, su lista de solicitudes y la lectura de documentos para llenar el formulario. Motor
 * OCR simulado y datos ficticios.
 */
@TestPropertySource(
    properties = {
      "ficct.ocr.habilitado=true",
      "ficct.ocr.token-servicio=token-ficticio-de-pruebas-0001"
    })
class TemporadasTests extends PruebaIntegracionApi {

  private static final String CASO = "CASO_ESPECIAL_ACADEMICO";

  @TestConfiguration(proxyBeanMethods = false)
  static class Motor {
    @Bean
    @Primary
    MotorOcrSimulado motorOcrSimulado() {
      return new MotorOcrSimulado();
    }
  }

  @Autowired MotorOcrSimulado motor;

  @AfterEach
  void limpiar() {
    motor.reiniciar();
  }

  private LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), ZoneId.of("America/La_Paz"));
  }

  private ResultActions enviar(MockHttpSession sesion, String ruta, Map<String, ?> datos)
      throws Exception {
    if (ruta.equals("/api/temporadas") || ruta.endsWith("/fechas")) {
      return enviar(sesion, ruta, datos, null, null);
    }
    return mvc.perform(
        post(ruta)
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  /** Datos en multipart, con el documento que autoriza las fechas si se indica. */
  private ResultActions enviar(
      MockHttpSession sesion, String ruta, Map<String, ?> datos, String nombre, byte[] contenido)
      throws Exception {
    var peticion =
        multipart(ruta)
            .file(
                new MockMultipartFile(
                    "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes(UTF_8)));
    if (contenido != null) {
      peticion.file(new MockMultipartFile("documento", nombre, "application/pdf", contenido));
    }
    return mvc.perform(peticion.session(sesion).with(csrf()));
  }

  private JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  private static String periodo() {
    return nombreUnico("T");
  }

  private static Map<String, Object> temporada(
      String tipo, String periodo, LocalDate desde, LocalDate hasta) {
    Map<String, Object> datos = new HashMap<>();
    datos.put("tipoTramite", tipo);
    datos.put("periodo", periodo);
    datos.put("desde", desde.toString());
    datos.put("hasta", hasta.toString());
    return datos;
  }

  private static Map<String, Object> fechas(String clase, LocalDate desde, LocalDate hasta) {
    Map<String, Object> datos = new HashMap<>();
    datos.put("clase", clase);
    datos.put("desde", desde == null ? null : desde.toString());
    datos.put("hasta", hasta.toString());
    return datos;
  }

  private long crear(String tipo, String periodo, LocalDate desde, LocalDate hasta)
      throws Exception {
    return leer(enviar(
                sesionDe(Perfil.COORDINACION),
                "/api/temporadas",
                temporada(tipo, periodo, desde, hasta))
            .andExpect(status().isCreated()))
        .get("temporada")
        .get("id")
        .asLong();
  }

  private Map<String, Object> solicitud(String tipo, String nombre, String periodo, Number ppa) {
    Map<String, Object> datos = SolicitudesTests.solicitud(tipo, nombre);
    datos.put("periodo", periodo);
    datos.put("fechaRecepcion", hoy().toString());
    datos.put("ppa", ppa);
    return datos;
  }

  private JsonNode registrar(Map<String, ?> datos) throws Exception {
    return leer(
        enviar(sesionDe(Perfil.SECRETARIA), "/api/solicitudes", datos)
            .andExpect(status().isCreated()));
  }

  // ---------- temporadas ----------

  @Test
  void director_y_coordinacion_crean_temporadas_una_por_tramite_y_periodo() throws Exception {
    Map<String, Object> datos = temporada(CASO, periodo(), hoy().minusDays(1), hoy().plusDays(5));
    enviar(sesionDe(Perfil.SECRETARIA), "/api/temporadas", datos).andExpect(status().isForbidden());

    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    Map<String, Object> alReves = new HashMap<>(datos);
    alReves.put("hasta", hoy().minusDays(2).toString());
    enviar(coordinacion, "/api/temporadas", alReves)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHAS_NO_VALIDAS"));

    long id =
        leer(enviar(coordinacion, "/api/temporadas", datos)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.temporada.estado").value("ABIERTA"))
                .andExpect(jsonPath("$.temporada.solicitudes.total").value(0))
                .andExpect(jsonPath("$.fechas[0].clase").value("APERTURA")))
            .get("temporada")
            .get("id")
            .asLong();
    assertThat(auditoriaDeEntidad("TEMPORADA_CREADA", "temporada_tramite", id)).hasSize(1);
    enviar(sesionDe(Perfil.DIRECTOR), "/api/temporadas", datos)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TEMPORADA_YA_EXISTE"));

    // Las tres personas la ven; el filtro por estado usa el día de hoy.
    mvc.perform(
            get("/api/temporadas")
                .param("tipoTramite", CASO)
                .param("estado", "ABIERTA")
                .param("tamano", "100")
                .session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")].estado").value("ABIERTA"));
  }

  @Test
  void solo_se_recibe_con_la_temporada_abierta_y_ampliarla_permite_recibir_mas() throws Exception {
    String periodo = periodo();
    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    Map<String, Object> s = solicitud("TRASPASO", "Estudiante ficticio", periodo, 70);
    enviar(secretaria, "/api/solicitudes", s)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("SIN_TEMPORADA"));

    long id = crear("TRASPASO", periodo, hoy().minusDays(10), hoy().minusDays(1));
    s.put("fechaRecepcion", hoy().minusDays(2).toString());
    enviar(secretaria, "/api/solicitudes", s)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("TEMPORADA_CERRADA"));

    String ruta = "/api/temporadas/" + id + "/fechas";
    enviar(secretaria, ruta, fechas("AMPLIACION", null, hoy())).andExpect(status().isForbidden());
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    enviar(coordinacion, ruta, fechas("AMPLIACION", null, hoy().minusDays(1)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("AMPLIACION_NO_VALIDA"));
    enviar(coordinacion, ruta, fechas("APERTURA", hoy(), hoy()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CLASE_NO_VALIDA"));
    enviar(coordinacion, ruta, fechas("AMPLIACION", null, hoy()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.temporada.estado").value("ABIERTA"))
        .andExpect(jsonPath("$.temporada.desde").value(hoy().minusDays(10).toString()))
        .andExpect(jsonPath("$.fechas.length()").value(2));

    s.put("fechaRecepcion", hoy().minusDays(11).toString());
    enviar(secretaria, "/api/solicitudes", s)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_FUERA_DE_TEMPORADA"));
    s.put("fechaRecepcion", hoy().toString());
    enviar(secretaria, "/api/solicitudes", s)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.temporadaId").value(id))
        .andExpect(jsonPath("$.recepcion.fueraDeFecha").value(false));

    // Corregir las fechas puede dejarla para más adelante.
    enviar(coordinacion, ruta, fechas("CORRECCION", hoy().plusDays(1), hoy().plusDays(3)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.temporada.estado").value("PROXIMA"));
  }

  @Test
  void el_documento_que_autoriza_las_fechas_es_opcional_y_se_descarga() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    Map<String, Object> datos = temporada("TRASPASO", periodo(), hoy(), hoy().plusDays(1));
    enviar(coordinacion, "/api/temporadas", datos, "resolucion.pdf", ArchivosDePrueba.ejecutable())
        .andExpect(status().is4xxClientError());

    // El archivo rechazado no dejó la temporada creada; sin documento también se crea.
    JsonNode creada =
        leer(
            enviar(coordinacion, "/api/temporadas", datos)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fechas[0].archivo").isEmpty()));
    long id = creada.get("temporada").get("id").asLong();
    byte[] pdf = ArchivosDePrueba.pdf();
    JsonNode ampliada =
        leer(
            enviar(
                    coordinacion,
                    "/api/temporadas/" + id + "/fechas",
                    fechas("AMPLIACION", null, hoy().plusDays(9)),
                    "resolucion.pdf",
                    pdf)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fechas[0].archivo.nombre").value("resolucion.pdf"))
                .andExpect(jsonPath("$.fechas[1].archivo").isEmpty()));
    long documento = ampliada.get("fechas").get(0).get("archivo").get("id").asLong();

    mvc.perform(
            get("/api/temporadas/" + id + "/documentos/" + documento)
                .session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(content().bytes(pdf));
    long otra = crear(CASO, periodo(), hoy(), hoy());
    mvc.perform(get("/api/temporadas/" + otra + "/documentos/" + documento).session(coordinacion))
        .andExpect(status().isNotFound());
  }

  // ---------- lista y revisión ----------

  @Test
  void la_lista_ordena_por_ppa_filtra_por_requisitos_y_no_decide() throws Exception {
    String periodo = periodo();
    long id = crear(CASO, periodo, hoy(), hoy());
    crear("TRASPASO", periodo, hoy(), hoy());
    Map<String, Object> conMaterias = solicitud(CASO, "Medio", periodo, 65.5);
    conMaterias.put(
        "materias",
        List.of(
            Map.of("materia", "MAT-1", "grupo", "SA"), Map.of("materia", "MAT-2", "grupo", "SB")));
    JsonNode medio = registrar(conMaterias);
    JsonNode sinPpa = registrar(solicitud(CASO, "Sin PPA", periodo, null));
    JsonNode alto = registrar(solicitud(CASO, "Alto", periodo, 80));
    JsonNode anulada = registrar(solicitud(CASO, "Anulada", periodo, 99));
    registrar(solicitud("TRASPASO", "Otro trámite", periodo, 90));
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    enviar(
            director,
            "/api/solicitudes/" + anulada.get("id").asLong() + "/anulacion",
            Map.of("version", 1, "motivo", "Ficticio"))
        .andExpect(status().isOk());

    String ruta = "/api/temporadas/" + id + "/solicitudes";
    mvc.perform(get(ruta).session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(3))
        .andExpect(jsonPath("$.elementos[0].solicitudId").value(alto.get("id").asLong()))
        .andExpect(jsonPath("$.elementos[0].situacion").value("RECIBIDA"))
        .andExpect(jsonPath("$.elementos[1].solicitudId").value(medio.get("id").asLong()))
        .andExpect(
            jsonPath("$.elementos[1].materias[*].grupo").value(containsInAnyOrder("SA", "SB")))
        .andExpect(jsonPath("$.elementos[2].solicitudId").value(sinPpa.get("id").asLong()));
    mvc.perform(get(ruta).param("orden", "PPA_ASCENDENTE").session(director))
        .andExpect(jsonPath("$.elementos[0].solicitudId").value(medio.get("id").asLong()))
        .andExpect(jsonPath("$.elementos[2].solicitudId").value(sinPpa.get("id").asLong()));
    mvc.perform(get(ruta).param("texto", "mat-2").session(director))
        .andExpect(jsonPath("$.total").value(1));
    mvc.perform(get(ruta).param("situacion", "ANULADA").session(director))
        .andExpect(jsonPath("$.total").value(1));

    // «Completos» exige todos los requisitos verificados y ninguno faltante.
    mvc.perform(get(ruta).param("requisitos", "COMPLETOS").session(director))
        .andExpect(jsonPath("$.total").value(0));
    List<Map<String, Object>> cumple =
        alto.get("requisitos").get("requisitos").values().stream()
            .map(r ->
                Map.<String, Object>of("requisitoId", r.get("id").asLong(), "situacion", "CUMPLE"))
            .toList();
    enviar(
            director,
            "/api/solicitudes/" + alto.get("id").asLong() + "/requisitos",
            Map.of("requisitos", cumple))
        .andExpect(status().isCreated());
    mvc.perform(get(ruta).param("requisitos", "COMPLETOS").session(director))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].solicitudId").value(alto.get("id").asLong()));
    mvc.perform(get(ruta).param("requisitos", "INCOMPLETOS").session(director))
        .andExpect(jsonPath("$.total").value(2));

    // Todas pasan juntas a revisión; la anulada no cambia.
    enviar(sesionDe(Perfil.SECRETARIA), "/api/temporadas/" + id + "/revision", Map.of())
        .andExpect(status().isForbidden());
    enviar(sesionDe(Perfil.COORDINACION), "/api/temporadas/" + id + "/revision", Map.of())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.temporada.solicitudes.total").value(3))
        .andExpect(jsonPath("$.temporada.solicitudes.recibidas").value(0))
        .andExpect(jsonPath("$.temporada.solicitudes.enRevision").value(3));
    enviar(director, "/api/temporadas/" + id + "/revision", Map.of())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("SIN_RECIBIDAS"));
    mvc.perform(get("/api/temporadas/987654321").session(director))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("TEMPORADA_NO_ENCONTRADA"));
  }

  // ---------- lectura de documentos ----------

  private ResultActions leerDocumento(Perfil perfil, String nombre, byte[] contenido)
      throws Exception {
    return mvc.perform(
        multipart("/api/solicitudes/lectura")
            .file(new MockMultipartFile("archivo", nombre, "application/pdf", contenido))
            .session(sesionDe(perfil))
            .with(csrf()));
  }

  @Test
  void leer_un_documento_sugiere_datos_sin_guardar_nada() throws Exception {
    String estudiante = "PERSONA FICTICIA LECTURA";
    motor.comportarse(copia ->
        new MotorOcr.Resultado(
            "motor-simulado",
            1,
            "Director de Carrera\nsolicito la inscripción\nUniv: "
                + estudiante
                + "\nReg: 200000001\nCI: 1234567",
            List.of()));
    long solicitudes = contar("solicitud");
    long adjuntos = contar("solicitud_adjunto");
    leerDocumento(Perfil.SECRETARIA, "carta.pdf", ArchivosDePrueba.pdf())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.documento").value("CARTA"))
        .andExpect(jsonPath("$.estudianteNombre").value(estudiante))
        .andExpect(jsonPath("$.estudianteRegistro").value("200000001"));
    assertThat(contar("solicitud")).isEqualTo(solicitudes);
    assertThat(contar("solicitud_adjunto")).isEqualTo(adjuntos);
    // La copia temporal se borra y la bitácora no guarda lo leído.
    assertThat(motor.recibidos).hasSize(1);
    assertThat(motor.recibidos.getFirst().ruta()).doesNotExist();
    assertThat(bitacoraCompleta()).doesNotContain(estudiante, "200000001", "1234567");
  }

  @Test
  void la_lectura_rechaza_archivos_no_validos_y_avisa_si_el_ocr_falla() throws Exception {
    leerDocumento(Perfil.SECRETARIA, "falso.pdf", ArchivosDePrueba.ejecutable())
        .andExpect(status().is4xxClientError());
    assertThat(motor.recibidos).isEmpty();
    motor.comportarse(copia -> {
      throw new FalloOcr("MOTOR_NO_DISPONIBLE", "El servicio OCR no está disponible.");
    });
    leerDocumento(Perfil.COORDINACION, "carta.pdf", ArchivosDePrueba.pdf())
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.codigo").value("MOTOR_NO_DISPONIBLE"));
  }

  private long contar(String tabla) {
    return jdbc.queryForObject("SELECT count(*) FROM " + tabla, Long.class);
  }
}
