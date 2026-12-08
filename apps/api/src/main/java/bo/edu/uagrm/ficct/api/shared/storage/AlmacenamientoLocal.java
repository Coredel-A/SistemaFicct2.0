package bo.edu.uagrm.ficct.api.shared.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Implementación de {@link DocumentStorage} sobre un directorio local o volumen (ADR-012).
 *
 * <p>Cada archivo se guarda una sola vez bajo una clave aleatoria, sin sobrescribir ni borrar
 * (DEC-T-002). El nombre original no se usa en la ruta. Respaldos cifrados, retención y
 * restauración de este directorio están pendientes de aprobación antes de producción.
 */
@Component
public class AlmacenamientoLocal implements DocumentStorage {

  private static final Pattern CLAVE = Pattern.compile("^[0-9a-f]{2}/[0-9a-f-]{36}$");

  private final Path raiz;

  public AlmacenamientoLocal(@Value("${ficct.almacenamiento.directorio}") String directorio) {
    // Se recibe como texto: la conversión de Spring a Path trata el valor como recurso y rechaza
    // rutas relativas con "..".
    this.raiz = Path.of(directorio).toAbsolutePath().normalize();
  }

  @Override
  public String store(InputStream content, String originalFilename, String contentType) {
    String id = UUID.randomUUID().toString();
    String clave = id.substring(0, 2) + "/" + id;
    Path destino = resolver(clave);
    try {
      Files.createDirectories(destino.getParent());
      Path temporal = Files.createTempFile(destino.getParent(), ".carga-", ".tmp");
      try {
        Files.copy(content, temporal, StandardCopyOption.REPLACE_EXISTING);
        // La clave es un UUID nuevo: el destino no existe y nada se sobrescribe.
        Files.move(temporal, destino, StandardCopyOption.ATOMIC_MOVE);
      } finally {
        Files.deleteIfExists(temporal);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("No se pudo guardar el archivo en el almacenamiento", e);
    }
    return clave;
  }

  @Override
  public Optional<InputStream> retrieve(String key) {
    if (!exists(key)) {
      return Optional.empty();
    }
    try {
      return Optional.of(Files.newInputStream(resolver(key)));
    } catch (IOException e) {
      throw new UncheckedIOException("No se pudo leer el archivo del almacenamiento", e);
    }
  }

  @Override
  public boolean exists(String key) {
    return key != null && CLAVE.matcher(key).matches() && Files.isRegularFile(resolver(key));
  }

  private Path resolver(String clave) {
    Path ruta = raiz.resolve(clave).normalize();
    if (!ruta.startsWith(raiz)) {
      throw new IllegalArgumentException("Clave de almacenamiento no válida");
    }
    return ruta;
  }
}
