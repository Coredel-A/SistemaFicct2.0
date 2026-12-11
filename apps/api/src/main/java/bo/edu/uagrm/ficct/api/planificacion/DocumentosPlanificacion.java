package bo.edu.uagrm.ficct.api.planificacion;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.AdjuntoService;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.documentos.PoliticaAdjuntos;
import bo.edu.uagrm.ficct.api.documentos.ValidadorContenido;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.storage.DocumentStorage;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * PDF de la planificación: respuestas de las autoridades, cronograma y autorización de la oferta,
 * cartas de mesa extraordinaria y resoluciones de cobertura docente. Mismos límites, validación de
 * contenido y almacenamiento provisionales que los demás documentos (DEC-T-002, ADR-012). Quien
 * llama comprueba que el documento pertenezca al registro y que la persona pueda verlo. La bitácora
 * no incluye nombres de archivo.
 */
@Component
public class DocumentosPlanificacion {

  private static final Logger LOG = LoggerFactory.getLogger(DocumentosPlanificacion.class);

  /** Archivo ya validado en un temporal; quien lo obtiene debe llamar a {@link #descartar}. */
  public record ArchivoValidado(Path temporal, String nombre, long tamano, String sha256) {}

  /** Documento listo para enviarse; quien lo recibe debe cerrar el flujo. */
  public record Contenido(Documento documento, InputStream flujo) {}

  private record Guardado(Documento documento, String clave) {}

  private final DocumentStorage almacenamiento;
  private final ValidadorContenido validador;
  private final PoliticaAdjuntos politica;
  private final RegistroAuditoria auditoria;
  private final NamedParameterJdbcTemplate jdbc;

  DocumentosPlanificacion(
      DocumentStorage almacenamiento,
      ValidadorContenido validador,
      PoliticaAdjuntos politica,
      RegistroAuditoria auditoria,
      NamedParameterJdbcTemplate jdbc) {
    this.almacenamiento = almacenamiento;
    this.validador = validador;
    this.politica = politica;
    this.auditoria = auditoria;
    this.jdbc = jdbc;
  }

  /** Valida el PDF; un rechazo se audita, por lo que debe llamarse fuera de una transacción. */
  public ArchivoValidado validar(
      MultipartFile archivo, String requerido, UsuarioAutenticado actor, String ip) {
    if (!politica.cargaHabilitada()) {
      throw ErrorOperacion.conflicto(
          "CARGA_DESHABILITADA",
          "La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.");
    }
    if (archivo == null || archivo.isEmpty()) {
      throw ErrorOperacion.datosInvalidos("DOCUMENTO_REQUERIDO", requerido);
    }
    try {
      return copiarYValidar(archivo);
    } catch (ErrorOperacion e) {
      auditoria.registrar(
          EventoAuditoria.de(
                  AccionAuditoria.PLANIFICACION_DOCUMENTO_RECHAZADO, ResultadoAuditoria.FALLO)
              .actor(actor.id(), actor.nombreUsuario())
              .ip(ip)
              .detalle("motivo", e.codigo())
              .construir());
      throw e;
    }
  }

  private ArchivoValidado copiarYValidar(MultipartFile archivo) {
    long maximo = politica.tamanoMaximo().toBytes();
    if (archivo.getSize() > maximo) {
      throw new ErrorOperacion(
          HttpStatus.CONTENT_TOO_LARGE,
          "ARCHIVO_DEMASIADO_GRANDE",
          "El documento supera el tamaño máximo permitido (" + maximo / 1024 + " KiB).");
    }
    String nombre = AdjuntoService.nombreSeguro(archivo.getOriginalFilename());
    Path temporal = null;
    try {
      temporal = Files.createTempFile("ficct-planificacion-", ".tmp");
      String sha256;
      try (DigestInputStream entrada =
          new DigestInputStream(archivo.getInputStream(), MessageDigest.getInstance("SHA-256"))) {
        Files.copy(entrada, temporal, StandardCopyOption.REPLACE_EXISTING);
        sha256 = HexFormat.of().formatHex(entrada.getMessageDigest().digest());
      }
      if (validador.validar(temporal, nombre) != FormatoDocumento.PDF) {
        throw new ErrorOperacion(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "DOCUMENTO_NO_PDF",
            "El documento debe cargarse en PDF.");
      }
      ArchivoValidado validado =
          new ArchivoValidado(temporal, nombre, Files.size(temporal), sha256);
      temporal = null;
      return validado;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    } finally {
      borrar(temporal);
    }
  }

  /** Guarda el original validado y devuelve el id del documento. */
  public long guardar(ArchivoValidado archivo, Instant ahora, long actorId) {
    String clave;
    try (InputStream contenido = Files.newInputStream(archivo.temporal())) {
      clave =
          almacenamiento.store(contenido, archivo.nombre(), FormatoDocumento.PDF.tipoContenido());
    } catch (IOException | UncheckedIOException e) {
      LOG.error("No se pudo guardar un documento de planificación", e);
      throw new ErrorOperacion(
          HttpStatus.SERVICE_UNAVAILABLE,
          "ALMACENAMIENTO_NO_DISPONIBLE",
          "No se pudo guardar el documento. Intente nuevamente o comuníquese con soporte técnico.");
    }
    return jdbc.queryForObject(
        """
        INSERT INTO planificacion_documento (nombre_original, tamano_bytes, sha256,
          clave_almacenamiento, registrado_en, registrado_por_id)
        VALUES (:nombre, :tamano, :sha256, :clave, :ahora, :actor)
        RETURNING id
        """,
        new MapSqlParameterSource()
            .addValue("nombre", archivo.nombre())
            .addValue("tamano", archivo.tamano())
            .addValue("sha256", archivo.sha256())
            .addValue("clave", clave)
            .addValue("ahora", Timestamp.from(ahora))
            .addValue("actor", actorId),
        Long.class);
  }

  /** Abre el documento para descargarlo y audita la descarga. */
  public Contenido abrir(
      long documentoId, String entidad, long entidadId, UsuarioAutenticado actor, String ip) {
    Guardado guardado =
        jdbc
            .query(
                "SELECT * FROM planificacion_documento WHERE id = :id",
                new MapSqlParameterSource("id", documentoId),
                (rs, n) ->
                    new Guardado(
                        new Documento(
                            rs.getLong("id"),
                            rs.getString("nombre_original"),
                            rs.getLong("tamano_bytes")),
                        rs.getString("clave_almacenamiento")))
            .stream()
            .findFirst()
            .orElseThrow(DocumentosPlanificacion::noEncontrado);
    InputStream flujo =
        almacenamiento
            .retrieve(guardado.clave())
            .orElseThrow(() -> {
              LOG.error("Falta en el almacenamiento el documento {}", documentoId);
              return new ErrorOperacion(
                  HttpStatus.INTERNAL_SERVER_ERROR,
                  "ARCHIVO_NO_DISPONIBLE",
                  "El archivo no está disponible en el almacenamiento. Comuníquese con soporte"
                      + " técnico.");
            });
    auditoria.registrar(
        EventoAuditoria.de(
                AccionAuditoria.PLANIFICACION_DOCUMENTO_DESCARGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad(entidad, entidadId)
            .ip(ip)
            .detalle("documentoId", String.valueOf(documentoId))
            .construir());
    return new Contenido(guardado.documento(), flujo);
  }

  public static ErrorOperacion noEncontrado() {
    return ErrorOperacion.noEncontrado(
        "DOCUMENTO_NO_ENCONTRADO", "El registro no tiene el documento indicado.");
  }

  public void descartar(ArchivoValidado archivo) {
    if (archivo != null) {
      borrar(archivo.temporal());
    }
  }

  /** Documento de una fila con {@code documento_id, nombre_original, tamano_bytes}, o nulo. */
  public static Documento documentoDe(ResultSet rs) throws SQLException {
    Long id = rs.getObject("documento_id", Long.class);
    return id == null
        ? null
        : new Documento(id, rs.getString("nombre_original"), rs.getLong("tamano_bytes"));
  }

  public static ResponseEntity<InputStreamResource> respuesta(Contenido contenido) {
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .contentLength(contenido.documento().tamanoBytes())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(contenido.documento().nombre(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .header("Content-Security-Policy", "sandbox")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(new InputStreamResource(contenido.flujo()));
  }

  private static void borrar(Path temporal) {
    if (temporal == null) {
      return;
    }
    try {
      Files.deleteIfExists(temporal);
    } catch (IOException e) {
      LOG.warn("No se pudo borrar un archivo temporal de carga", e);
    }
  }
}
