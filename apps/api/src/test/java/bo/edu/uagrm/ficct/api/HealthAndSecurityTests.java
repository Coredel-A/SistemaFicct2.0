package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** Incremento 0: health check disponible con base de datos real y todo lo demás denegado. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class HealthAndSecurityTests {

  private final HttpClient client = HttpClient.newHttpClient();

  @LocalServerPort private int port;

  private HttpResponse<String> get(String path) throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void healthIsPublicAndUpWithDatabase() throws Exception {
    HttpResponse<String> response = get("/actuator/health");

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).contains("\"status\":\"UP\"");
  }

  @Test
  void healthDoesNotExposeComponentDetails() throws Exception {
    HttpResponse<String> response = get("/actuator/health");

    assertThat(response.body()).doesNotContain("components").doesNotContain("db");
  }

  @Test
  void readinessProbeIsAvailable() throws Exception {
    assertThat(get("/actuator/health/readiness").statusCode()).isEqualTo(200);
  }

  @Test
  void otherActuatorEndpointsAreNotReachable() throws Exception {
    assertThat(get("/actuator/env").statusCode()).isIn(401, 403, 404);
    assertThat(get("/actuator/beans").statusCode()).isIn(401, 403, 404);
  }

  @Test
  void anyOtherRequestIsDeniedWithoutAccounts() throws Exception {
    assertThat(get("/api/cualquier-recurso").statusCode()).isIn(401, 403);
    assertThat(get("/login").statusCode()).isIn(401, 403);
  }
}
