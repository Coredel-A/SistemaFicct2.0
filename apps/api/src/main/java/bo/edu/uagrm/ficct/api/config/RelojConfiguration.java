package bo.edu.uagrm.ficct.api.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Reloj inyectable: permite probar expiraciones de sesión sin esperar en tiempo real. */
@Configuration(proxyBeanMethods = false)
public class RelojConfiguration {

  @Bean
  Clock reloj() {
    return Clock.systemUTC();
  }
}
