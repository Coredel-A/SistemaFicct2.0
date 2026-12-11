package bo.edu.uagrm.ficct.api.planificacion;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.CambioEstado;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.NuevoEstado;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Estados de los planes de mesas, cursos de verano y oferta. El sistema registra lo que
 * respondieron las autoridades: no aprueba por sí mismo. Quien llama comprueba los permisos.
 */
@Component
public class EstadosPlan {

  /** A qué se refiere el estado. */
  public enum Sujeto {
    MESA_VERSION("mesa_version_id", "mesa_curso_version"),
    OFERTA("oferta_id", "oferta_version");

    private final String columna;
    private final String entidad;

    Sujeto(String columna, String entidad) {
      this.columna = columna;
      this.entidad = entidad;
    }

    /** Subconsulta SQL con el estado actual del sujeto cuyo id es la expresión indicada. */
    public String sqlEstado(String id) {
      return "COALESCE((SELECT pe.estado FROM planificacion_estado pe WHERE pe."
          + columna
          + " = "
          + id
          + " ORDER BY pe.secuencia DESC LIMIT 1), 'BORRADOR')";
    }
  }

  private final NamedParameterJdbcTemplate jdbc;
  private final DocumentosPlanificacion documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  EstadosPlan(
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

  public static EstadoPlan actual(List<CambioEstado> cambios) {
    return cambios.isEmpty() ? EstadoPlan.BORRADOR : cambios.getLast().estado();
  }

  /** Cambios de estado de cada sujeto, del primero al último. */
  public Map<Long, List<CambioEstado>> cambios(Sujeto sujeto, Collection<Long> ids) {
    Map<Long, List<CambioEstado>> resultado = new HashMap<>();
    if (ids.isEmpty()) {
      return resultado;
    }
    jdbc.query(
        """
        SELECT e.%1$s AS sujeto, e.estado, e.observacion, e.registrado_en, e.registrado_por_id,
          e.documento_id, d.nombre_original, d.tamano_bytes, u.nombre_completo
        FROM planificacion_estado e
        JOIN usuarios u ON u.id = e.registrado_por_id
        LEFT JOIN planificacion_documento d ON d.id = e.documento_id
        WHERE e.%1$s IN (:ids)
        ORDER BY e.secuencia
        """
            .formatted(sujeto.columna),
        new MapSqlParameterSource("ids", ids),
        rs -> {
          resultado
              .computeIfAbsent(rs.getLong("sujeto"), k -> new ArrayList<>())
              .add(
                  new CambioEstado(
                      EstadoPlan.valueOf(rs.getString("estado")),
                      rs.getString("observacion"),
                      DocumentosPlanificacion.documentoDe(rs),
                      rs.getTimestamp("registrado_en").toInstant(),
                      new Persona(
                          rs.getLong("registrado_por_id"), rs.getString("nombre_completo"))));
        });
    return resultado;
  }

  public List<CambioEstado> cambios(Sujeto sujeto, long id) {
    return cambios(sujeto, List.of(id)).getOrDefault(id, List.of());
  }

  /**
   * Registra un cambio de estado.
   *
   * @param comprobar comprobación propia del módulo, dentro de la transacción
   */
  public void cambiar(
      Sujeto sujeto,
      long id,
      NuevoEstado s,
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip,
      Runnable comprobar) {
    String observacion =
        s.observacion() == null || s.observacion().isBlank() ? null : s.observacion().strip();
    boolean conDocumento = documento != null && !documento.isEmpty();
    if ((s.estado() == EstadoPlan.OBSERVADO || s.estado() == EstadoPlan.RECHAZADO)
        && observacion == null) {
      throw ErrorOperacion.datosInvalidos(
          "OBSERVACION_REQUERIDA", "Indique qué observaron o por qué se rechazó.");
    }
    if (s.estado().esDelCiclo() && sujeto != Sujeto.OFERTA) {
      throw ErrorOperacion.datosInvalidos(
          "ESTADO_NO_APLICA", "Solo la oferta pasa a en curso o cerrada.");
    }
    if ((s.estado() == EstadoPlan.EN_ESPERA || s.estado().esDelCiclo()) && conDocumento) {
      throw ErrorOperacion.datosInvalidos(
          "DOCUMENTO_NO_ADMITIDO", "La respuesta se adjunta al registrar el resultado.");
    }
    ArchivoValidado archivo = null;
    try {
      if (conDocumento || s.estado() == EstadoPlan.ACEPTADO) {
        archivo =
            documentos.validar(
                documento, "Adjunte en PDF la respuesta que acepta el plan.", actor, ip);
      }
      ArchivoValidado validado = archivo;
      transaccion.executeWithoutResult(tx -> {
        comprobar.run();
        jdbc.query(
            "SELECT pg_advisory_xact_lock(hashtext('plan:' || :clave))",
            new MapSqlParameterSource("clave", sujeto.name() + ":" + id),
            rs -> {});
        List<CambioEstado> previos = cambios(sujeto, id);
        EstadoPlan anterior = actual(previos);
        if (!anterior.puedePasarA(s.estado())) {
          throw ErrorOperacion.conflicto(
              "CAMBIO_ESTADO_INVALIDO",
              "El plan está "
                  + anterior.texto()
                  + " y no puede pasar a "
                  + s.estado().texto()
                  + ". Vuelva a abrirlo para ver su estado actual.");
        }
        Instant ahora = reloj.instant();
        Long documentoId =
            validado == null ? null : documentos.guardar(validado, ahora, actor.id());
        jdbc.update(
            """
            INSERT INTO planificacion_estado (%s, secuencia, estado, observacion, documento_id,
              registrado_en, registrado_por_id)
            VALUES (:id, :secuencia, :estado, :observacion, :documento, :ahora, :actor)
            """
                .formatted(sujeto.columna),
            new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("secuencia", previos.size() + 1)
                .addValue("estado", s.estado().name())
                .addValue("observacion", observacion)
                .addValue("documento", documentoId)
                .addValue("ahora", Timestamp.from(ahora))
                .addValue("actor", actor.id()));
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.PLAN_ESTADO_CAMBIADO, ResultadoAuditoria.EXITO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad(sujeto.entidad, id)
                .ip(ip)
                .detalle("anterior", anterior.name())
                .detalle("estado", s.estado().name())
                .construir());
      });
    } finally {
      documentos.descartar(archivo);
    }
  }
}
