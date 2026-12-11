package bo.edu.uagrm.ficct.api.cartas;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.Contenido;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.ConsultaPaginada;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Cartas con que los estudiantes piden una mesa extraordinaria (MOD-07; RF-19, CU-19 parciales).
 * Guarda la carta, su fecha, y el nombre y registro para buscarla y preparar la lista que se envía
 * a CPD. No es un registro central de estudiantes, no verifica si corresponde la mesa ni inscribe.
 */
@Service
public class CartasMesa {

  public record NuevaCarta(
      @NotBlank @Size(max = 200) String estudianteNombre,
      @NotBlank @Size(max = 20) String estudianteRegistro,
      @NotNull LocalDate fecha) {}

  public record Carta(
      long id,
      String estudianteNombre,
      String estudianteRegistro,
      LocalDate fecha,
      Documento documento,
      Instant registradoEn,
      Persona registradoPor) {}

  private static final String CONSULTA =
      """
      SELECT c.*, d.nombre_original, d.tamano_bytes, u.nombre_completo
      FROM mesa_extraordinaria_carta c
      JOIN planificacion_documento d ON d.id = c.documento_id
      JOIN usuarios u ON u.id = c.registrado_por_id
      WHERE TRUE
      """;

  private static final String SIN_TILDES =
      "translate(lower(%s), 'áàäâéèëêíìïîóòöôúùüûñ', 'aaaaeeeeiiiioooouuuun')";

  private final NamedParameterJdbcTemplate jdbc;
  private final DocumentosPlanificacion documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  CartasMesa(
      NamedParameterJdbcTemplate jdbc,
      DocumentosPlanificacion documentos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.jdbc = jdbc;
    this.documentos = documentos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  @PreAuthorize("hasAuthority('PERM_CONSULTAR_CARTAS_MESA')")
  @Transactional(readOnly = true)
  public Pagina<Carta> listar(
      String texto, LocalDate desde, LocalDate hasta, int pagina, int tamano) {
    StringBuilder sql = new StringBuilder(CONSULTA);
    MapSqlParameterSource p = new MapSqlParameterSource();
    if (texto != null && !texto.isBlank()) {
      sql.append(" AND ((TRUE");
      String[] palabras = texto.strip().split("\\s+");
      for (int i = 0; i < palabras.length; i++) {
        sql.append(" AND ")
            .append(SIN_TILDES.formatted("c.estudiante_nombre"))
            .append(" LIKE ")
            .append(SIN_TILDES.formatted(":palabra" + i));
        p.addValue("palabra" + i, "%" + escapar(palabras[i]) + "%");
      }
      sql.append(") OR c.estudiante_registro ILIKE :registro)");
      p.addValue("registro", "%" + escapar(texto.strip()) + "%");
    }
    if (desde != null) {
      sql.append(" AND c.fecha >= :desde");
      p.addValue("desde", desde);
    }
    if (hasta != null) {
      sql.append(" AND c.fecha <= :hasta");
      p.addValue("hasta", hasta);
    }
    return ConsultaPaginada.ejecutar(
        jdbc,
        sql.toString(),
        " ORDER BY c.fecha DESC, c.id DESC",
        p,
        CartasMesa::carta,
        pagina,
        tamano);
  }

  @PreAuthorize("hasAuthority('PERM_REGISTRAR_CARTAS_MESA')")
  public Carta registrar(
      NuevaCarta s, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    ArchivoValidado archivo =
        documentos.validar(documento, "Adjunte la carta del estudiante en PDF.", actor, ip);
    try {
      return transaccion.execute(tx -> {
        Instant ahora = reloj.instant();
        Long id =
            jdbc.queryForObject(
                """
                INSERT INTO mesa_extraordinaria_carta (estudiante_nombre, estudiante_registro,
                  fecha, documento_id, registrado_en, registrado_por_id)
                VALUES (:nombre, :registro, :fecha, :documento, :ahora, :actor)
                RETURNING id
                """,
                new MapSqlParameterSource()
                    .addValue("nombre", s.estudianteNombre().strip())
                    .addValue("registro", s.estudianteRegistro().strip())
                    .addValue("fecha", s.fecha())
                    .addValue("documento", documentos.guardar(archivo, ahora, actor.id()))
                    .addValue("ahora", Timestamp.from(ahora))
                    .addValue("actor", actor.id()),
                Long.class);
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.CARTA_MESA_REGISTRADA, ResultadoAuditoria.EXITO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("mesa_extraordinaria_carta", id)
                .ip(ip)
                .construir());
        return jdbc.queryForObject(
            CONSULTA + " AND c.id = :id", new MapSqlParameterSource("id", id), CartasMesa::carta);
      });
    } finally {
      documentos.descartar(archivo);
    }
  }

  @PreAuthorize("hasAuthority('PERM_CONSULTAR_CARTAS_MESA')")
  public Contenido documento(long id, UsuarioAutenticado actor, String ip) {
    Long documentoId =
        jdbc
            .queryForList(
                "SELECT documento_id FROM mesa_extraordinaria_carta WHERE id = :id",
                new MapSqlParameterSource("id", id),
                Long.class)
            .stream()
            .findFirst()
            .orElseThrow(DocumentosPlanificacion::noEncontrado);
    return documentos.abrir(documentoId, "mesa_extraordinaria_carta", id, actor, ip);
  }

  private static String escapar(String texto) {
    return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  private static Carta carta(ResultSet rs, int n) throws SQLException {
    return new Carta(
        rs.getLong("id"),
        rs.getString("estudiante_nombre"),
        rs.getString("estudiante_registro"),
        rs.getObject("fecha", LocalDate.class),
        DocumentosPlanificacion.documentoDe(rs),
        rs.getTimestamp("registrado_en").toInstant(),
        new Persona(rs.getLong("registrado_por_id"), rs.getString("nombre_completo")));
  }
}
