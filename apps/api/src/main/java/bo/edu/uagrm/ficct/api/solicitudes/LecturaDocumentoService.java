package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.AdjuntoService;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.documentos.PoliticaAdjuntos;
import bo.edu.uagrm.ficct.api.documentos.ValidadorContenido;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr;
import bo.edu.uagrm.ficct.api.ocr.PropiedadesOcr;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LecturaDocumento;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Lee con OCR un documento antes de registrar la solicitud y devuelve sugerencias para el
 * formulario (CU-09, CU-24). El documento se lee de un archivo temporal que se borra al terminar:
 * ni el documento ni su texto se guardan, y el registro sigue siendo manual si la lectura falla.
 */
@Service
public class LecturaDocumentoService {

  private static final Logger LOG = LoggerFactory.getLogger(LecturaDocumentoService.class);

  /** Lecturas simultáneas y espera por un turno; valores técnicos iniciales. */
  private static final int SIMULTANEAS = 2;

  private static final int ESPERA_SEGUNDOS = 60;

  private final PoliticaAdjuntos politica;
  private final PropiedadesOcr ocr;
  private final ValidadorContenido validador;
  private final MotorOcr motor;
  private final RegistroAuditoria auditoria;
  private final Semaphore turnos = new Semaphore(SIMULTANEAS, true);

  LecturaDocumentoService(
      PoliticaAdjuntos politica,
      PropiedadesOcr ocr,
      ValidadorContenido validador,
      MotorOcr motor,
      RegistroAuditoria auditoria) {
    this.politica = politica;
    this.ocr = ocr;
    this.validador = validador;
    this.motor = motor;
    this.auditoria = auditoria;
  }

  @PreAuthorize(SolicitudService.REGISTRAR + " and hasAuthority('PERM_PROCESAR_OCR')")
  public LecturaDocumento leer(MultipartFile archivo, UsuarioAutenticado actor, String ip) {
    if (!politica.cargaHabilitada() || !ocr.habilitado()) {
      throw ErrorOperacion.conflicto(
          "LECTURA_DESHABILITADA",
          "La lectura de documentos no está habilitada. Llene los datos a mano.");
    }
    if (archivo == null || archivo.isEmpty()) {
      throw ErrorOperacion.datosInvalidos("ARCHIVO_VACIO", "El archivo está vacío.");
    }
    if (archivo.getSize() > politica.tamanoMaximo().toBytes()) {
      throw new ErrorOperacion(
          HttpStatus.CONTENT_TOO_LARGE,
          "ARCHIVO_DEMASIADO_GRANDE",
          "El archivo supera el tamaño máximo.");
    }
    Path temporal = null;
    try {
      temporal = Files.createTempFile("ficct-lectura-", ".tmp");
      try (InputStream entrada = archivo.getInputStream()) {
        Files.copy(entrada, temporal, StandardCopyOption.REPLACE_EXISTING);
      }
      FormatoDocumento formato =
          validador.validar(temporal, AdjuntoService.nombreSeguro(archivo.getOriginalFilename()));
      if (!MotorOcr.FORMATOS_ADMITIDOS.contains(formato)) {
        throw ErrorOperacion.datosInvalidos(
            "FORMATO_SIN_LECTURA", "Solo se leen PDF y fotos o escaneos (JPG, PNG o TIFF).");
      }
      LecturaDocumento lectura = LectorSolicitud.leer(extraer(temporal, formato));
      // Solo el tipo de documento: los datos leídos no van a la bitácora.
      auditoria.registrar(
          EventoAuditoria.de(AccionAuditoria.SOLICITUD_DOCUMENTO_LEIDO, ResultadoAuditoria.EXITO)
              .actor(actor.id(), actor.nombreUsuario())
              .ip(ip)
              .detalle("documento", lectura.documento().name())
              .construir());
      return lectura;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } finally {
      borrar(temporal);
    }
  }

  private String extraer(Path copia, FormatoDocumento formato) {
    boolean turno = false;
    try {
      turno = turnos.tryAcquire(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
      if (!turno) {
        throw noLeido("LECTURA_OCUPADA", "Hay otros documentos leyéndose. Intente otra vez.");
      }
      return motor.extraer(copia, formato).texto();
    } catch (MotorOcr.FalloOcr e) {
      throw noLeido(e.codigo(), e.getMessage());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw noLeido("INTERRUMPIDO", "La lectura se interrumpió.");
    } finally {
      if (turno) {
        turnos.release();
      }
    }
  }

  private static ErrorOperacion noLeido(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.SERVICE_UNAVAILABLE, codigo, mensaje);
  }

  private static void borrar(Path temporal) {
    if (temporal == null) {
      return;
    }
    try {
      Files.deleteIfExists(temporal);
    } catch (IOException e) {
      LOG.warn("No se pudo borrar un archivo temporal de lectura", e);
    }
  }
}
