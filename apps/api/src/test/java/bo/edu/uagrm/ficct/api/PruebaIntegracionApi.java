package bo.edu.uagrm.ficct.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base de pruebas de integración contra PostgreSQL real (Testcontainers) con MockMvc. Usa datos
 * ficticios generados en cada prueba; no hay cuentas ni contraseñas reales.
 */
@SpringBootTest(
    properties = {
      "ficct.contrasena.coste-bcrypt=4",
      // Adjuntos: carga habilitada y límites pequeños para probar los rechazos sin archivos
      // grandes.
      "ficct.adjuntos.carga-habilitada=true",
      "ficct.adjuntos.tamano-maximo=64KB",
      "ficct.adjuntos.total-maximo-por-registro=160KB",
      // Malla sin restricción de carrera ni plan: las pruebas usan carreras ficticias aisladas. La
      // restricción se prueba en AlcanceMallaTests.
      "ficct.malla.carrera-codigo="
    })
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, RelojPruebaConfiguration.class})
abstract class PruebaIntegracionApi {

  /** Directorio de almacenamiento de adjuntos propio de la ejecución de pruebas. */
  static final Path ALMACENAMIENTO;

  static {
    try {
      ALMACENAMIENTO = Files.createTempDirectory("ficct-pruebas-almacenamiento-");
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @DynamicPropertySource
  static void almacenamiento(DynamicPropertyRegistry registro) {
    registro.add("ficct.almacenamiento.directorio", ALMACENAMIENTO::toString);
  }

  /** Contraseña ficticia solo para pruebas. */
  static final String CONTRASENA = "Prueba-ficticia-2026!";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired PasswordEncoder codificador;
  @Autowired JsonMapper json;
  @Autowired RelojAjustable reloj;

  /** Inserta una cuenta de prueba directamente (sin pasar por la API) y devuelve su id. */
  long crearUsuario(String nombreUsuario, Perfil perfil) {
    return jdbc.queryForObject(
        """
        INSERT INTO usuarios (nombre_usuario, nombre_completo, perfil, hash_contrasena, activo, creado_en)
        VALUES (?, ?, ?, ?, TRUE, now()) RETURNING id
        """,
        Long.class,
        nombreUsuario,
        "Persona ficticia " + nombreUsuario,
        perfil.name(),
        codificador.encode(CONTRASENA));
  }

  static String nombreUnico(String prefijo) {
    return prefijo + "-" + UUID.randomUUID().toString().substring(0, 8);
  }

  /**
   * Datos ficticios de un oficio con los campos mínimos provisionales de su dirección (recibido:
   * asunto, fecha de recepción y remitente; emitido: asunto, fecha de emisión y destinatario).
   */
  static Map<String, Object> oficioMinimo(String tipo, String asunto) {
    Map<String, Object> datos = new java.util.HashMap<>();
    datos.put("tipo", tipo);
    datos.put("asunto", asunto);
    if ("RECIBIDA".equals(tipo)) {
      datos.put("fechaRecepcion", "2026-12-02");
      datos.put("remitente", "Unidad ficticia de origen");
    } else {
      datos.put("fechaEmision", "2026-12-02");
      datos.put("destinatario", "Unidad ficticia de destino");
    }
    return datos;
  }

  /** Abre una temporada amplia del trámite y periodo, si no existe, para poder registrar. */
  void abrirTemporada(String tipoTramite, String periodo) {
    if (jdbc.queryForObject("SELECT count(*) FROM usuarios", Long.class) == 0) {
      crearUsuario(nombreUnico("temporadas"), Perfil.COORDINACION);
    }
    int nueva =
        jdbc.update(
            """
            INSERT INTO temporada_tramite (tipo_tramite, periodo, creado_en, creado_por_id)
            SELECT ?, ?, now(), min(id) FROM usuarios
            ON CONFLICT (tipo_tramite, periodo) DO NOTHING
            """,
            tipoTramite,
            periodo);
    if (nueva == 1) {
      jdbc.update(
          """
          INSERT INTO ventana_recepcion (periodo, tipo_tramite, clase, desde, hasta,
            registrado_en, registrado_por_id)
          SELECT ?, ?, 'APERTURA', '2000-01-01', '2100-12-31', now(), min(id) FROM usuarios
          """,
          periodo,
          tipoTramite);
    }
  }

  String cuerpo(Map<String, ?> valores) {
    return json.writeValueAsString(valores);
  }

  MvcResult intentarInicio(String nombreUsuario, String contrasena) throws Exception {
    return mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("nombreUsuario", nombreUsuario, "contrasena", contrasena))))
        .andReturn();
  }

  /** Inicia sesión y devuelve la sesión creada por el servidor. */
  MockHttpSession iniciarSesion(String nombreUsuario) throws Exception {
    MvcResult resultado =
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        cuerpo(Map.of("nombreUsuario", nombreUsuario, "contrasena", CONTRASENA))))
            .andExpect(status().isOk())
            .andReturn();
    return (MockHttpSession) resultado.getRequest().getSession(false);
  }

  MockHttpSession sesionDe(Perfil perfil) throws Exception {
    String nombre = nombreUnico(perfil.name().toLowerCase());
    crearUsuario(nombre, perfil);
    return iniciarSesion(nombre);
  }

  List<Map<String, Object>> auditoriaDe(String accion, Object entidadOActorId) {
    return jdbc.queryForList(
        """
        SELECT * FROM bitacora_auditoria
        WHERE accion = ? AND (actor_id = ? OR entidad_id = ?)
        ORDER BY id
        """,
        accion,
        entidadOActorId instanceof Number n ? n.longValue() : null,
        String.valueOf(entidadOActorId));
  }

  /** Eventos de una acción sobre un registro de correspondencia (sin mezclar ids de actores). */
  List<Map<String, Object>> auditoriaDeCorrespondencia(String accion, long correspondenciaId) {
    return jdbc.queryForList(
        """
        SELECT * FROM bitacora_auditoria
        WHERE accion = ? AND entidad = 'correspondencia' AND entidad_id = ?
        ORDER BY id
        """,
        accion,
        String.valueOf(correspondenciaId));
  }

  /** Eventos de una acción sobre una entidad concreta (por ejemplo, una solicitud). */
  List<Map<String, Object>> auditoriaDeEntidad(String accion, String entidad, Object entidadId) {
    return jdbc.queryForList(
        """
        SELECT * FROM bitacora_auditoria
        WHERE accion = ? AND entidad = ? AND entidad_id = ?
        ORDER BY id
        """,
        accion,
        entidad,
        String.valueOf(entidadId));
  }

  /** Concatena todas las columnas de la bitácora para comprobar que no contiene un texto. */
  String bitacoraCompleta() {
    return String.join(
        "\n",
        jdbc.queryForList(
            "SELECT concat_ws('|', actor_nombre_usuario, accion, resultado, entidad, entidad_id,"
                + " direccion_ip, detalle::text) FROM bitacora_auditoria",
            String.class));
  }
}
