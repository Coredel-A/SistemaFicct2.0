package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.AdjuntoService;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.documentos.PoliticaAdjuntos;
import bo.edu.uagrm.ficct.api.documentos.ValidadorContenido;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.storage.DocumentStorage;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Adjunto;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.AdjuntoAlmacenado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.NuevaActuacion;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Documentos de una solicitud (RF-24; DEC-T-002, ADR-012). Aplica la misma política y validación de
 * contenido que la correspondencia; el original se conserva fuera de la base de datos y solo se
 * accede por la API. La carga sigue deshabilitada por defecto hasta aprobar retención y respaldos.
 * No se exige ningún documento: los documentos obligatorios por trámite siguen pendientes
 * (DEC-F-006, DEC-F-008).
 */
@Service
public class SolicitudAdjuntoService {

  private static final Logger LOG = LoggerFactory.getLogger(SolicitudAdjuntoService.class);

  private static final Set<HttpStatus> RECHAZOS_AUDITADOS =
      Set.of(
          HttpStatus.BAD_REQUEST, HttpStatus.CONTENT_TOO_LARGE, HttpStatus.UNSUPPORTED_MEDIA_TYPE);

  /** Contenido listo para enviarse; quien lo recibe debe cerrar el flujo. */
  public record Contenido(Adjunto adjunto, InputStream flujo) {}

  private final SolicitudRepositorio repositorio;
  private final DocumentStorage almacenamiento;
  private final ValidadorContenido validador;
  private final PoliticaAdjuntos politica;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final EnsambladorSolicitud ensamblador;

  SolicitudAdjuntoService(
      SolicitudRepositorio repositorio,
      DocumentStorage almacenamiento,
      ValidadorContenido validador,
      PoliticaAdjuntos politica,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      EnsambladorSolicitud ensamblador) {
    this.repositorio = repositorio;
    this.almacenamiento = almacenamiento;
    this.validador = validador;
    this.politica = politica;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.ensamblador = ensamblador;
  }

  @PreAuthorize(SolicitudService.REGISTRAR)
  public Adjunto cargar(
      long solicitudId, MultipartFile archivo, UsuarioAutenticado actor, String ip) {
    if (!politica.cargaHabilitada()) {
      throw ErrorOperacion.conflicto(
          "CARGA_DESHABILITADA",
          "La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.");
    }
    if (!repositorio.existe(solicitudId)) {
      throw EnsambladorSolicitud.noEncontrada(solicitudId);
    }
    try {
      return cargarValidado(solicitudId, archivo, actor, ip);
    } catch (ErrorOperacion e) {
      if (RECHAZOS_AUDITADOS.contains(e.estado())) {
        auditoria.registrar(
            EventoAuditoria.de(
                    AccionAuditoria.SOLICITUD_ADJUNTO_RECHAZADO, ResultadoAuditoria.FALLO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("solicitud", solicitudId)
                .ip(ip)
                .detalle("motivo", e.codigo())
                .construir());
      }
      throw e;
    }
  }

  private Adjunto cargarValidado(
      long solicitudId, MultipartFile archivo, UsuarioAutenticado actor, String ip) {
    if (archivo == null || archivo.isEmpty()) {
      throw ErrorOperacion.datosInvalidos("ARCHIVO_VACIO", "El archivo está vacío.");
    }
    long maximo = politica.tamanoMaximo().toBytes();
    if (archivo.getSize() > maximo) {
      throw demasiadoGrande("ARCHIVO_DEMASIADO_GRANDE", "El archivo supera el tamaño máximo.");
    }
    String nombre = AdjuntoService.nombreSeguro(archivo.getOriginalFilename());
    Path temporal = null;
    try {
      temporal = Files.createTempFile("ficct-solicitud-", ".tmp");
      String sha256;
      try (DigestInputStream entrada =
          new DigestInputStream(archivo.getInputStream(), MessageDigest.getInstance("SHA-256"))) {
        Files.copy(entrada, temporal, StandardCopyOption.REPLACE_EXISTING);
        sha256 = HexFormat.of().formatHex(entrada.getMessageDigest().digest());
      }
      long tamano = Files.size(temporal);
      if (tamano > maximo) {
        throw demasiadoGrande("ARCHIVO_DEMASIADO_GRANDE", "El archivo supera el tamaño máximo.");
      }
      FormatoDocumento formato = validador.validar(temporal, nombre);
      Path validado = temporal;
      return transaccion.execute(
          estado -> guardar(solicitudId, validado, nombre, formato, tamano, sha256, actor, ip));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    } finally {
      borrarTemporal(temporal);
    }
  }

  private Adjunto guardar(
      long solicitudId,
      Path archivo,
      String nombre,
      FormatoDocumento formato,
      long tamano,
      String sha256,
      UsuarioAutenticado actor,
      String ip) {
    if (!repositorio.bloquear(solicitudId)) {
      throw EnsambladorSolicitud.noEncontrada(solicitudId);
    }
    if (repositorio.sumaTamanoAdjuntos(solicitudId) + tamano
        > politica.totalMaximoPorRegistro().toBytes()) {
      throw demasiadoGrande(
          "LIMITE_REGISTRO_SUPERADO",
          "Con este archivo, los documentos de la solicitud superarían el máximo permitido.");
    }
    String clave;
    try (InputStream contenido = Files.newInputStream(archivo)) {
      clave = almacenamiento.store(contenido, nombre, formato.tipoContenido());
    } catch (IOException | UncheckedIOException e) {
      LOG.error("No se pudo guardar un documento de la solicitud {}", solicitudId, e);
      throw new ErrorOperacion(
          HttpStatus.SERVICE_UNAVAILABLE,
          "ALMACENAMIENTO_NO_DISPONIBLE",
          "No se pudo guardar el archivo. Intente nuevamente o comuníquese con soporte técnico.");
    }
    Instant ahora = ensamblador.reloj().instant();
    long adjuntoId =
        repositorio.insertarAdjunto(
            solicitudId,
            nombre,
            formato.name(),
            formato.tipoContenido(),
            tamano,
            sha256,
            clave,
            ahora,
            actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            solicitudId,
            TipoActuacionSolicitud.DOCUMENTO_AGREGADO,
            null,
            null,
            null,
            null,
            null,
            adjuntoId,
            null),
        ahora,
        actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.SOLICITUD_ADJUNTO_AGREGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("solicitud", solicitudId)
            .ip(ip)
            .detalle("adjunto", String.valueOf(adjuntoId))
            .detalle("formato", formato.name())
            .detalle("tamanoBytes", String.valueOf(tamano))
            .construir());
    return repositorio
        .adjunto(solicitudId, adjuntoId)
        .map(AdjuntoAlmacenado::adjunto)
        .orElseThrow();
  }

  /** Abre el original para descargarlo. La descarga se audita. */
  @PreAuthorize(SolicitudService.CONSULTAR)
  public Contenido abrir(long solicitudId, long adjuntoId, UsuarioAutenticado actor, String ip) {
    AdjuntoAlmacenado almacenado =
        repositorio
            .adjunto(solicitudId, adjuntoId)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "ADJUNTO_NO_ENCONTRADO", "No existe el documento en esta solicitud."));
    InputStream flujo =
        almacenamiento
            .retrieve(almacenado.claveAlmacenamiento())
            .orElseThrow(() -> {
              LOG.error(
                  "Falta en el almacenamiento el documento {} (solicitud {})",
                  adjuntoId,
                  solicitudId);
              return new ErrorOperacion(
                  HttpStatus.INTERNAL_SERVER_ERROR,
                  "ARCHIVO_NO_DISPONIBLE",
                  "El archivo no está disponible en el almacenamiento. Comuníquese con soporte"
                      + " técnico.");
            });
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.SOLICITUD_ADJUNTO_DESCARGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("solicitud", solicitudId)
            .ip(ip)
            .detalle("adjunto", String.valueOf(adjuntoId))
            .construir());
    return new Contenido(almacenado.adjunto(), flujo);
  }

  private static ErrorOperacion demasiadoGrande(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.CONTENT_TOO_LARGE, codigo, mensaje);
  }

  private static void borrarTemporal(Path temporal) {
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
