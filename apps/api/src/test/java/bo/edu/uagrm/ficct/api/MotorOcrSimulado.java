package bo.edu.uagrm.ficct.api;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Motor OCR simulado para las pruebas de la API: registra qué copia recibió, puede alterarla (para
 * probar que el original no cambia), fallar o esperar a que la prueba lo libere. Texto ficticio.
 */
final class MotorOcrSimulado implements MotorOcr {

  @FunctionalInterface
  interface Comportamiento {
    Resultado ejecutar(Path copia) throws FalloOcr;
  }

  record Recibido(Path ruta, byte[] contenido, FormatoDocumento formato) {}

  static final String TEXTO_PREDETERMINADO =
      "Resolución ficticia de la Dirección\nSegunda línea con palabra pendientexyz";

  final List<Recibido> recibidos = new CopyOnWriteArrayList<>();
  private volatile Comportamiento comportamiento = MotorOcrSimulado::predeterminado;
  private volatile CountDownLatch espera;

  static Resultado predeterminado(Path copia) {
    return new Resultado(
        "motor-simulado 1.0",
        1,
        TEXTO_PREDETERMINADO,
        List.of(
            new Segmento(1, 1, "Resolución ficticia de la Dirección", new BigDecimal("91.50")),
            new Segmento(1, 2, "Segunda línea con palabra pendientexyz", new BigDecimal("42.25")),
            new Segmento(1, 3, "línea sin confianza", null)));
  }

  private volatile List<PaginaLeida> posiciones = List.of();

  void responderPosiciones(List<PaginaLeida> paginas) {
    this.posiciones = paginas;
  }

  @Override
  public List<PaginaLeida> posiciones(Path copiaTrabajo, FormatoDocumento formato) {
    return posiciones;
  }

  private volatile List<PaginaTabla> tablas = List.of();

  void responderTablas(List<PaginaTabla> paginas) {
    this.tablas = paginas;
  }

  @Override
  public List<PaginaTabla> tablas(Path copiaTrabajo, FormatoDocumento formato) {
    return tablas;
  }

  void comportarse(Comportamiento nuevo) {
    this.comportamiento = nuevo;
  }

  /** El siguiente procesamiento espera hasta {@link #liberar()}. */
  void retener() {
    this.espera = new CountDownLatch(1);
  }

  void liberar() {
    CountDownLatch actual = espera;
    if (actual != null) {
      actual.countDown();
    }
  }

  void reiniciar() {
    recibidos.clear();
    comportamiento = MotorOcrSimulado::predeterminado;
    liberar();
    espera = null;
  }

  @Override
  public Resultado extraer(Path copiaTrabajo, FormatoDocumento formato) throws FalloOcr {
    try {
      recibidos.add(new Recibido(copiaTrabajo, Files.readAllBytes(copiaTrabajo), formato));
      CountDownLatch actual = espera;
      if (actual != null && !actual.await(10, TimeUnit.SECONDS)) {
        throw new FalloOcr("TIEMPO_AGOTADO", "Prueba: el motor simulado no fue liberado.");
      }
      Resultado resultado = comportamiento.ejecutar(copiaTrabajo);
      // El motor puede escribir sobre su copia: el original no debe verse afectado.
      Files.write(copiaTrabajo, "copia alterada por el motor".getBytes(StandardCharsets.UTF_8));
      return resultado;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new FalloOcr("INTERRUMPIDO", "Prueba interrumpida");
    }
  }
}
