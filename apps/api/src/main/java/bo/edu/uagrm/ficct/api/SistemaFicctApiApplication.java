package bo.edu.uagrm.ficct.api;

import bo.edu.uagrm.ficct.api.cuentas.ArranqueDirector;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SistemaFicctApiApplication {

  public static void main(String[] args) {
    if (ArranqueDirector.solicitado(args)) {
      System.exit(ArranqueDirector.ejecutar(SistemaFicctApiApplication.class, args));
    }
    SpringApplication.run(SistemaFicctApiApplication.class, args);
  }
}
