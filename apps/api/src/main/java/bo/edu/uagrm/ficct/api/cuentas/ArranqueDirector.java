package bo.edu.uagrm.ficct.api.cuentas;

import java.io.Console;
import java.io.PrintStream;
import java.util.Arrays;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

/**
 * Procedimiento de línea de comandos para crear la primera cuenta Director, sin servidor web.
 *
 * <pre>
 * java -jar target/api-*.jar --arranque-director \
 *      --ficct.arranque-director.usuario=director \
 *      --ficct.arranque-director.nombre-completo="Nombre Apellido"
 * </pre>
 *
 * <p>La contraseña se pide por consola sin mostrarla (dos veces). Solo en entornos sin consola se
 * acepta la variable de entorno {@value #VARIABLE_CONTRASENA}, que debe eliminarse después. La
 * contraseña nunca se escribe en logs ni en la bitácora.
 */
public final class ArranqueDirector {

  public static final String ARGUMENTO = "--arranque-director";
  static final String VARIABLE_CONTRASENA = "FICCT_ARRANQUE_DIRECTOR_CONTRASENA";

  private ArranqueDirector() {}

  public static boolean solicitado(String[] args) {
    return Arrays.asList(args).contains(ARGUMENTO);
  }

  /** Ejecuta el procedimiento y devuelve el código de salida del proceso. */
  public static int ejecutar(Class<?> aplicacion, String[] args) {
    PrintStream salida = System.out;
    ConfigurableApplicationContext contexto =
        new SpringApplicationBuilder(aplicacion).web(WebApplicationType.NONE).run(args);
    int codigo = 1;
    try {
      Environment entorno = contexto.getEnvironment();
      String usuario = entorno.getProperty("ficct.arranque-director.usuario");
      String nombreCompleto = entorno.getProperty("ficct.arranque-director.nombre-completo");
      if (usuario == null || nombreCompleto == null) {
        salida.println(
            "Indique --ficct.arranque-director.usuario y --ficct.arranque-director.nombre-completo.");
        return terminar(contexto, 2);
      }
      String contrasena = leerContrasena(salida);
      if (contrasena == null) {
        return terminar(contexto, 2);
      }
      long id =
          contexto
              .getBean(ArranqueDirectorService.class)
              .crearPrimerDirector(usuario, nombreCompleto, contrasena);
      salida.println(
          "Cuenta Director creada (id " + id + "). El procedimiento ya no podrá repetirse.");
      codigo = 0;
    } catch (CuentaException e) {
      salida.println("No se creó la cuenta: " + e.getMessage());
      e.detalles().forEach(d -> salida.println(" - " + d));
      codigo = 1;
    }
    return terminar(contexto, codigo);
  }

  private static String leerContrasena(PrintStream salida) {
    Console consola = System.console();
    if (consola != null) {
      char[] primera = consola.readPassword("Contraseña del Director: ");
      char[] segunda = consola.readPassword("Repita la contraseña: ");
      try {
        if (primera == null || segunda == null || !Arrays.equals(primera, segunda)) {
          salida.println("Las contraseñas no coinciden.");
          return null;
        }
        return new String(primera);
      } finally {
        if (primera != null) {
          Arrays.fill(primera, '\0');
        }
        if (segunda != null) {
          Arrays.fill(segunda, '\0');
        }
      }
    }
    String desdeEntorno = System.getenv(VARIABLE_CONTRASENA);
    if (desdeEntorno == null || desdeEntorno.isEmpty()) {
      salida.println(
          "No hay consola interactiva. Ejecute el comando en una terminal o defina temporalmente "
              + VARIABLE_CONTRASENA
              + ".");
      return null;
    }
    return desdeEntorno;
  }

  private static int terminar(ConfigurableApplicationContext contexto, int codigo) {
    return SpringApplication.exit(contexto, () -> codigo);
  }
}
