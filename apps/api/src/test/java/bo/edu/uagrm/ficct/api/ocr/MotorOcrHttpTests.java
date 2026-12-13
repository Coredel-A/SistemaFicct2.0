package bo.edu.uagrm.ficct.api.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

/** Cliente del servicio OCR contra un servidor HTTP local simulado (sin Tesseract ni red). */
class MotorOcrHttpTests {

  private static final String TOKEN = "token-ficticio-de-pruebas-0001";

  @TempDir Path temporal;
  private HttpServer servidor;
  private final AtomicReference<String> tokenRecibido = new AtomicReference<>();
  private final AtomicReference<String> tipoRecibido = new AtomicReference<>();
  private final AtomicReference<byte[]> cuerpoRecibido = new AtomicReference<>();
  private final AtomicReference<String> rutaRecibida = new AtomicReference<>();
  private volatile int estado = 200;
  private volatile String respuesta = "{}";

  @BeforeEach
  void iniciar() throws IOException {
    servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    servidor.createContext(
        "/v1/",
        intercambio -> {
          rutaRecibida.set(intercambio.getRequestURI().getPath());
          tokenRecibido.set(intercambio.getRequestHeaders().getFirst("X-Token-Servicio"));
          tipoRecibido.set(intercambio.getRequestHeaders().getFirst("Content-Type"));
          cuerpoRecibido.set(intercambio.getRequestBody().readAllBytes());
          byte[] cuerpo = respuesta.getBytes(StandardCharsets.UTF_8);
          intercambio.sendResponseHeaders(estado, cuerpo.length);
          intercambio.getResponseBody().write(cuerpo);
          intercambio.close();
        });
    servidor.start();
  }

  @AfterEach
  void detener() {
    servidor.stop(0);
  }

  private MotorOcrHttp motor(String url) {
    return new MotorOcrHttp(
        new PropiedadesOcr(true, url, TOKEN, Duration.ofSeconds(5)), JsonMapper.builder().build());
  }

  private MotorOcrHttp motor() {
    return motor("http://127.0.0.1:" + servidor.getAddress().getPort());
  }

  private Path copia() throws IOException {
    return Files.write(temporal.resolve("copia.tmp"), new byte[] {1, 2, 3});
  }

  @Test
  void envia_la_copia_con_su_tipo_y_el_token_y_lee_el_resultado() throws Exception {
    respuesta =
        """
        {"motor":"tesseract 5.5.0","idioma":"spa","paginas":2,"texto":"Oficio ficticio",
         "segmentos":[{"pagina":1,"orden":1,"texto":"Oficio ficticio","confianza":88.5},
                      {"pagina":2,"orden":1,"texto":"Sin confianza","confianza":null}]}
        """;
    MotorOcr.Resultado resultado = motor().extraer(copia(), FormatoDocumento.PDF);

    assertThat(tokenRecibido.get()).isEqualTo(TOKEN);
    assertThat(tipoRecibido.get()).isEqualTo("application/pdf");
    assertThat(cuerpoRecibido.get()).containsExactly(1, 2, 3);
    assertThat(resultado.motor()).isEqualTo("tesseract 5.5.0");
    assertThat(resultado.paginas()).isEqualTo(2);
    assertThat(resultado.texto()).isEqualTo("Oficio ficticio");
    assertThat(resultado.segmentos()).hasSize(2);
    assertThat(resultado.segmentos().get(0).confianza()).isEqualByComparingTo("88.5");
    assertThat(resultado.segmentos().get(1).confianza()).isNull();
  }

  @Test
  void lee_las_posiciones_de_palabras_y_recuadros() throws Exception {
    respuesta =
        """
        {"motor":"tesseract 5.5.0","paginas":1,"contenido":[{"ancho":100,"alto":50,
         "palabras":[{"texto":"FIC110","x":10,"y":4,"ancho":30,"alto":8}],
         "recuadros":[{"texto":"Materia ficticia","x":1,"y":2,"ancho":3,"alto":4}]}]}
        """;
    var paginas = motor().posiciones(copia(), FormatoDocumento.PNG);

    assertThat(rutaRecibida.get()).isEqualTo("/v1/posiciones");
    assertThat(paginas).hasSize(1);
    assertThat(paginas.getFirst().palabras())
        .containsExactly(new MotorOcr.Trozo("FIC110", 10, 4, 30, 8));
    assertThat(paginas.getFirst().recuadros().getFirst().texto()).isEqualTo("Materia ficticia");
  }

  @Test
  void lee_las_celdas_de_las_tablas() throws Exception {
    respuesta =
        """
        {"motor":"tesseract 5.5.0","paginas":1,"contenido":[{"digital":true,"ancho":100,"alto":50,
         "palabras":[{"texto":"Meta","x":10,"y":4,"ancho":30,"alto":8}],
         "celdas":[{"texto":"Meta ficticia","x":1,"y":2,"ancho":3,"alto":4}]}]}
        """;
    var paginas = motor().tablas(copia(), FormatoDocumento.PDF);

    assertThat(rutaRecibida.get()).isEqualTo("/v1/tablas");
    assertThat(paginas.getFirst().digital()).isTrue();
    assertThat(paginas.getFirst().celdas())
        .containsExactly(new MotorOcr.Trozo("Meta ficticia", 1, 2, 3, 4));
  }

  @Test
  void los_errores_del_servicio_se_traducen_a_codigos_estables() throws Exception {
    estado = 422;
    respuesta = "{\"codigo\":\"DOCUMENTO_ILEGIBLE\",\"mensaje\":\"x\"}";
    assertThatThrownBy(() -> motor().extraer(copia(), FormatoDocumento.PNG))
        .isInstanceOfSatisfying(
            MotorOcr.FalloOcr.class, f -> assertThat(f.codigo()).isEqualTo("DOCUMENTO_ILEGIBLE"));

    estado = 401;
    respuesta = "{\"codigo\":\"NO_AUTORIZADO\",\"mensaje\":\"x\"}";
    assertThatThrownBy(() -> motor().extraer(copia(), FormatoDocumento.PNG))
        .isInstanceOfSatisfying(
            MotorOcr.FalloOcr.class, f -> assertThat(f.codigo()).isEqualTo("MOTOR_NO_DISPONIBLE"));

    estado = 502;
    respuesta = "<html>proxy</html>";
    assertThatThrownBy(() -> motor().extraer(copia(), FormatoDocumento.PNG))
        .isInstanceOfSatisfying(
            MotorOcr.FalloOcr.class, f -> assertThat(f.codigo()).isEqualTo("ERROR_MOTOR"));

    estado = 200;
    respuesta = "no es json";
    assertThatThrownBy(() -> motor().extraer(copia(), FormatoDocumento.PNG))
        .isInstanceOfSatisfying(
            MotorOcr.FalloOcr.class, f -> assertThat(f.codigo()).isEqualTo("RESPUESTA_INVALIDA"));
  }

  @Test
  void sin_servicio_el_motor_no_esta_disponible() throws Exception {
    int puertoLibre;
    try (ServerSocket socket = new ServerSocket(0)) {
      puertoLibre = socket.getLocalPort();
    }
    assertThatThrownBy(
            () -> motor("http://127.0.0.1:" + puertoLibre).extraer(copia(), FormatoDocumento.PNG))
        .isInstanceOfSatisfying(
            MotorOcr.FalloOcr.class, f -> assertThat(f.codigo()).isEqualTo("MOTOR_NO_DISPONIBLE"));
  }

  @Test
  void habilitado_sin_token_no_arranca() {
    assertThatThrownBy(() -> new PropiedadesOcr(true, "http://x", "", Duration.ofSeconds(1)))
        .isInstanceOf(IllegalStateException.class);
  }
}
