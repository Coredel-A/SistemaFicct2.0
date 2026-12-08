package bo.edu.uagrm.ficct.api.shared.storage;

import java.io.InputStream;
import java.util.Optional;

/**
 * Puerto de almacenamiento de archivos (ADR-006 / ADR-012).
 *
 * <p>Los archivos no se guardan en la base de datos; allí solo se guardan metadatos y la clave
 * devuelta por {@link #store}. El acceso a los archivos pasa siempre por el backend.
 *
 * <p>Desde el Incremento 2 la implementación es {@link AlmacenamientoLocal} (directorio local o
 * volumen). Los formatos y límites de DEC-T-002 son propuestas revisables; retención, respaldos y
 * restauración siguen pendientes y la carga está deshabilitada por defecto (RNF-18).
 */
public interface DocumentStorage {

  /**
   * Guarda el contenido sin modificarlo y devuelve una clave opaca para recuperarlo.
   *
   * @param content contenido del archivo; quien llama es responsable de cerrarlo
   * @param originalFilename nombre original, solo como referencia
   * @param contentType tipo MIME declarado
   * @return clave opaca e independiente del proveedor
   */
  String store(InputStream content, String originalFilename, String contentType);

  /** Abre el contenido almacenado bajo la clave, si existe. Quien llama debe cerrar el flujo. */
  Optional<InputStream> retrieve(String key);

  /** Indica si existe contenido almacenado bajo la clave. */
  boolean exists(String key);
}
