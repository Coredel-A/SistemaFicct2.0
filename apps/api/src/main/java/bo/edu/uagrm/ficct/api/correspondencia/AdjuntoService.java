package bo.edu.uagrm.ficct.api.correspondencia;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Adjunto;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.ConfiguracionAdjuntos;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.AdjuntoAlmacenado;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.NuevaActuacion;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.documentos.PoliticaAdjuntos;
import bo.edu.uagrm.ficct.api.documentos.ValidadorContenido;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.storage.DocumentStorage;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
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
 * Adjuntos de correspondencia (RF-24, CU-06; DEC-T-002, ADR-012). Conserva el original sin
 * modificarlo, fuera de la base de datos, y solo se accede a él a través de la API.
 *
 * <p>La carga está deshabilitada por defecto hasta aprobar retención, respaldos y restauración. Los
 * rechazos se auditan sin el nombre ni el contenido del archivo.
 */
@Service
public class AdjuntoService {

  private static final Logger LOG = LoggerFactory.getLogger(AdjuntoService.class);

  /** Rechazos de contenido que se registran en la bitácora (intentos de carga no admitidos). */
  private static final Set<HttpStatus> RECHAZOS_AUDITADOS =
      Set.of(
          HttpStatus.BAD_REQUEST, HttpStatus.CONTENT_TOO_LARGE, HttpStatus.UNSUPPORTED_MEDIA_TYPE);

  /** Contenido de un adjunto listo para enviarse; quien lo recibe debe cerrar el flujo. */
  public record Contenido(Adjunto adjunto, InputStream flujo) {}

  private final CorrespondenciaRepositorio repositorio;
  private final DocumentStorage almacenamiento;
  private final ValidadorContenido validador;
  private final PoliticaAdjuntos politica;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  public AdjuntoService(
      CorrespondenciaRepositorio repositorio,
      DocumentStorage almacenamiento,
      ValidadorContenido validador,
      PoliticaAdjuntos politica,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.repositorio = repositorio;
    this.almacenamiento = almacenamiento;
    this.validador = validador;
    this.politica = politica;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  @PreAuthorize(CorrespondenciaService.CONSULTAR)
  public ConfiguracionAdjuntos configuracion() {
    return new ConfiguracionAdjuntos(
        politica.cargaHabilitada(),
        Arrays.stream(FormatoDocumento.values())
            .flatMap(formato -> formato.extensiones().stream())
            .toList(),
        politica.tamanoMaximo().toBytes(),
        politica.totalMaximoPorRegistro().toBytes());
  }

  @PreAuthorize(CorrespondenciaService.REGISTRAR)
  public Adjunto cargar(
      long correspondenciaId, MultipartFile archivo, UsuarioAutenticado actor, String ip) {
    if (!politica.cargaHabilitada()) {
      throw ErrorOperacion.conflicto(
          "CARGA_DESHABILITADA",
          "La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.");
    }
    if (!repositorio.existe(correspondenciaId)) {
      throw CorrespondenciaService.noEncontrada(correspondenciaId);
    }
    try {
      return cargarValidado(correspondenciaId, archivo, actor, ip);
    } catch (ErrorOperacion e) {
      if (RECHAZOS_AUDITADOS.contains(e.estado())) {
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.ADJUNTO_RECHAZADO, ResultadoAuditoria.FALLO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("correspondencia", correspondenciaId)
                .ip(ip)
                .detalle("motivo", e.codigo())
                .construir());
      }
      throw e;
    }
  }

  private Adjunto cargarValidado(
      long correspondenciaId, MultipartFile archivo, UsuarioAutenticado actor, String ip) {
    if (archivo == null || archivo.isEmpty()) {
      throw ErrorOperacion.datosInvalidos("ARCHIVO_VACIO", "El archivo está vacío.");
    }
    long maximo = politica.tamanoMaximo().toBytes();
    if (archivo.getSize() > maximo) {
      throw demasiadoGrande(
          "ARCHIVO_DEMASIADO_GRANDE", "El archivo supera el máximo de " + mib(maximo) + " MiB.");
    }
    String nombre = nombreSeguro(archivo.getOriginalFilename());
    Path temporal = null;
    try {
      temporal = Files.createTempFile("ficct-adjunto-", ".tmp");
      String sha256;
      try (DigestInputStream entrada =
          new DigestInputStream(archivo.getInputStream(), MessageDigest.getInstance("SHA-256"))) {
        Files.copy(entrada, temporal, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        sha256 = HexFormat.of().formatHex(entrada.getMessageDigest().digest());
      }
      long tamano = Files.size(temporal);
      if (tamano > maximo) {
        throw demasiadoGrande(
            "ARCHIVO_DEMASIADO_GRANDE", "El archivo supera el máximo de " + mib(maximo) + " MiB.");
      }
      FormatoDocumento formato = validador.validar(temporal, nombre);
      Path validado = temporal;
      return transaccion.execute(estado ->
          guardar(correspondenciaId, validado, nombre, formato, tamano, sha256, actor, ip));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    } finally {
      borrarTemporal(temporal);
    }
  }

  private Adjunto guardar(
      long correspondenciaId,
      Path archivo,
      String nombre,
      FormatoDocumento formato,
      long tamano,
      String sha256,
      UsuarioAutenticado actor,
      String ip) {
    // Un registro anulado conserva sus adjuntos pero no admite nuevos.
    if (repositorio
        .bloquear(correspondenciaId)
        .orElseThrow(() -> CorrespondenciaService.noEncontrada(correspondenciaId))
        .anulada()) {
      throw CorrespondenciaService.anulada(correspondenciaId);
    }
    long total = repositorio.sumaTamanoAdjuntos(correspondenciaId) + tamano;
    long maximoTotal = politica.totalMaximoPorRegistro().toBytes();
    if (total > maximoTotal) {
      throw demasiadoGrande(
          "LIMITE_REGISTRO_SUPERADO",
          "Con este archivo, los adjuntos del registro superarían el máximo de "
              + mib(maximoTotal)
              + " MiB.");
    }
    String clave;
    try (InputStream contenido = Files.newInputStream(archivo)) {
      clave = almacenamiento.store(contenido, nombre, formato.tipoContenido());
    } catch (IOException | UncheckedIOException e) {
      LOG.error("No se pudo guardar un adjunto del registro {}", correspondenciaId, e);
      throw new ErrorOperacion(
          HttpStatus.SERVICE_UNAVAILABLE,
          "ALMACENAMIENTO_NO_DISPONIBLE",
          "No se pudo guardar el archivo. Intente nuevamente o comuníquese con soporte técnico.");
    }
    Instant ahora = reloj.instant();
    long adjuntoId =
        repositorio.insertarAdjunto(
            correspondenciaId,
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
            correspondenciaId,
            TipoActuacion.ADJUNTO_AGREGADO,
            null,
            null,
            null,
            adjuntoId,
            null,
            null,
            null),
        ahora,
        actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.ADJUNTO_AGREGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("correspondencia", correspondenciaId)
            .ip(ip)
            .detalle("adjunto", String.valueOf(adjuntoId))
            .detalle("formato", formato.name())
            .detalle("tamanoBytes", String.valueOf(tamano))
            .construir());
    return repositorio
        .adjunto(correspondenciaId, adjuntoId)
        .map(AdjuntoAlmacenado::adjunto)
        .orElseThrow();
  }

  /** Abre el original para descargarlo. La descarga se audita. */
  @PreAuthorize(CorrespondenciaService.CONSULTAR)
  public Contenido abrir(
      long correspondenciaId, long adjuntoId, UsuarioAutenticado actor, String ip) {
    AdjuntoAlmacenado almacenado =
        repositorio
            .adjunto(correspondenciaId, adjuntoId)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "ADJUNTO_NO_ENCONTRADO", "No existe el adjunto en este registro."));
    InputStream flujo =
        almacenamiento
            .retrieve(almacenado.claveAlmacenamiento())
            .orElseThrow(() -> {
              LOG.error(
                  "Falta en el almacenamiento el archivo del adjunto {} (registro {})",
                  adjuntoId,
                  correspondenciaId);
              return new ErrorOperacion(
                  HttpStatus.INTERNAL_SERVER_ERROR,
                  "ARCHIVO_NO_DISPONIBLE",
                  "El archivo no está disponible en el almacenamiento. Comuníquese con soporte"
                      + " técnico.");
            });
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.ADJUNTO_DESCARGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("correspondencia", correspondenciaId)
            .ip(ip)
            .detalle("adjunto", String.valueOf(adjuntoId))
            .construir());
    return new Contenido(almacenado.adjunto(), flujo);
  }

  /** Nombre solo para mostrar: sin rutas ni caracteres de control, máximo 255 caracteres. */
  public static String nombreSeguro(String original) {
    String nombre = original == null ? "" : original;
    nombre = nombre.substring(Math.max(nombre.lastIndexOf('/'), nombre.lastIndexOf('\\')) + 1);
    nombre = nombre.replaceAll("\\p{Cntrl}", "").strip();
    if (nombre.isEmpty()) {
      nombre = "archivo";
    }
    if (nombre.length() > 255) {
      int punto = nombre.lastIndexOf('.');
      String extension = punto > 0 && nombre.length() - punto <= 10 ? nombre.substring(punto) : "";
      nombre = nombre.substring(0, 255 - extension.length()) + extension;
    }
    return nombre;
  }

  private static ErrorOperacion demasiadoGrande(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.CONTENT_TOO_LARGE, codigo, mensaje);
  }

  private static String mib(long bytes) {
    double valor = bytes / (1024.0 * 1024.0);
    return valor == Math.rint(valor)
        ? String.valueOf((long) valor)
        : String.format(java.util.Locale.ROOT, "%.2f", valor);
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
