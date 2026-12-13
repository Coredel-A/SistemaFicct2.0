package bo.edu.uagrm.ficct.api.ocr;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.FalloOcr;
import bo.edu.uagrm.ficct.api.ocr.OcrRepositorio.Trabajo;
import bo.edu.uagrm.ficct.api.shared.storage.DocumentStorage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Ejecuta el OCR en segundo plano (RNF-15) sobre una <strong>copia de trabajo</strong> del original
 * (RNF-09).
 *
 * <p>El original solo se lee del almacenamiento. La copia se escribe en un archivo temporal, se
 * comprueba que su SHA-256 coincide con el registrado al cargar el adjunto, se envía al motor y se
 * borra al terminar. Toda falla deja el procesamiento FALLIDO con un código y un mensaje: no hay
 * fallas silenciosas. Los eventos se auditan como proceso automático (sin usuario) y sin texto.
 */
@Component
public class EjecutorOcr {

  private static final Logger LOG = LoggerFactory.getLogger(EjecutorOcr.class);

  static final String ORIGEN_AUTOMATICO = "PROCESO_AUTOMATICO_OCR";

  private final OcrRepositorio repositorio;
  private final DocumentStorage almacenamiento;
  private final MotorOcr motor;
  private final TaskExecutor ejecutor;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  public EjecutorOcr(
      OcrRepositorio repositorio,
      DocumentStorage almacenamiento,
      MotorOcr motor,
      @Qualifier(ConfiguracionOcr.EJECUTOR) TaskExecutor ejecutor,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.repositorio = repositorio;
    this.almacenamiento = almacenamiento;
    this.motor = motor;
    this.ejecutor = ejecutor;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  /** Encola el procesamiento; si la cola está llena, lo deja FALLIDO de inmediato. */
  void encolar(long id) {
    try {
      ejecutor.execute(() -> procesar(id));
    } catch (TaskRejectedException e) {
      fallar(
          id,
          "COLA_LLENA",
          "Hay demasiados documentos en proceso. Vuelva a intentarlo más tarde; el documento sigue"
              + " disponible para la gestión manual.");
    }
  }

  /** Procesa un trabajo PENDIENTE. Público para las pruebas; normalmente lo llama el ejecutor. */
  public void procesar(long id) {
    Optional<Trabajo> trabajo;
    try {
      trabajo = repositorio.iniciar(id, reloj.instant());
    } catch (RuntimeException e) {
      LOG.error("No se pudo iniciar el procesamiento OCR {}", id, e);
      fallar(id, "ERROR_INTERNO", "Ocurrió un error inesperado al iniciar el procesamiento.");
      return;
    }
    if (trabajo.isEmpty()) {
      return; // Ya no está pendiente (interrumpido o procesado por otro hilo).
    }
    Path copia = null;
    try {
      copia = Files.createTempFile("ficct-ocr-copia-", ".tmp");
      prepararCopia(trabajo.get(), copia);
      MotorOcr.Resultado resultado =
          motor.extraer(copia, FormatoDocumento.valueOf(trabajo.get().formato()));
      if (resultado.texto() == null || resultado.texto().isBlank()) {
        throw new FalloOcr(
            "SIN_TEXTO",
            "El motor no reconoció texto en el documento (puede ser manuscrito, una imagen sin"
                + " texto o de baja calidad).");
      }
      completar(trabajo.get(), resultado);
    } catch (FalloOcr f) {
      fallar(id, f.codigo(), f.getMessage());
    } catch (IOException | RuntimeException e) {
      LOG.error("Error inesperado en el procesamiento OCR {}", id, e);
      fallar(id, "ERROR_INTERNO", "Ocurrió un error inesperado al procesar el documento.");
    } finally {
      borrar(copia);
    }
  }

  /** Copia el original (solo lectura) y verifica su integridad. */
  private void prepararCopia(Trabajo trabajo, Path copia) throws IOException, FalloOcr {
    Optional<InputStream> original = almacenamiento.retrieve(trabajo.clave());
    if (original.isEmpty()) {
      LOG.error(
          "Falta en el almacenamiento el original del adjunto {} (procesamiento {})",
          trabajo.adjuntoId(),
          trabajo.id());
      throw new FalloOcr(
          "ARCHIVO_NO_DISPONIBLE",
          "El archivo original no está disponible en el almacenamiento. Comuníquese con soporte"
              + " técnico.");
    }
    String sha256;
    try (DigestInputStream entrada =
        new DigestInputStream(original.get(), MessageDigest.getInstance("SHA-256"))) {
      Files.copy(entrada, copia, StandardCopyOption.REPLACE_EXISTING);
      sha256 = HexFormat.of().formatHex(entrada.getMessageDigest().digest());
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
    if (!sha256.equalsIgnoreCase(trabajo.sha256())) {
      LOG.error(
          "El original del adjunto {} no coincide con su SHA-256 registrado", trabajo.adjuntoId());
      throw new FalloOcr(
          "INTEGRIDAD_ORIGINAL",
          "El archivo almacenado no coincide con el original registrado. No se procesó;"
              + " comuníquese con soporte técnico.");
    }
  }

  private void completar(Trabajo trabajo, MotorOcr.Resultado resultado) {
    transaccion.executeWithoutResult(estado -> {
      if (repositorio.registrarExtraccion(trabajo.id(), resultado, reloj.instant())) {
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.OCR_COMPLETADO, ResultadoAuditoria.EXITO)
                .entidad("ocr_procesamiento", trabajo.id())
                .detalle("origen", ORIGEN_AUTOMATICO)
                .detalle("correspondencia", String.valueOf(trabajo.correspondenciaId()))
                .detalle("adjunto", String.valueOf(trabajo.adjuntoId()))
                .detalle("paginas", String.valueOf(resultado.paginas()))
                .detalle("segmentos", String.valueOf(resultado.segmentos().size()))
                .construir());
      }
    });
  }

  void fallar(long id, String codigo, String mensaje) {
    try {
      transaccion.executeWithoutResult(estado -> {
        if (repositorio.fallar(id, codigo, mensaje, reloj.instant())) {
          auditoria.registrar(
              EventoAuditoria.de(AccionAuditoria.OCR_FALLIDO, ResultadoAuditoria.FALLO)
                  .entidad("ocr_procesamiento", id)
                  .detalle("origen", ORIGEN_AUTOMATICO)
                  .detalle("codigo", codigo)
                  .construir());
        }
      });
    } catch (RuntimeException e) {
      // Si ni siquiera se puede registrar la falla, el siguiente arranque lo marcará interrumpido.
      LOG.error("No se pudo registrar la falla del procesamiento OCR {}", id, e);
    }
  }

  /** Sin cola durable (DEC-T-003): lo que quedó sin terminar se informa como interrumpido. */
  @EventListener(ApplicationReadyEvent.class)
  public void interrumpirPendientes() {
    List<Long> interrumpidos =
        transaccion.execute(estado -> {
          List<Long> ids =
              repositorio.interrumpirPendientes(
                  "El procesamiento se interrumpió por un reinicio del sistema. Puede volver a"
                      + " procesar el documento.",
                  reloj.instant());
          for (Long id : ids) {
            auditoria.registrar(
                EventoAuditoria.de(AccionAuditoria.OCR_FALLIDO, ResultadoAuditoria.FALLO)
                    .entidad("ocr_procesamiento", id)
                    .detalle("origen", ORIGEN_AUTOMATICO)
                    .detalle("codigo", "INTERRUMPIDO")
                    .construir());
          }
          return ids;
        });
    if (interrumpidos != null && !interrumpidos.isEmpty()) {
      LOG.warn("Procesamientos OCR interrumpidos por el reinicio: {}", interrumpidos.size());
    }
  }

  private static void borrar(Path copia) {
    if (copia == null) {
      return;
    }
    try {
      Files.deleteIfExists(copia);
    } catch (IOException e) {
      LOG.warn("No se pudo borrar una copia de trabajo temporal del OCR", e);
    }
  }
}
