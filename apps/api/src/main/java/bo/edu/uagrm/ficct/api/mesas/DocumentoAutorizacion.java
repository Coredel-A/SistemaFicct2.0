package bo.edu.uagrm.ficct.api.mesas;

import bo.edu.uagrm.ficct.api.correspondencia.AdjuntoService;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.documentos.PoliticaAdjuntos;
import bo.edu.uagrm.ficct.api.documentos.ValidadorContenido;
import bo.edu.uagrm.ficct.api.mesas.MesasDtos.ConfiguracionDocumento;
import bo.edu.uagrm.ficct.api.shared.storage.DocumentStorage;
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
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Documento que autoriza una mesa extraordinaria o un curso de verano (MOD-07). Reutiliza el
 * almacenamiento, la validación de contenido y los límites provisionales de los adjuntos y del
 * documento fuente de la malla (DEC-T-002, ADR-012): el original se conserva sin modificarlo, fuera
 * de la base de datos, y solo se accede a él a través de la API.
 */
@Component
class DocumentoAutorizacion {

  private static final Logger LOG = LoggerFactory.getLogger(DocumentoAutorizacion.class);

  /** Archivo ya validado en un temporal; quien lo obtiene debe llamar a {@link #descartar}. */
  record ArchivoValidado(
      Path temporal, String nombre, FormatoDocumento formato, long tamano, String sha256) {}

  private final DocumentStorage almacenamiento;
  private final ValidadorContenido validador;
  private final PoliticaAdjuntos politica;

  DocumentoAutorizacion(
      DocumentStorage almacenamiento, ValidadorContenido validador, PoliticaAdjuntos politica) {
    this.almacenamiento = almacenamiento;
    this.validador = validador;
    this.politica = politica;
  }

  ConfiguracionDocumento configuracion() {
    return new ConfiguracionDocumento(
        politica.cargaHabilitada(),
        Arrays.stream(FormatoDocumento.values())
            .flatMap(formato -> formato.extensiones().stream())
            .toList(),
        politica.tamanoMaximo().toBytes());
  }

  void exigirCargaHabilitada() {
    if (!politica.cargaHabilitada()) {
      throw ErrorOperacion.conflicto(
          "CARGA_DESHABILITADA",
          "La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.");
    }
  }

  /** Copia el archivo a un temporal, calcula su SHA-256 y comprueba tamaño y formato real. */
  ArchivoValidado validar(MultipartFile archivo) {
    if (archivo == null || archivo.isEmpty()) {
      throw ErrorOperacion.datosInvalidos(
          "DOCUMENTO_REQUERIDO", "Adjunte el documento que autoriza este proceso.");
    }
    long maximo = politica.tamanoMaximo().toBytes();
    if (archivo.getSize() > maximo) {
      throw demasiadoGrande(maximo);
    }
    String nombre = AdjuntoService.nombreSeguro(archivo.getOriginalFilename());
    Path temporal = null;
    try {
      temporal = Files.createTempFile("ficct-mesa-curso-", ".tmp");
      String sha256;
      try (DigestInputStream entrada =
          new DigestInputStream(archivo.getInputStream(), MessageDigest.getInstance("SHA-256"))) {
        Files.copy(entrada, temporal, StandardCopyOption.REPLACE_EXISTING);
        sha256 = HexFormat.of().formatHex(entrada.getMessageDigest().digest());
      }
      long tamano = Files.size(temporal);
      if (tamano > maximo) {
        throw demasiadoGrande(maximo);
      }
      FormatoDocumento formato = validador.validar(temporal, nombre);
      ArchivoValidado validado = new ArchivoValidado(temporal, nombre, formato, tamano, sha256);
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

  /** Guarda el original validado y devuelve la clave de almacenamiento. */
  String guardar(ArchivoValidado archivo) {
    try (InputStream contenido = Files.newInputStream(archivo.temporal())) {
      return almacenamiento.store(contenido, archivo.nombre(), archivo.formato().tipoContenido());
    } catch (IOException | UncheckedIOException e) {
      LOG.error("No se pudo guardar el documento de autorización de una mesa o curso", e);
      throw new ErrorOperacion(
          HttpStatus.SERVICE_UNAVAILABLE,
          "ALMACENAMIENTO_NO_DISPONIBLE",
          "No se pudo guardar el documento. Intente nuevamente o comuníquese con soporte técnico.");
    }
  }

  InputStream abrir(String clave, long documentoId) {
    return almacenamiento
        .retrieve(clave)
        .orElseThrow(() -> {
          LOG.error("Falta en el almacenamiento el documento de autorización {}", documentoId);
          return new ErrorOperacion(
              HttpStatus.INTERNAL_SERVER_ERROR,
              "ARCHIVO_NO_DISPONIBLE",
              "El archivo no está disponible en el almacenamiento. Comuníquese con soporte"
                  + " técnico.");
        });
  }

  void descartar(ArchivoValidado archivo) {
    if (archivo != null) {
      borrar(archivo.temporal());
    }
  }

  private static ErrorOperacion demasiadoGrande(long maximo) {
    double mib = maximo / (1024.0 * 1024.0);
    String texto =
        mib == Math.rint(mib)
            ? String.valueOf((long) mib)
            : String.format(Locale.ROOT, "%.2f", mib);
    return new ErrorOperacion(
        HttpStatus.CONTENT_TOO_LARGE,
        "ARCHIVO_DEMASIADO_GRANDE",
        "El documento supera el máximo de " + texto + " MiB.");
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
