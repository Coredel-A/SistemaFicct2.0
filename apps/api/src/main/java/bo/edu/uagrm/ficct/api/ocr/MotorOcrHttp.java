package bo.edu.uagrm.ficct.api.ocr;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente del servicio OCR local de {@code apps/ocr} (ADR-015). Envía solo la copia de trabajo, en
 * la red local, con el token compartido (provisional; ADR-001). No registra contenido ni texto.
 */
public class MotorOcrHttp implements MotorOcr {

  private static final Logger LOG = LoggerFactory.getLogger(MotorOcrHttp.class);

  static final String CABECERA_TOKEN = "X-Token-Servicio";

  /** Mensajes para la persona usuaria según el código del servicio. */
  private static final Map<String, String> MENSAJES =
      Map.of(
          "FORMATO_NO_ADMITIDO", "El servicio OCR no admite el formato de este documento.",
          "DOCUMENTO_ILEGIBLE",
              "No se pudo abrir el documento para leerlo (dañado, protegido o con un formato no"
                  + " reconocido).",
          "DEMASIADAS_PAGINAS",
              "El documento tiene más páginas de las que procesa el servicio OCR.",
          "ARCHIVO_DEMASIADO_GRANDE", "El documento supera el tamaño que procesa el servicio OCR.",
          "TIEMPO_AGOTADO", "El servicio OCR no terminó a tiempo.",
          "ERROR_MOTOR", "El motor OCR terminó con un error al procesar el documento.");

  record SegmentoServicio(int pagina, int orden, String texto, BigDecimal confianza) {}

  record RespuestaServicio(
      String motor, String idioma, int paginas, String texto, List<SegmentoServicio> segmentos) {}

  record PosicionesServicio(List<PaginaLeida> contenido) {}

  record TablasServicio(List<PaginaTabla> contenido) {}

  record ErrorServicio(String codigo, String mensaje) {}

  private final PropiedadesOcr propiedades;
  private final JsonMapper json;
  private final HttpClient cliente;

  public MotorOcrHttp(PropiedadesOcr propiedades, JsonMapper json) {
    this.propiedades = propiedades;
    this.json = json;
    this.cliente =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  @Override
  public Resultado extraer(Path copiaTrabajo, FormatoDocumento formato) throws FalloOcr {
    RespuestaServicio cuerpo = pedir("/v1/extraer", copiaTrabajo, formato, RespuestaServicio.class);
    List<Segmento> segmentos =
        cuerpo.segmentos() == null
            ? List.of()
            : cuerpo.segmentos().stream()
                .map(s -> new Segmento(s.pagina(), s.orden(), s.texto(), s.confianza()))
                .toList();
    return new Resultado(
        cuerpo.motor(), cuerpo.paginas(), cuerpo.texto() == null ? "" : cuerpo.texto(), segmentos);
  }

  @Override
  public List<PaginaLeida> posiciones(Path copiaTrabajo, FormatoDocumento formato) throws FalloOcr {
    return pedir("/v1/posiciones", copiaTrabajo, formato, PosicionesServicio.class).contenido();
  }

  @Override
  public List<PaginaTabla> tablas(Path copiaTrabajo, FormatoDocumento formato) throws FalloOcr {
    return pedir("/v1/tablas", copiaTrabajo, formato, TablasServicio.class).contenido();
  }

  private <T> T pedir(String ruta, Path copiaTrabajo, FormatoDocumento formato, Class<T> tipo)
      throws FalloOcr {
    HttpResponse<String> respuesta;
    try {
      HttpRequest peticion =
          HttpRequest.newBuilder(URI.create(propiedades.url() + ruta))
              .timeout(propiedades.tiempoMaximo())
              .header("Content-Type", formato.tipoContenido())
              .header(CABECERA_TOKEN, propiedades.token())
              .POST(HttpRequest.BodyPublishers.ofFile(copiaTrabajo))
              .build();
      respuesta =
          cliente.send(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (HttpConnectTimeoutException e) {
      throw noDisponible(e);
    } catch (HttpTimeoutException e) {
      throw new FalloOcr("TIEMPO_AGOTADO", MENSAJES.get("TIEMPO_AGOTADO"));
    } catch (IOException | IllegalArgumentException e) {
      throw noDisponible(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new FalloOcr("INTERRUMPIDO", "El procesamiento se interrumpió.");
    }

    if (respuesta.statusCode() != 200) {
      throw fallaDelServicio(respuesta);
    }
    try {
      return json.readValue(respuesta.body(), tipo);
    } catch (JacksonException e) {
      LOG.error("Respuesta no válida del servicio OCR (HTTP 200)");
      throw new FalloOcr("RESPUESTA_INVALIDA", "El servicio OCR devolvió una respuesta no válida.");
    }
  }

  private FalloOcr fallaDelServicio(HttpResponse<String> respuesta) {
    String codigo;
    try {
      ErrorServicio error = json.readValue(respuesta.body(), ErrorServicio.class);
      codigo = error.codigo();
    } catch (JacksonException e) {
      codigo = null;
    }
    if ("NO_AUTORIZADO".equals(codigo)) {
      LOG.error("El servicio OCR rechazó el token: revisar la configuración de ambos servicios");
      return new FalloOcr(
          "MOTOR_NO_DISPONIBLE",
          "El servicio OCR no aceptó la conexión. Comuníquese con soporte técnico.");
    }
    if (codigo != null && MENSAJES.containsKey(codigo)) {
      return new FalloOcr(codigo, MENSAJES.get(codigo));
    }
    LOG.error("El servicio OCR respondió HTTP {}", respuesta.statusCode());
    return new FalloOcr(
        "ERROR_MOTOR",
        "El servicio OCR respondió con un error (HTTP " + respuesta.statusCode() + ").");
  }

  private static FalloOcr noDisponible(Exception e) {
    LOG.warn("Servicio OCR no disponible: {}", e.getClass().getSimpleName());
    return new FalloOcr(
        "MOTOR_NO_DISPONIBLE",
        "El servicio OCR no está disponible. El documento y el registro siguen disponibles para la"
            + " gestión manual.");
  }
}
