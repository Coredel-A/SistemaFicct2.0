package bo.edu.uagrm.ficct.api.postulantes;

import bo.edu.uagrm.ficct.api.correspondencia.AdjuntoService;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.documentos.PoliticaAdjuntos;
import bo.edu.uagrm.ficct.api.documentos.ValidadorContenido;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ConfiguracionCurriculum;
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
import java.util.HexFormat;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * CV en PDF de una postulación docente (MOD-10; DEC-F-014: Dirección carga manualmente los PDF
 * recibidos por correo). Reutiliza el almacenamiento, la validación de contenido real y los límites
 * provisionales de DEC-T-002/ADR-012: el original se guarda sin modificarlo, fuera de la base de
 * datos, y solo se accede a él a través de la API. No se extrae texto ni se procesa con OCR
 * (Incremento 6). Los mensajes y la bitácora nunca incluyen el nombre del postulante.
 */
@Component
class ArchivoCurriculum {

  private static final Logger LOG = LoggerFactory.getLogger(ArchivoCurriculum.class);

  /** Archivo ya validado en un temporal; quien lo obtiene debe llamar a {@link #descartar}. */
  record ArchivoValidado(Path temporal, String nombre, long tamano, String sha256) {}

  private final DocumentStorage almacenamiento;
  private final ValidadorContenido validador;
  private final PoliticaAdjuntos politica;

  ArchivoCurriculum(
      DocumentStorage almacenamiento, ValidadorContenido validador, PoliticaAdjuntos politica) {
    this.almacenamiento = almacenamiento;
    this.validador = validador;
    this.politica = politica;
  }

  ConfiguracionCurriculum configuracion() {
    return new ConfiguracionCurriculum(
        politica.cargaHabilitada(),
        FormatoDocumento.PDF.extensiones(),
        politica.tamanoMaximo().toBytes());
  }

  void exigirCargaHabilitada() {
    if (!politica.cargaHabilitada()) {
      throw ErrorOperacion.conflicto(
          "CARGA_DESHABILITADA",
          "La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.");
    }
  }

  /**
   * Copia el archivo a un temporal, calcula su SHA-256 y comprueba tamaño, formato real y que sea
   * PDF.
   */
  ArchivoValidado validar(MultipartFile archivo) {
    if (archivo == null || archivo.isEmpty()) {
      throw ErrorOperacion.datosInvalidos("CV_REQUERIDO", "Adjunte el CV en PDF.");
    }
    long maximo = politica.tamanoMaximo().toBytes();
    if (archivo.getSize() > maximo) {
      throw demasiadoGrande(maximo);
    }
    String nombre = AdjuntoService.nombreSeguro(archivo.getOriginalFilename());
    Path temporal = null;
    try {
      temporal = Files.createTempFile("ficct-cv-", ".tmp");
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
      if (formato != FormatoDocumento.PDF) {
        throw new ErrorOperacion(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "CV_NO_PDF",
            "El CV debe cargarse como PDF, tal como se recibió.");
      }
      ArchivoValidado validado = new ArchivoValidado(temporal, nombre, tamano, sha256);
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
      return almacenamiento.store(
          contenido, archivo.nombre(), FormatoDocumento.PDF.tipoContenido());
    } catch (IOException | UncheckedIOException e) {
      LOG.error("No se pudo guardar el CV de una postulación", e);
      throw new ErrorOperacion(
          HttpStatus.SERVICE_UNAVAILABLE,
          "ALMACENAMIENTO_NO_DISPONIBLE",
          "No se pudo guardar el CV. Intente nuevamente o comuníquese con soporte técnico.");
    }
  }

  InputStream abrir(String clave, long curriculumId) {
    return almacenamiento
        .retrieve(clave)
        .orElseThrow(() -> {
          LOG.error("Falta en el almacenamiento el CV {}", curriculumId);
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

  static ErrorOperacion demasiadoGrande(long maximo) {
    return new ErrorOperacion(
        HttpStatus.CONTENT_TOO_LARGE,
        "ARCHIVO_DEMASIADO_GRANDE",
        "El CV supera el máximo de " + mib(maximo) + " MiB.");
  }

  static String mib(long bytes) {
    double mib = bytes / (1024.0 * 1024.0);
    return mib == Math.rint(mib)
        ? String.valueOf((long) mib)
        : String.format(Locale.ROOT, "%.2f", mib);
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
