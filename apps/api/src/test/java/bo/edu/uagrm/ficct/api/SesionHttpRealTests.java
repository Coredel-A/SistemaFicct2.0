package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Flujo completo sobre HTTP real (servidor embebido): cookie CSRF, inicio de sesión, atributos de
 * la cookie de sesión y cierre de sesión. Es el mismo recorrido que realiza la interfaz web.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    properties = "ficct.contrasena.coste-bcrypt=4")
class SesionHttpRealTests {

  private static final String CONTRASENA = "Prueba-ficticia-2026!";

  private final HttpClient cliente = HttpClient.newHttpClient();

  @LocalServerPort private int puerto;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private PasswordEncoder codificador;

  private URI uri(String ruta) {
    return URI.create("http://localhost:" + puerto + ruta);
  }

  private static Optional<String> cookie(HttpResponse<?> respuesta, String nombre) {
    return respuesta.headers().allValues("Set-Cookie").stream()
        .filter(c -> c.startsWith(nombre + "="))
        .filter(c -> !c.startsWith(nombre + "=;"))
        .findFirst();
  }

  private static String valor(String setCookie) {
    return setCookie.substring(setCookie.indexOf('=') + 1, setCookie.indexOf(';'));
  }

  private HttpResponse<String> obtenerCsrf(String cookieSesion) throws Exception {
    HttpRequest.Builder peticion = HttpRequest.newBuilder(uri("/api/auth/csrf")).GET();
    if (cookieSesion != null) {
      peticion.header("Cookie", cookieSesion);
    }
    return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void flujoCompletoConCookiesSegurasYCsrf() throws Exception {
    jdbc.update(
        "INSERT INTO usuarios (nombre_usuario, nombre_completo, perfil, hash_contrasena, activo,"
            + " creado_en) VALUES ('secretaria-http', 'Persona ficticia', 'SECRETARIA', ?, TRUE,"
            + " now())",
        codificador.encode(CONTRASENA));

    // 1. Cookie CSRF legible por la interfaz (no HttpOnly).
    HttpResponse<String> csrf = obtenerCsrf(null);
    assertThat(csrf.statusCode()).isEqualTo(204);
    String cookieCsrf = cookie(csrf, "XSRF-TOKEN").orElseThrow();
    assertThat(cookieCsrf).doesNotContainIgnoringCase("HttpOnly");
    String token = valor(cookieCsrf);

    // 2. Inicio de sesión con el token: cookie de sesión HttpOnly, Secure y SameSite=Strict.
    HttpResponse<String> login =
        cliente.send(
            HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .header("Cookie", "XSRF-TOKEN=" + token)
                .header("X-XSRF-TOKEN", token)
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        "{\"nombreUsuario\":\"secretaria-http\",\"contrasena\":\""
                            + CONTRASENA
                            + "\"}"))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(login.statusCode()).isEqualTo(200);
    String cookieSesion = cookie(login, "FICCT_SESION").orElseThrow();
    assertThat(cookieSesion)
        .containsIgnoringCase("HttpOnly")
        .containsIgnoringCase("Secure")
        .containsIgnoringCase("SameSite=Strict");
    assertThat(login.body()).doesNotContain(CONTRASENA);
    String sesion = "FICCT_SESION=" + valor(cookieSesion);

    // 3. Consulta de la sesión.
    HttpResponse<String> consulta =
        cliente.send(
            HttpRequest.newBuilder(uri("/api/auth/sesion")).header("Cookie", sesion).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(consulta.statusCode()).isEqualTo(200);
    assertThat(consulta.body()).contains("\"perfil\":\"SECRETARIA\"");

    // 4. Cierre de sesión con un token CSRF nuevo; luego la sesión ya no sirve.
    String tokenNuevo = valor(cookie(obtenerCsrf(sesion), "XSRF-TOKEN").orElseThrow());
    HttpResponse<String> logout =
        cliente.send(
            HttpRequest.newBuilder(uri("/api/auth/logout"))
                .header("Cookie", sesion + "; XSRF-TOKEN=" + tokenNuevo)
                .header("X-XSRF-TOKEN", tokenNuevo)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(logout.statusCode()).isEqualTo(204);

    HttpResponse<String> despues =
        cliente.send(
            HttpRequest.newBuilder(uri("/api/auth/sesion")).header("Cookie", sesion).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(despues.statusCode()).isEqualTo(401);
  }

  @Test
  void sinTokenCsrfNoSePuedeIniciarSesion() throws Exception {
    HttpResponse<String> login =
        cliente.send(
            HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        "{\"nombreUsuario\":\"x\",\"contrasena\":\"y\"}"))
                .build(),
            HttpResponse.BodyHandlers.ofString());

    assertThat(login.statusCode()).isEqualTo(403);
    assertThat(login.body()).contains("CSRF_INVALIDO");
    assertThat(List.of(login.headers().allValues("Set-Cookie").toArray()))
        .noneMatch(c -> c.toString().startsWith("FICCT_SESION="));
  }
}
