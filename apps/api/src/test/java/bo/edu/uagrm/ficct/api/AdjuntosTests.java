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

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.ResultActions;

/**
 * RF-24, CU-06 (DEC-T-002, ADR-012): adjuntos vinculados al oficio, guardados fuera de la base de
 * datos, con validación de contenido, límites, permisos, auditoría e historial. Límites de prueba:
 * 64 KiB por archivo y 160 KiB por registro (ver {@link PruebaIntegracionApi}).
 */
class AdjuntosTests extends PruebaIntegracionApi {

  private long registrar(MockHttpSession sesion) throws Exception {
    String cuerpo =
        mvc.perform(
                post("/api/correspondencia")
                    .session(sesion)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(cuerpo(oficioMinimo("RECIBIDA", "Con adjuntos"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(cuerpo).get("id").asLong();
  }

  private ResultActions cargar(MockHttpSession sesion, long id, String nombre, byte[] contenido)
      throws Exception {
    return mvc.perform(
        multipart("/api/correspondencia/" + id + "/adjuntos")
            .file(new MockMultipartFile("archivo", nombre, "application/octet-stream", contenido))
            .session(sesion)
            .with(csrf()));
  }

  private long cargarPdf(MockHttpSession sesion, long id, byte[] contenido) throws Exception {
    String cuerpo =
        cargar(sesion, id, "oficio-ficticio.pdf", contenido)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(cuerpo).get("id").asLong();
  }

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void los_tres_perfiles_adjuntan_y_descargan_el_original_sin_modificarlo(Perfil perfil)
      throws Exception {
    MockHttpSession sesion = sesionDe(perfil);
    long id = registrar(sesion);
    byte[] original = ArchivosDePrueba.pdf();

    String cuerpo =
        cargar(sesion, id, "Oficio ficticio ñandú.pdf", original)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.formato").value("PDF"))
            .andExpect(jsonPath("$.tipoContenido").value("application/pdf"))
            .andExpect(jsonPath("$.nombreOriginal").value("Oficio ficticio ñandú.pdf"))
            .andExpect(jsonPath("$.tamanoBytes").value(original.length))
            .andExpect(
                jsonPath("$.sha256")
                    .value(
                        HexFormat.of()
                            .formatHex(MessageDigest.getInstance("SHA-256").digest(original))))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long adjuntoId = json.readTree(cuerpo).get("id").asLong();

    byte[] descargado =
        mvc.perform(
                get("/api/correspondencia/" + id + "/adjuntos/" + adjuntoId + "/contenido")
                    .session(sesion))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "application/pdf"))
            .andExpect(
                header()
                    .string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    assertThat(descargado).isEqualTo(original);

    // El archivo está fuera de la base de datos, bajo una clave aleatoria (no con su nombre).
    String clave =
        jdbc.queryForObject(
            "SELECT clave_almacenamiento FROM correspondencia_adjunto WHERE id = ?",
            String.class,
            adjuntoId);
    assertThat(clave).doesNotContain("Oficio");
    assertThat(Files.readAllBytes(ALMACENAMIENTO.resolve(clave))).isEqualTo(original);

    mvc.perform(get("/api/correspondencia/" + id).session(sesion))
        .andExpect(jsonPath("$.adjuntos[0].id").value(adjuntoId))
        .andExpect(jsonPath("$.historial[1].tipo").value("ADJUNTO_AGREGADO"))
        .andExpect(jsonPath("$.historial[1].adjuntoId").value(adjuntoId));
    assertThat(auditoriaDeCorrespondencia("ADJUNTO_AGREGADO", id)).hasSize(1);
    assertThat(auditoriaDeCorrespondencia("ADJUNTO_DESCARGADO", id)).hasSize(1);
    // La bitácora no guarda el nombre del archivo ni su clave de almacenamiento.
    assertThat(bitacoraCompleta()).doesNotContain("ñandú").doesNotContain(clave);
  }

  @Test
  void rechaza_tipos_no_admitidos_y_audita_el_intento() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion);

    cargar(sesion, id, "programa.exe", ArchivosDePrueba.ejecutable())
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.codigo").value("ARCHIVO_EJECUTABLE"));
    cargar(sesion, id, "factura.pdf", ArchivosDePrueba.ejecutable())
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.codigo").value("ARCHIVO_EJECUTABLE"));
    cargar(sesion, id, "datos.zip", ArchivosDePrueba.zipGenerico())
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.codigo").value("ARCHIVO_COMPRIMIDO"));
    cargar(sesion, id, "protegido.pdf", ArchivosDePrueba.pdfCifrado())
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_PROTEGIDO"));
    cargar(sesion, id, "vacio.pdf", new byte[0])
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("ARCHIVO_VACIO"));

    assertThat(auditoriaDeCorrespondencia("ADJUNTO_RECHAZADO", id)).hasSize(5);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM correspondencia_adjunto WHERE correspondencia_id = ?",
                Long.class,
                id))
        .isZero();
  }

  @Test
  void rechaza_archivos_sobre_el_limite_y_el_total_por_registro() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long id = registrar(sesion);
    int kib = 1024;

    cargar(sesion, id, "grande.pdf", ArchivosDePrueba.tamano(64 * kib + 1))
        .andExpect(status().isContentTooLarge())
        .andExpect(jsonPath("$.codigo").value("ARCHIVO_DEMASIADO_GRANDE"));
    // Justo en el límite se admite.
    cargarPdf(sesion, id, ArchivosDePrueba.tamano(64 * kib));
    cargarPdf(sesion, id, ArchivosDePrueba.tamano(64 * kib));
    // 128 KiB + 64 KiB superarían los 160 KiB por registro.
    cargar(sesion, id, "tercero.pdf", ArchivosDePrueba.tamano(64 * kib))
        .andExpect(status().isContentTooLarge())
        .andExpect(jsonPath("$.codigo").value("LIMITE_REGISTRO_SUPERADO"));
    // Uno más pequeño todavía cabe.
    cargarPdf(sesion, id, ArchivosDePrueba.tamano(30 * kib));
  }

  @Test
  void el_adjunto_puede_ser_evidencia_de_una_respuesta_externa() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long id = registrar(sesion);
    long adjuntoId = cargarPdf(sesion, id, ArchivosDePrueba.pdf());

    mvc.perform(
            post("/api/correspondencia/" + id + "/respuestas")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    cuerpo(
                        Map.of(
                            "origenExterno", "Unidad ficticia", "adjuntoEvidenciaId", adjuntoId))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.historial[2].tipo").value("RESPUESTA_EXTERNA"))
        .andExpect(jsonPath("$.historial[2].adjuntoId").value(adjuntoId));

    // El adjunto de otro registro no sirve como evidencia.
    long otro = registrar(sesion);
    mvc.perform(
            post("/api/correspondencia/" + otro + "/respuestas")
                .session(sesion)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    cuerpo(
                        Map.of(
                            "origenExterno", "Unidad ficticia", "adjuntoEvidenciaId", adjuntoId))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("EVIDENCIA_NO_VALIDA"));
  }

  @Test
  void un_adjunto_solo_se_obtiene_desde_su_registro_y_con_permiso() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    long id = registrar(sesion);
    long otro = registrar(sesion);
    long adjuntoId = cargarPdf(sesion, id, ArchivosDePrueba.pdf());
    String ruta = "/api/correspondencia/" + id + "/adjuntos/" + adjuntoId + "/contenido";

    mvc.perform(
            get("/api/correspondencia/" + otro + "/adjuntos/" + adjuntoId + "/contenido")
                .session(sesion))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("ADJUNTO_NO_ENCONTRADO"));
    mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
    mvc.perform(
            get(ruta)
                .with(
                    user("sin-permiso")
                        .authorities(new SimpleGrantedAuthority("PERM_CONSULTAR_SESION_PROPIA"))))
        .andExpect(status().isForbidden());
    mvc.perform(
            multipart("/api/correspondencia/" + id + "/adjuntos")
                .file(
                    new MockMultipartFile(
                        "archivo", "a.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .with(
                    user("solo-consulta")
                        .authorities(new SimpleGrantedAuthority("PERM_CONSULTAR_CORRESPONDENCIA")))
                .with(csrf()))
        .andExpect(status().isForbidden());
    // Sin CSRF tampoco se carga.
    mvc.perform(
            multipart("/api/correspondencia/" + id + "/adjuntos")
                .file(
                    new MockMultipartFile(
                        "archivo", "a.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(sesion))
        .andExpect(status().isForbidden());
  }

  @Test
  void errores_de_peticion_y_de_almacenamiento_se_informan() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long id = registrar(sesion);

    // Sin el campo "archivo".
    mvc.perform(multipart("/api/correspondencia/" + id + "/adjuntos").session(sesion).with(csrf()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("ARCHIVO_REQUERIDO"));
    // Registro inexistente.
    cargar(sesion, 987_654, "a.pdf", ArchivosDePrueba.pdf())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.codigo").value("CORRESPONDENCIA_NO_ENCONTRADA"));

    // Si el archivo desaparece del almacenamiento, la descarga lo informa (no responde vacío).
    long adjuntoId = cargarPdf(sesion, id, ArchivosDePrueba.pdf());
    String clave =
        jdbc.queryForObject(
            "SELECT clave_almacenamiento FROM correspondencia_adjunto WHERE id = ?",
            String.class,
            adjuntoId);
    Path ruta = ALMACENAMIENTO.resolve(clave);
    byte[] respaldo = Files.readAllBytes(ruta);
    Files.delete(ruta);
    try {
      mvc.perform(
              get("/api/correspondencia/" + id + "/adjuntos/" + adjuntoId + "/contenido")
                  .session(sesion))
          .andExpect(status().isInternalServerError())
          .andExpect(jsonPath("$.codigo").value("ARCHIVO_NO_DISPONIBLE"));
    } finally {
      Files.write(ruta, respaldo);
    }
  }

  @Test
  void los_metadatos_de_adjuntos_no_se_modifican_ni_se_borran() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.DIRECTOR);
    long id = registrar(sesion);
    long adjuntoId = cargarPdf(sesion, id, ArchivosDePrueba.pdf());

    for (String sql :
        List.of(
            "UPDATE correspondencia_adjunto SET nombre_original = 'x' WHERE id = ?",
            "DELETE FROM correspondencia_adjunto WHERE id = ?")) {
      assertThatThrownBy(() -> jdbc.update(sql, adjuntoId))
          .rootCause()
          .hasMessageContaining("solo inserción");
    }
  }

  @Test
  void la_configuracion_informa_formatos_y_limites_vigentes() throws Exception {
    mvc.perform(get("/api/correspondencia/configuracion").session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.cargaHabilitada").value(true))
        .andExpect(jsonPath("$.tamanoMaximoBytes").value(64 * 1024))
        .andExpect(jsonPath("$.totalMaximoPorRegistroBytes").value(160 * 1024))
        .andExpect(
            jsonPath("$.extensiones")
                .value(
                    org.hamcrest.Matchers.containsInAnyOrder(
                        Stream.of(
                                "pdf", "docx", "odt", "xlsx", "ods", "csv", "jpg", "jpeg", "png",
                                "tif", "tiff")
                            .toArray())));
  }
}
