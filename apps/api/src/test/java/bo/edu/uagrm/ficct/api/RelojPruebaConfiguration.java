package bo.edu.uagrm.ficct.api;

import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
class RelojPruebaConfiguration {

  @Bean
  @Primary
  RelojAjustable relojAjustable() {
    return new RelojAjustable(Instant.now());
  }
}
