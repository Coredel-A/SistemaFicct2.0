package bo.edu.uagrm.ficct.api;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/** Reloj de pruebas que solo avanza cuando la prueba lo indica. */
public class RelojAjustable extends Clock {

  private final AtomicReference<Instant> ahora;

  public RelojAjustable(Instant inicio) {
    this.ahora = new AtomicReference<>(inicio);
  }

  public void avanzar(Duration duracion) {
    ahora.updateAndGet(i -> i.plus(duracion));
  }

  @Override
  public Instant instant() {
    return ahora.get();
  }

  @Override
  public ZoneId getZone() {
    return ZoneOffset.UTC;
  }

  @Override
  public Clock withZone(ZoneId zone) {
    return this;
  }
}
