package bo.edu.uagrm.ficct.api;

import org.springframework.boot.SpringApplication;

public class TestSistemaFicctApiApplication {

  public static void main(String[] args) {
    SpringApplication.from(SistemaFicctApiApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}
