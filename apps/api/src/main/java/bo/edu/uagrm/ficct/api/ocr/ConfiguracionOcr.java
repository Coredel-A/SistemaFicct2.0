package bo.edu.uagrm.ficct.api.ocr;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Motor y ejecutor del OCR. El ejecutor en proceso con cola acotada es la opción
 * <strong>provisional</strong> mientras no se elija una cola durable (DEC-T-003): el estado queda
 * en la base de datos y un reinicio marca los trabajos en curso como interrumpidos.
 */
@Configuration
public class ConfiguracionOcr {

  /** Nombre del ejecutor de trabajos OCR. */
  public static final String EJECUTOR = "tareasOcr";

  @Bean
  MotorOcr motorOcr(PropiedadesOcr propiedades, JsonMapper json) {
    return new MotorOcrHttp(propiedades, json);
  }

  @Bean(name = EJECUTOR)
  ThreadPoolTaskExecutor tareasOcr(
      @Value("${ficct.ocr.hilos}") int hilos, @Value("${ficct.ocr.capacidad-cola}") int cola) {
    ThreadPoolTaskExecutor ejecutor = new ThreadPoolTaskExecutor();
    ejecutor.setThreadNamePrefix("ocr-");
    ejecutor.setCorePoolSize(hilos);
    ejecutor.setMaxPoolSize(hilos);
    ejecutor.setQueueCapacity(cola);
    // Al detener la API no se espera a los trabajos: quedan PENDIENTE/EN_PROCESO y el siguiente
    // arranque los marca como interrumpidos.
    ejecutor.setWaitForTasksToCompleteOnShutdown(false);
    return ejecutor;
  }
}
