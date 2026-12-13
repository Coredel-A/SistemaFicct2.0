package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.Filtro;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaService;
import bo.edu.uagrm.ficct.api.ocr.EjecutorOcr;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.FalloOcr;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudProcesamiento;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudValidacion;
import bo.edu.uagrm.ficct.api.ocr.ProcesamientoOcrService;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 6, FEAT-DOC-001 (RF-25, RF-26, RF-27; CU-24–CU-26; RNF-09, RNF-10; CA-03): OCR sobre
 * una copia de trabajo, estados y errores, revisión humana, búsqueda solo de texto validado y
 * autorización en el backend. Motor simulado y datos ficticios.
 */
@TestPropertySource(
    properties = {
      "ficct.ocr.habilitado=true",
      "ficct.ocr.token-servicio=token-ficticio-de-pruebas-0001"
    })
class OcrTests extends PruebaIntegracionApi {

  @TestConfiguration(proxyBeanMethods = false)
  static class Motor {
    @Bean
    @Primary
    MotorOcrSimulado motorOcrSimulado() {
      return new MotorOcrSimulado();
    }
  }

  @Autowired MotorOcrSimulado motor;
  @Autowired ProcesamientoOcrService servicio;
  @Autowired CorrespondenciaService correspondencia;
  @Autowired EjecutorOcr ejecutor;

  @AfterEach
  void limpiar() {
    motor.reiniciar();
    SecurityContextHolder.clearContext();
  }

  // ---------------------------------------------------------------- utilidades

  private long registrarOficio(MockHttpSession sesion, String asunto) throws Exception {
    String cuerpo =
        mvc.perform(
                post("/api/correspondencia")
                    .session(sesion)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(cuerpo(oficioMinimo("RECIBIDA", asunto))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(cuerpo).get("id").asLong();
  }

  private long adjuntar(MockHttpSession sesion, long oficio, String nombre, byte[] contenido)
      throws Exception {
    String cuerpo =
        mvc.perform(
                multipart("/api/correspondencia/" + oficio + "/adjuntos")
                    .file(
                        new MockMultipartFile(
                            "archivo", nombre, "application/octet-stream", contenido))
                    .session(sesion)
                    .with(csrf()))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(cuerpo).get("id").asLong();
  }

  private String pedirOcr(MockHttpSession sesion, long oficio, long adjunto, int estadoEsperado)
      throws Exception {
    return mvc.perform(
            post("/api/ocr/procesamientos")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("correspondenciaId", oficio, "adjuntoId", adjunto))))
        .andExpect(status().is(estadoEsperado))
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  private long procesar(MockHttpSession sesion, long oficio, long adjunto) throws Exception {
    String cuerpo = pedirOcr(sesion, oficio, adjunto, 202);
    JsonNode resumen = json.readTree(cuerpo);
    assertThat(resumen.get("estado").asString()).isIn("PENDIENTE", "EN_PROCESO", "EXTRAIDO");
    return resumen.get("id").asLong();
  }

  private JsonNode detalle(MockHttpSession sesion, long id) throws Exception {
    return json.readTree(
        mvc.perform(get("/api/ocr/procesamientos/" + id).session(sesion))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  /** Espera a que el trabajo en segundo plano termine (EXTRAIDO o FALLIDO). */
  private JsonNode esperarFin(MockHttpSession sesion, long id) throws Exception {
    for (int i = 0; i < 200; i++) {
      JsonNode actual = detalle(sesion, id);
      String estado = actual.get("resumen").get("estado").asString();
      if (!estado.equals("PENDIENTE") && !estado.equals("EN_PROCESO")) {
        return actual;
      }
      Thread.sleep(50);
    }
    throw new AssertionError("El procesamiento " + id + " no terminó a tiempo");
  }

  private String corregir(MockHttpSession sesion, long id, int base, String texto, int esperado)
      throws Exception {
    return mvc.perform(
            post("/api/ocr/procesamientos/" + id + "/correcciones")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("versionBase", base, "texto", texto))))
        .andExpect(status().is(esperado))
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  private String validar(MockHttpSession sesion, long id, int version, int esperado)
      throws Exception {
    return mvc.perform(
            post("/api/ocr/procesamientos/" + id + "/validacion")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("version", version))))
        .andExpect(status().is(esperado))
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  private JsonNode buscar(MockHttpSession sesion, String texto) throws Exception {
    return json.readTree(
        mvc.perform(get("/api/correspondencia").param("texto", texto).session(sesion))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  private static String sha256(byte[] datos) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
  }

  // ---------------------------------------------------------------- original y asociación

  @Test
  void el_ocr_trabaja_sobre_una_copia_y_el_original_queda_intacto() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long oficio = registrarOficio(sesion, "Oficio con escaneo");
    byte[] original = ArchivosDePrueba.png();
    long adjunto = adjuntar(sesion, oficio, "escaneo-ficticio.png", original);
    Map<String, Object> filaAntes =
        jdbc.queryForMap("SELECT * FROM correspondencia_adjunto WHERE id = ?", adjunto);

    long id = procesar(sesion, oficio, adjunto);
    JsonNode resultado = esperarFin(sesion, id);

    // El motor recibió una copia temporal, fuera del almacenamiento, con el mismo contenido.
    assertThat(motor.recibidos).hasSize(1);
    MotorOcrSimulado.Recibido recibido = motor.recibidos.getFirst();
    assertThat(
            recibido
                .ruta()
                .toAbsolutePath()
                .normalize()
                .startsWith(ALMACENAMIENTO.toAbsolutePath().normalize()))
        .as("la copia de trabajo no está en el almacenamiento de originales")
        .isFalse();
    assertThat(recibido.contenido()).isEqualTo(original);
    assertThat(Files.exists(recibido.ruta())).as("la copia temporal se borra").isFalse();

    // El motor alteró su copia; el original almacenado y sus metadatos no cambian.
    String clave = (String) filaAntes.get("clave_almacenamiento");
    assertThat(Files.readAllBytes(ALMACENAMIENTO.resolve(clave))).isEqualTo(original);
    assertThat(sha256(Files.readAllBytes(ALMACENAMIENTO.resolve(clave))))
        .isEqualTo(filaAntes.get("sha256"));
    assertThat(jdbc.queryForMap("SELECT * FROM correspondencia_adjunto WHERE id = ?", adjunto))
        .isEqualTo(filaAntes);
    byte[] descargado =
        mvc.perform(
                get("/api/correspondencia/" + oficio + "/adjuntos/" + adjunto + "/contenido")
                    .session(sesion))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    assertThat(descargado).isEqualTo(original);

    // Texto guardado aparte, asociado al adjunto y al oficio correctos, como versión 1 del motor.
    assertThat(resultado.get("resumen").get("estado").asString()).isEqualTo("EXTRAIDO");
    assertThat(resultado.get("resumen").get("adjuntoId").asLong()).isEqualTo(adjunto);
    assertThat(resultado.get("resumen").get("correspondenciaId").asLong()).isEqualTo(oficio);
    assertThat(resultado.get("texto").asString()).isEqualTo(MotorOcrSimulado.TEXTO_PREDETERMINADO);
    assertThat(resultado.get("versionActual").asInt()).isEqualTo(1);
    assertThat(resultado.get("versiones").get(0).get("origen").asString()).isEqualTo("MOTOR");
    assertThat(resultado.get("versiones").get(0).get("registradoPor").isNull()).isTrue();
    assertThat(resultado.get("motor").asString()).isEqualTo("motor-simulado 1.0");
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM ocr_texto t JOIN ocr_procesamiento p ON p.id = t.procesamiento_id
                WHERE p.id = ? AND p.adjunto_id = ? AND p.correspondencia_id = ?
                """,
                Integer.class,
                id,
                adjunto,
                oficio))
        .isEqualTo(1);

    // Segmentos: primero los de menor confianza (sin confianza informada al principio), sin umbral.
    JsonNode segmentos = resultado.get("segmentosMenorConfianza");
    assertThat(segmentos.get(0).get("confianza").isNull()).isTrue();
    assertThat(segmentos.get(1).get("confianza").decimalValue()).isEqualByComparingTo("42.25");
    assertThat(segmentos.get(2).get("confianza").decimalValue()).isEqualByComparingTo("91.50");
    assertThat(resultado.get("totalSegmentos").asInt()).isEqualTo(3);

    // Auditoría sin texto del documento.
    assertThat(auditoriaDeEntidad("OCR_SOLICITADO", "ocr_procesamiento", id)).hasSize(1);
    List<Map<String, Object>> completado =
        auditoriaDeEntidad("OCR_COMPLETADO", "ocr_procesamiento", id);
    assertThat(completado).hasSize(1);
    assertThat(completado.getFirst().get("actor_id")).isNull();
    assertThat(bitacoraCompleta()).doesNotContain("pendientexyz");
  }

  @Test
  void la_base_de_datos_impide_modificar_el_texto_extraido() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long oficio = registrarOficio(sesion, "Texto inmutable");
    long adjunto = adjuntar(sesion, oficio, "inmutable.png", ArchivosDePrueba.png());
    long id = procesar(sesion, oficio, adjunto);
    esperarFin(sesion, id);

    assertThatThrownBy(
            () -> jdbc.update("UPDATE ocr_texto SET texto = 'otro' WHERE procesamiento_id = ?", id))
        .hasStackTraceContaining("(ocr_texto): no se modifica");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM ocr_procesamiento WHERE id = ?", id))
        .hasStackTraceContaining("no se eliminan");
  }

  // ---------------------------------------------------------------- estados y errores

  @Test
  void una_falla_del_motor_queda_registrada_y_se_puede_volver_a_procesar() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long oficio = registrarOficio(sesion, "Motor caído");
    long adjunto = adjuntar(sesion, oficio, "caido.pdf", ArchivosDePrueba.pdf());

    motor.comportarse(copia -> {
      throw new FalloOcr("MOTOR_NO_DISPONIBLE", "El servicio OCR no está disponible.");
    });
    long fallido = procesar(sesion, oficio, adjunto);
    JsonNode resultado = esperarFin(sesion, fallido);
    assertThat(resultado.get("resumen").get("estado").asString()).isEqualTo("FALLIDO");
    assertThat(resultado.get("resumen").get("codigoError").asString())
        .isEqualTo("MOTOR_NO_DISPONIBLE");
    assertThat(resultado.get("mensajeError").asString()).contains("no está disponible");
    assertThat(resultado.get("puedeReprocesar").asBoolean()).isTrue();
    assertThat(resultado.get("texto").isNull()).isTrue();
    assertThat(auditoriaDeEntidad("OCR_FALLIDO", "ocr_procesamiento", fallido)).hasSize(1);

    // La gestión manual sigue: el oficio y su original se consultan con normalidad.
    mvc.perform(get("/api/correspondencia/" + oficio).session(sesion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.adjuntos.length()").value(1));

    // Volver a procesar crea otro procesamiento; el fallido se conserva.
    motor.comportarse(MotorOcrSimulado::predeterminado);
    long nuevo = procesar(sesion, oficio, adjunto);
    assertThat(nuevo).isNotEqualTo(fallido);
    assertThat(esperarFin(sesion, nuevo).get("resumen").get("estado").asString())
        .isEqualTo("EXTRAIDO");
    assertThat(detalle(sesion, fallido).get("resumen").get("estado").asString())
        .isEqualTo("FALLIDO");
    assertThat(detalle(sesion, fallido).get("puedeReprocesar").asBoolean()).isFalse();
  }

  @Test
  void sin_texto_reconocido_o_con_error_inesperado_el_procesamiento_falla_con_codigo()
      throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long oficio = registrarOficio(sesion, "Sin texto");

    motor.comportarse(copia -> new MotorOcr.Resultado("motor-simulado 1.0", 1, "  \n ", List.of()));
    long adjunto1 = adjuntar(sesion, oficio, "blanco.png", ArchivosDePrueba.png());
    JsonNode sinTexto = esperarFin(sesion, procesar(sesion, oficio, adjunto1));
    assertThat(sinTexto.get("resumen").get("codigoError").asString()).isEqualTo("SIN_TEXTO");

    motor.comportarse(copia -> {
      throw new IllegalStateException("falla simulada");
    });
    long adjunto2 = adjuntar(sesion, oficio, "roto.jpg", ArchivosDePrueba.jpeg());
    JsonNode inesperado = esperarFin(sesion, procesar(sesion, oficio, adjunto2));
    assertThat(inesperado.get("resumen").get("codigoError").asString()).isEqualTo("ERROR_INTERNO");
    assertThat(inesperado.get("mensajeError").asString()).doesNotContain("falla simulada");
  }

  @Test
  void un_original_alterado_en_el_almacenamiento_no_se_procesa() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long oficio = registrarOficio(sesion, "Integridad");
    long adjunto = adjuntar(sesion, oficio, "integridad.tif", ArchivosDePrueba.tiff());
    String clave =
        jdbc.queryForObject(
            "SELECT clave_almacenamiento FROM correspondencia_adjunto WHERE id = ?",
            String.class,
            adjunto);
    Files.write(ALMACENAMIENTO.resolve(clave), "alterado".getBytes(StandardCharsets.UTF_8));

    JsonNode resultado = esperarFin(sesion, procesar(sesion, oficio, adjunto));
    assertThat(resultado.get("resumen").get("codigoError").asString())
        .isEqualTo("INTEGRIDAD_ORIGINAL");
    assertThat(motor.recibidos).isEmpty();
  }

  @Test
  void mientras_se_procesa_el_estado_se_ve_y_no_se_admite_otra_solicitud_ni_revision()
      throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long oficio = registrarOficio(sesion, "En proceso");
    long adjunto = adjuntar(sesion, oficio, "lento.png", ArchivosDePrueba.png());
    motor.retener();
    long id = procesar(sesion, oficio, adjunto);
    try {
      assertThat(detalle(sesion, id).get("resumen").get("estado").asString())
          .isIn("PENDIENTE", "EN_PROCESO");
      assertThat(json.readTree(pedirOcr(sesion, oficio, adjunto, 409)).get("codigo").asString())
          .isEqualTo("OCR_YA_SOLICITADO");
      assertThat(json.readTree(validar(sesion, id, 1, 409)).get("codigo").asString())
          .isEqualTo("PROCESAMIENTO_EN_CURSO");
    } finally {
      motor.liberar();
    }
    assertThat(esperarFin(sesion, id).get("resumen").get("estado").asString())
        .isEqualTo("EXTRAIDO");
    // Con texto pendiente de revisión tampoco se pide otro procesamiento.
    pedirOcr(sesion, oficio, adjunto, 409);
  }

  @Test
  void al_arrancar_los_trabajos_sin_terminar_quedan_interrumpidos() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long oficio = registrarOficio(sesion, "Interrumpido");
    long adjunto = adjuntar(sesion, oficio, "interrumpido.png", ArchivosDePrueba.png());
    Map<String, Object> fila =
        jdbc.queryForMap(
            "SELECT sha256, cargado_por_id FROM correspondencia_adjunto WHERE id = ?", adjunto);
    long id =
        jdbc.queryForObject(
            """
            INSERT INTO ocr_procesamiento (origen, correspondencia_id, adjunto_id, sha256_original,
                estado, solicitado_en, solicitado_por_id)
            VALUES ('CORRESPONDENCIA_ADJUNTO', ?, ?, ?, 'EN_PROCESO', now(), ?) RETURNING id
            """,
            Long.class,
            oficio,
            adjunto,
            fila.get("sha256"),
            fila.get("cargado_por_id"));

    ejecutor.interrumpirPendientes();

    JsonNode resultado = detalle(sesion, id);
    assertThat(resultado.get("resumen").get("estado").asString()).isEqualTo("FALLIDO");
    assertThat(resultado.get("resumen").get("codigoError").asString()).isEqualTo("INTERRUMPIDO");
  }

  // ---------------------------------------------------------------- formatos

  @Test
  void las_hojas_de_calculo_no_se_procesan_como_ocr() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long oficio = registrarOficio(sesion, "Informe tabular");
    long adjunto = adjuntar(sesion, oficio, "informe-ficticio.csv", ArchivosDePrueba.csv());

    JsonNode error = json.readTree(pedirOcr(sesion, oficio, adjunto, 422));
    assertThat(error.get("codigo").asString()).isEqualTo("FORMATO_NO_ADMITIDO_OCR");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM ocr_procesamiento WHERE adjunto_id = ?",
                Integer.class,
                adjunto))
        .isZero();
    assertThat(auditoriaDeEntidad("OCR_RECHAZADO", "correspondencia_adjunto", adjunto)).hasSize(1);

    JsonNode adjuntos =
        json.readTree(
            mvc.perform(get("/api/ocr/correspondencia/" + oficio + "/adjuntos").session(sesion))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
    assertThat(adjuntos.get(0).get("admitido").asBoolean()).isFalse();
  }

  @Test
  void un_adjunto_de_otro_oficio_no_se_procesa() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long oficio = registrarOficio(sesion, "Uno");
    long otro = registrarOficio(sesion, "Otro");
    long adjunto = adjuntar(sesion, oficio, "propio.png", ArchivosDePrueba.png());
    assertThat(json.readTree(pedirOcr(sesion, otro, adjunto, 404)).get("codigo").asString())
        .isEqualTo("ADJUNTO_NO_ENCONTRADO");
  }

  // ---------------------------------------------------------------- revisión y búsqueda

  @Test
  void el_texto_no_validado_no_aparece_en_la_busqueda_y_el_validado_si() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long oficio = registrarOficio(sesion, "Búsqueda");
    long adjunto = adjuntar(sesion, oficio, "busqueda.png", ArchivosDePrueba.png());
    String marcaMotor = "motorpalabra" + Long.toHexString(System.nanoTime());
    String marcaCorregida = "corregidapalabra" + Long.toHexString(System.nanoTime());
    motor.comportarse(
        copia -> new MotorOcr.Resultado("motor-simulado 1.0", 1, "Texto " + marcaMotor, List.of()));
    long id = procesar(sesion, oficio, adjunto);
    esperarFin(sesion, id);

    // Extraído, pendiente de revisión: no aparece.
    assertThat(buscar(sesion, marcaMotor).get("total").asLong()).isZero();

    // Corregido (versión 2), aún sin validar: tampoco.
    corregir(sesion, id, 1, "Resolución número " + marcaCorregida, 201);
    assertThat(buscar(sesion, marcaCorregida).get("total").asLong()).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM texto_documental_validado WHERE procesamiento_id = ?",
                Integer.class,
                id))
        .isZero();

    // Validado: aparece la versión validada (sin distinguir tildes) y no la del motor.
    JsonNode validado = json.readTree(validar(sesion, id, 2, 200));
    assertThat(validado.get("resumen").get("estado").asString()).isEqualTo("VALIDADO");
    assertThat(validado.get("validadoPor").get("id").isNumber()).isTrue();

    JsonNode encontrados = buscar(sesion, marcaCorregida);
    assertThat(encontrados.get("total").asLong()).isEqualTo(1);
    JsonNode primero = encontrados.get("elementos").get(0);
    assertThat(primero.get("id").asLong()).isEqualTo(oficio);
    JsonNode coincidencia = primero.get("coincidencia");
    assertThat(coincidencia.get("procesamientoId").asLong()).isEqualTo(id);
    assertThat(coincidencia.get("documento").asString()).isEqualTo("busqueda.png");
    assertThat(coincidencia.get("fragmento").asString()).contains("⟦" + marcaCorregida + "⟧");
    assertThat(buscar(sesion, "resolucion " + marcaCorregida).get("total").asLong()).isEqualTo(1);
    assertThat(buscar(sesion, marcaMotor).get("total").asLong()).isZero();

    // Un texto validado no se vuelve a corregir ni a validar.
    assertThat(json.readTree(corregir(sesion, id, 2, "otro", 409)).get("codigo").asString())
        .isEqualTo("TEXTO_YA_VALIDADO");
    validar(sesion, id, 2, 409);

    // La búsqueda no registra el texto buscado.
    assertThat(bitacoraCompleta()).doesNotContain(marcaCorregida);
  }

  @Test
  void la_revision_rechaza_versiones_desactualizadas_y_texto_vacio() throws Exception {
    MockHttpSession uno = sesionDe(Perfil.SECRETARIA);
    MockHttpSession dos = sesionDe(Perfil.DIRECTOR);
    long oficio = registrarOficio(uno, "Concurrencia");
    long adjunto = adjuntar(uno, oficio, "concurrencia.png", ArchivosDePrueba.png());
    long id = procesar(uno, oficio, adjunto);
    esperarFin(uno, id);

    corregir(uno, id, 1, "Primera corrección ficticia", 201);
    // La segunda persona trabajaba sobre la versión 1: se rechaza en lugar de sobrescribir.
    assertThat(json.readTree(corregir(dos, id, 1, "Otra corrección", 409)).get("codigo").asString())
        .isEqualTo("VERSION_DESACTUALIZADA");
    assertThat(json.readTree(validar(dos, id, 1, 409)).get("codigo").asString())
        .isEqualTo("VERSION_DESACTUALIZADA");
    assertThat(json.readTree(corregir(dos, id, 2, "   ", 400)).get("codigo").asString())
        .isEqualTo("TEXTO_VACIO");
    assertThat(
            json.readTree(corregir(dos, id, 2, "Primera corrección ficticia", 400))
                .get("codigo")
                .asString())
        .isEqualTo("SIN_CAMBIOS");

    JsonNode actual = detalle(dos, id);
    assertThat(actual.get("versionActual").asInt()).isEqualTo(2);
    assertThat(actual.get("versiones").get(1).get("origen").asString()).isEqualTo("CORRECCION");
    assertThat(auditoriaDeEntidad("OCR_TEXTO_CORREGIDO", "ocr_procesamiento", id)).hasSize(1);
  }

  @Test
  void la_bandeja_filtra_por_estado() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long oficio = registrarOficio(sesion, "Bandeja");
    long adjunto = adjuntar(sesion, oficio, "bandeja.png", ArchivosDePrueba.png());
    long id = procesar(sesion, oficio, adjunto);
    esperarFin(sesion, id);

    JsonNode extraidos =
        json.readTree(
            mvc.perform(
                    get("/api/ocr/procesamientos")
                        .param("estado", "EXTRAIDO")
                        .param("correspondenciaId", String.valueOf(oficio))
                        .session(sesion))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
    assertThat(extraidos.get("total").asLong()).isEqualTo(1);
    assertThat(extraidos.get("elementos").get(0).get("id").asLong()).isEqualTo(id);
    mvc.perform(
            get("/api/ocr/procesamientos")
                .param("estado", "VALIDADO")
                .param("correspondenciaId", String.valueOf(oficio))
                .session(sesion))
        .andExpect(jsonPath("$.total").value(0));
  }

  // ---------------------------------------------------------------- autorización en el backend

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void los_tres_perfiles_procesan_revisan_y_buscan(Perfil perfil) throws Exception {
    MockHttpSession sesion = sesionDe(perfil);
    long oficio = registrarOficio(sesion, "Perfil " + perfil);
    long adjunto = adjuntar(sesion, oficio, "perfil.png", ArchivosDePrueba.png());
    long id = procesar(sesion, oficio, adjunto);
    esperarFin(sesion, id);
    validar(sesion, id, 1, 200);
    assertThat(buscar(sesion, "pendientexyz").get("total").asLong()).isPositive();
  }

  @Test
  void sin_sesion_no_hay_acceso() throws Exception {
    mvc.perform(get("/api/ocr/procesamientos")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/ocr/configuracion")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/correspondencia").param("texto", "oficio"))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/ocr/procesamientos")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correspondenciaId\":1,\"adjuntoId\":1}"))
        .andExpect(status().isUnauthorized());
  }

  /** Autentica con permisos concretos para probar las reglas del servicio sin la matriz. */
  private void autenticarCon(String... permisos) {
    UsuarioAutenticado principal =
        new UsuarioAutenticado(1, "prueba", "Persona ficticia", Perfil.SECRETARIA, true, null);
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal,
                null,
                Arrays.stream(permisos)
                    .map(p -> new SimpleGrantedAuthority("PERM_" + p))
                    .toList()));
  }

  @Test
  void procesar_y_revisar_exigen_ademas_acceso_al_registro_de_origen() {
    UsuarioAutenticado actor =
        new UsuarioAutenticado(1, "prueba", "Persona ficticia", Perfil.SECRETARIA, true, null);

    autenticarCon("PROCESAR_OCR", "REVISAR_OCR");
    assertThatThrownBy(
            () -> servicio.solicitar(new SolicitudProcesamiento(1L, 1L), actor, "127.0.0.1"))
        .isInstanceOf(AuthorizationDeniedException.class);
    assertThatThrownBy(() -> servicio.detalle(1)).isInstanceOf(AuthorizationDeniedException.class);

    autenticarCon("PROCESAR_OCR", "CONSULTAR_CORRESPONDENCIA");
    assertThatThrownBy(
            () -> servicio.corregir(1, new SolicitudCorreccion(1, "texto"), actor, "127.0.0.1"))
        .isInstanceOf(AuthorizationDeniedException.class);
    assertThatThrownBy(() -> servicio.validar(1, new SolicitudValidacion(1), actor, "127.0.0.1"))
        .isInstanceOf(AuthorizationDeniedException.class);

    autenticarCon("CONSULTAR_CORRESPONDENCIA", "BUSCAR_DOCUMENTOS");
    assertThatThrownBy(() -> servicio.listar(null, null, 0, 20))
        .isInstanceOf(AuthorizationDeniedException.class);

    autenticarCon("BUSCAR_DOCUMENTOS");
    assertThatThrownBy(() -> correspondencia.buscar(porTexto("oficio"), actor, "127.0.0.1"))
        .isInstanceOf(AuthorizationDeniedException.class);
  }

  @Test
  void sin_permiso_de_buscar_documentos_solo_se_usan_los_datos_del_oficio() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long oficio = registrarOficio(sesion, "Permiso de origen");
    long adjunto = adjuntar(sesion, oficio, "origen.png", ArchivosDePrueba.png());
    String marca = "origenpalabra" + Long.toHexString(System.nanoTime());
    motor.comportarse(
        copia -> new MotorOcr.Resultado("motor-simulado 1.0", 1, "Texto " + marca, List.of()));
    long id = procesar(sesion, oficio, adjunto);
    esperarFin(sesion, id);
    validar(sesion, id, 1, 200);
    assertThat(buscar(sesion, marca).get("total").asLong()).isEqualTo(1);

    String nombre = nombreUnico("sin-origen");
    long idActor = crearUsuario(nombre, Perfil.SECRETARIA);
    UsuarioAutenticado actor =
        new UsuarioAutenticado(idActor, nombre, "Persona ficticia", Perfil.SECRETARIA, true, null);
    autenticarCon("CONSULTAR_CORRESPONDENCIA");
    assertThat(correspondencia.buscar(porTexto(marca), actor, "127.0.0.1").total()).isZero();
    autenticarCon("CONSULTAR_CORRESPONDENCIA", "BUSCAR_DOCUMENTOS");
    assertThat(correspondencia.buscar(porTexto(marca), actor, "127.0.0.1").total()).isEqualTo(1);
  }

  private static Filtro porTexto(String texto) {
    return new Filtro(null, texto, null, null, false, false, 0, 20);
  }
}
