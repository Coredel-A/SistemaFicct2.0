package bo.edu.uagrm.ficct.api.correspondencia;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Detalle;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Pagina;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Resumen;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudActuacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudAnulacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRegistro;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudReiterativa;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRelacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRespuesta;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudSeguimiento;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.Bloqueo;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.Filtro;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.NuevaActuacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.NuevoRegistro;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro y seguimiento de correspondencia (FEAT-CORR-001; RF-05..RF-08; CU-05, CU-07, CU-08).
 *
 * <p>Reglas aplicadas sin inventar decisiones pendientes: no se genera correlativo oficial (la
 * referencia externa se guarda tal cual); no hay fecha de seguimiento por defecto ni plazo global;
 * la reiterativa se registra relacionada con el original y nunca se envía; no hay estados manuales
 * (solo actuaciones e indicadores derivados). Base provisional del 2026-12-08 (DEC-F-015): campos
 * mínimos por dirección al registrar ({@link CamposMinimos}), corrección con valor anterior/nuevo,
 * motivo, actor y fecha, y anulación que conserva el registro. Un registro anulado no admite más
 * cambios. Cada cambio deja una entrada en el historial del oficio y en la bitácora, en la misma
 * transacción.
 */
@Service
public class CorrespondenciaService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_CORRESPONDENCIA')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_CORRESPONDENCIA')";
  static final String CORREGIR = "hasAuthority('PERM_CORREGIR_CORRESPONDENCIA')";
  static final String ANULAR = "hasAuthority('PERM_ANULAR_CORRESPONDENCIA')";

  private static final int TAMANO_PAGINA_MAXIMO = 100;

  private final CorrespondenciaRepositorio repositorio;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;
  private final ZoneId zona;

  public CorrespondenciaService(
      CorrespondenciaRepositorio repositorio,
      RegistroAuditoria auditoria,
      Clock reloj,
      @Value("${ficct.zona-horaria}") ZoneId zona) {
    this.repositorio = repositorio;
    this.auditoria = auditoria;
    this.reloj = reloj;
    this.zona = zona;
  }

  /** Fecha de hoy en la zona horaria institucional (para comparar fechas de seguimiento). */
  LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), zona);
  }

  /**
   * Búsqueda de oficios (CU-08). Si quien busca tiene {@code BUSCAR_DOCUMENTOS}, incluye el texto
   * OCR validado de los adjuntos (CU-26) y lo deja auditado, sin el texto buscado: puede contener
   * datos personales.
   */
  @PreAuthorize(CONSULTAR)
  @Transactional
  public Pagina<Resumen> buscar(Filtro filtro, UsuarioAutenticado actor, String ip) {
    if (filtro.pagina() < 0 || filtro.tamano() < 1 || filtro.tamano() > TAMANO_PAGINA_MAXIMO) {
      throw ErrorOperacion.datosInvalidos(
          "PAGINACION_INVALIDA", "La página debe ser 0 o mayor y el tamaño entre 1 y 100.");
    }
    if (filtro.registradoDesde() != null
        && filtro.registradoHasta() != null
        && filtro.registradoDesde().isAfter(filtro.registradoHasta())) {
      throw ErrorOperacion.datosInvalidos(
          "RANGO_FECHAS_INVALIDO", "La fecha «desde» no puede ser posterior a «hasta».");
    }
    boolean enDocumentos =
        filtro.texto() != null && !filtro.texto().isBlank() && puedeBuscarDocumentos();
    Pagina<Resumen> resultado = repositorio.buscar(filtro, enDocumentos, hoy(), zona);
    if (enDocumentos) {
      auditoria.registrar(
          EventoAuditoria.de(AccionAuditoria.BUSQUEDA_DOCUMENTAL, ResultadoAuditoria.EXITO)
              .actor(actor.id(), actor.nombreUsuario())
              .ip(ip)
              .detalle("resultados", String.valueOf(resultado.total()))
              .construir());
    }
    return resultado;
  }

  private static boolean puedeBuscarDocumentos() {
    Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
    return autenticacion != null
        && autenticacion.getAuthorities().stream()
            .anyMatch(a -> Permiso.BUSCAR_DOCUMENTOS.autoridad().equals(a.getAuthority()));
  }

  /**
   * Bandeja compartida de avisos (RF-08): oficios no anulados con fecha de seguimiento alcanzada y
   * sin respuesta registrada. Solo para quien consulta correspondencia. Cada aviso identifica a su
   * responsable si lo tiene; con {@code soloAsignadosA} se filtran los de esa persona. No se envían
   * comunicaciones.
   */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<Resumen> alertas(Long soloAsignadosA) {
    return repositorio.alertas(hoy(), soloAsignadosA);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Detalle detalle(long id) {
    return repositorio.detalle(id, hoy()).orElseThrow(() -> noEncontrada(id));
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrar(SolicitudRegistro s, UsuarioAutenticado actor, String ip) {
    validarFechas(s.tipo(), s.fechaRecepcion(), s.fechaEmision());
    NuevoRegistro registro =
        new NuevoRegistro(
            s.tipo(),
            texto(s.referenciaExterna()),
            texto(s.asunto()),
            texto(s.resumen()),
            texto(s.remitente()),
            texto(s.destinatario()),
            texto(s.unidadRelacionada()),
            s.fechaDocumento(),
            s.fechaRecepcion(),
            s.fechaEmision(),
            s.fechaSeguimiento());
    exigirCamposMinimos(registro);
    long id = crear(registro, actor);
    auditar(AccionAuditoria.CORRESPONDENCIA_REGISTRADA, actor, ip, id, "tipo", s.tipo().name());
    return detalle(id);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarActuacion(
      long id, SolicitudActuacion s, UsuarioAutenticado actor, String ip) {
    bloquearVigente(id);
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.ACTUACION,
            s.fechaActuacion(),
            s.descripcion().strip(),
            null,
            null,
            null,
            null,
            null),
        ahora(),
        actor.id());
    auditar(AccionAuditoria.ACTUACION_REGISTRADA, actor, ip, id);
    return detalle(id);
  }

  /**
   * Registra la respuesta de otra unidad. Es un dato externo, no una decisión interna; se vincula
   * al oficio y, si se indica, a su evidencia (un adjunto del oficio o una correspondencia
   * recibida).
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarRespuesta(
      long id, SolicitudRespuesta s, UsuarioAutenticado actor, String ip) {
    bloquearVigente(id);
    if (s.adjuntoEvidenciaId() != null
        && !repositorio.adjuntoPertenece(s.adjuntoEvidenciaId(), id)) {
      throw ErrorOperacion.datosInvalidos(
          "EVIDENCIA_NO_VALIDA", "El adjunto indicado como evidencia no pertenece a este oficio.");
    }
    Long respuestaId = s.correspondenciaRespuestaId();
    if (respuestaId != null) {
      if (respuestaId == id) {
        throw ErrorOperacion.datosInvalidos(
            "RELACION_MISMO_REGISTRO", "Un oficio no puede ser su propia respuesta.");
      }
      TipoCorrespondencia tipo =
          repositorio.tipoDe(respuestaId).orElseThrow(() -> noEncontrada(respuestaId));
      if (tipo != TipoCorrespondencia.RECIBIDA) {
        throw ErrorOperacion.datosInvalidos(
            "RESPUESTA_NO_RECIBIDA",
            "La respuesta de otra unidad debe ser un registro de correspondencia recibida.");
      }
    }
    Instant ahora = ahora();
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.RESPUESTA_EXTERNA,
            s.fechaRespuesta(),
            texto(s.descripcion()),
            s.origenExterno().strip(),
            s.adjuntoEvidenciaId(),
            respuestaId,
            null,
            null),
        ahora,
        actor.id());
    repositorio.marcarRespuesta(id, ahora);
    if (respuestaId != null
        && !repositorio.existeRelacion(id, respuestaId, TipoRelacion.RELACIONADA_CON)) {
      repositorio.insertarRelacion(
          respuestaId, id, TipoRelacion.RELACIONADA_CON, ahora, actor.id());
    }
    auditar(AccionAuditoria.RESPUESTA_REGISTRADA, actor, ip, id);
    return detalle(id);
  }

  /**
   * Registra una reiterativa como nueva correspondencia emitida relacionada con el original. No la
   * envía ni calcula plazos (DEC-F-015). Devuelve el detalle de la reiterativa.
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarReiterativa(
      long originalId, SolicitudReiterativa s, UsuarioAutenticado actor, String ip) {
    bloquearVigente(originalId);
    NuevoRegistro registro =
        new NuevoRegistro(
            TipoCorrespondencia.EMITIDA,
            texto(s.referenciaExterna()),
            texto(s.asunto()),
            texto(s.resumen()),
            null,
            texto(s.destinatario()),
            texto(s.unidadRelacionada()),
            s.fechaDocumento(),
            null,
            s.fechaEmision(),
            s.fechaSeguimiento());
    exigirCamposMinimos(registro);
    long reiterativaId = crear(registro, actor);
    Instant ahora = ahora();
    repositorio.insertarRelacion(
        reiterativaId, originalId, TipoRelacion.REITERATIVA_DE, ahora, actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            originalId,
            TipoActuacion.REITERATIVA_REGISTRADA,
            null,
            null,
            null,
            null,
            reiterativaId,
            null,
            null),
        ahora,
        actor.id());
    auditar(
        AccionAuditoria.REITERATIVA_REGISTRADA,
        actor,
        ip,
        reiterativaId,
        "oficioOriginal",
        String.valueOf(originalId));
    return detalle(reiterativaId);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle actualizarSeguimiento(
      long id, SolicitudSeguimiento s, UsuarioAutenticado actor, String ip) {
    Bloqueo actual = bloquearVigente(id);
    LocalDate nueva = s.fechaSeguimiento();
    if (Objects.equals(actual.fechaSeguimiento(), nueva)) {
      return detalle(id);
    }
    repositorio.actualizarSeguimiento(id, nueva);
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.SEGUIMIENTO_ACTUALIZADO,
            null,
            null,
            null,
            null,
            null,
            fecha(actual.fechaSeguimiento()),
            fecha(nueva)),
        ahora(),
        actor.id());
    auditar(
        AccionAuditoria.SEGUIMIENTO_ACTUALIZADO,
        actor,
        ip,
        id,
        "anterior",
        String.valueOf(fecha(actual.fechaSeguimiento())),
        "nueva",
        String.valueOf(fecha(nueva)));
    return detalle(id);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle relacionar(long id, SolicitudRelacion s, UsuarioAutenticado actor, String ip) {
    long otroId = s.correspondenciaId();
    if (otroId == id) {
      throw ErrorOperacion.datosInvalidos(
          "RELACION_MISMO_REGISTRO", "Un registro no se puede relacionar consigo mismo.");
    }
    // Se bloquean en orden de id para evitar bloqueos cruzados.
    bloquearVigente(Math.min(id, otroId));
    bloquearVigente(Math.max(id, otroId));
    if (repositorio.existeRelacion(id, otroId, TipoRelacion.RELACIONADA_CON)) {
      throw ErrorOperacion.conflicto("RELACION_EXISTENTE", "Los registros ya están relacionados.");
    }
    Instant ahora = ahora();
    repositorio.insertarRelacion(id, otroId, TipoRelacion.RELACIONADA_CON, ahora, actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id, TipoActuacion.RELACION_REGISTRADA, null, null, null, null, otroId, null, null),
        ahora,
        actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            otroId, TipoActuacion.RELACION_REGISTRADA, null, null, null, null, id, null, null),
        ahora,
        actor.id());
    auditar(
        AccionAuditoria.RELACION_REGISTRADA,
        actor,
        ip,
        id,
        "relacionadoCon",
        String.valueOf(otroId));
    return detalle(id);
  }

  /**
   * Corrige metadatos (criterio provisional): guarda por campo el valor anterior y el nuevo, con
   * motivo, actor y fecha. No permite vaciar un campo mínimo que tenía valor; un registro antiguo
   * incompleto puede seguir incompleto. El tipo, la fecha de registro y el autor no se corrigen.
   */
  @PreAuthorize(CORREGIR)
  @Transactional
  public Detalle corregir(long id, SolicitudCorreccion s, UsuarioAutenticado actor, String ip) {
    String motivo = motivo(s.motivo());
    Bloqueo actual = bloquearVigente(id);
    exigirVersion(actual, s.version());
    Map<CampoCorrespondencia, String> cambios = new EnumMap<>(CampoCorrespondencia.class);
    List<String> errores = new ArrayList<>();
    for (Map.Entry<String, String> e : s.cambios().entrySet()) {
      var campo = CampoCorrespondencia.porNombre(e.getKey());
      if (campo.isEmpty()) {
        errores.add(e.getKey() + ": no es un campo corregible");
        continue;
      }
      String valor = normalizar(campo.get(), e.getValue(), errores);
      if (!Objects.equals(valor, actual.valores().get(campo.get()))) {
        cambios.put(campo.get(), valor);
      }
    }
    if (!errores.isEmpty()) {
      throw new ErrorOperacion(
          HttpStatus.BAD_REQUEST,
          "CORRECCION_INVALIDA",
          "La corrección contiene campos o valores no válidos.",
          errores);
    }
    if (cambios.isEmpty()) {
      throw ErrorOperacion.datosInvalidos(
          "SIN_CAMBIOS", "La corrección no cambia ningún dato del registro.");
    }
    Map<CampoCorrespondencia, String> resultado = new EnumMap<>(actual.valores());
    resultado.putAll(cambios);
    validarFechas(
        actual.tipo(),
        fechaDe(resultado.get(CampoCorrespondencia.FECHA_RECEPCION)),
        fechaDe(resultado.get(CampoCorrespondencia.FECHA_EMISION)));
    List<CampoCorrespondencia> vaciados =
        CamposMinimos.faltantes(actual.tipo(), resultado).stream()
            .filter(c -> !CamposMinimos.faltantes(actual.tipo(), actual.valores()).contains(c))
            .toList();
    if (!vaciados.isEmpty()) {
      throw new ErrorOperacion(
          HttpStatus.BAD_REQUEST,
          "CAMPO_MINIMO_REQUERIDO",
          "Una corrección no puede dejar vacío un campo mínimo que tenía valor.",
          CamposMinimos.nombres(vaciados));
    }
    Instant ahora = ahora();
    long actuacionId =
        repositorio.insertarActuacion(
            new NuevaActuacion(
                id, TipoActuacion.CORRECCION, null, motivo, null, null, null, null, null),
            ahora,
            actor.id());
    for (Map.Entry<CampoCorrespondencia, String> c : cambios.entrySet()) {
      repositorio.insertarCorreccion(
          id,
          actuacionId,
          c.getKey(),
          actual.valores().get(c.getKey()),
          c.getValue(),
          motivo,
          ahora,
          actor.id());
    }
    repositorio.autorizarCambio(id);
    repositorio.aplicarCorreccion(id, cambios);
    // La bitácora registra qué campos cambiaron, no sus valores (están en el historial del oficio).
    auditar(
        AccionAuditoria.CORRESPONDENCIA_CORREGIDA,
        actor,
        ip,
        id,
        "campos",
        String.join(",", CamposMinimos.nombres(List.copyOf(cambios.keySet()))));
    return detalle(id);
  }

  /**
   * Anula un oficio conservando el registro, su historial, relaciones y adjuntos. No se revierte ni
   * borra nada. La matriz vigente no otorga este permiso a ningún perfil (pendiente de validación).
   */
  @PreAuthorize(ANULAR)
  @Transactional
  public Detalle anular(long id, SolicitudAnulacion s, UsuarioAutenticado actor, String ip) {
    String motivo = motivo(s.motivo());
    Bloqueo actual = bloquearVigente(id);
    exigirVersion(actual, s.version());
    Instant ahora = ahora();
    repositorio.insertarActuacion(
        new NuevaActuacion(id, TipoActuacion.ANULACION, null, motivo, null, null, null, null, null),
        ahora,
        actor.id());
    repositorio.autorizarCambio(id);
    repositorio.anular(id, ahora, actor.id(), motivo);
    auditar(AccionAuditoria.CORRESPONDENCIA_ANULADA, actor, ip, id);
    return detalle(id);
  }

  private long crear(NuevoRegistro registro, UsuarioAutenticado actor) {
    Instant ahora = ahora();
    long id = repositorio.insertar(registro, ahora, actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.REGISTRO,
            null,
            null,
            null,
            null,
            null,
            null,
            fecha(registro.fechaSeguimiento())),
        ahora,
        actor.id());
    return id;
  }

  Bloqueo bloquear(long id) {
    return repositorio.bloquear(id).orElseThrow(() -> noEncontrada(id));
  }

  /** Bloquea el registro y rechaza la operación si está anulado (se conserva sin más cambios). */
  Bloqueo bloquearVigente(long id) {
    Bloqueo bloqueo = bloquear(id);
    if (bloqueo.anulada()) {
      throw anulada(id);
    }
    return bloqueo;
  }

  static ErrorOperacion anulada(long id) {
    return ErrorOperacion.conflicto(
        "CORRESPONDENCIA_ANULADA",
        "El registro " + id + " está anulado: se conserva para consulta y no admite cambios.");
  }

  private static void exigirVersion(Bloqueo actual, long version) {
    if (actual.version() != version) {
      throw ErrorOperacion.conflicto(
          "VERSION_DESACTUALIZADA",
          "El registro cambió después de consultarlo. Revise los datos actuales e intente de nuevo.");
    }
  }

  /** Campos mínimos provisionales al registrar (DEC-F-015); no se aplica a registros anteriores. */
  private static void exigirCamposMinimos(NuevoRegistro r) {
    Map<CampoCorrespondencia, String> valores = new EnumMap<>(CampoCorrespondencia.class);
    valores.put(CampoCorrespondencia.ASUNTO, r.asunto());
    valores.put(CampoCorrespondencia.REMITENTE, r.remitente());
    valores.put(CampoCorrespondencia.DESTINATARIO, r.destinatario());
    valores.put(CampoCorrespondencia.FECHA_RECEPCION, fecha(r.fechaRecepcion()));
    valores.put(CampoCorrespondencia.FECHA_EMISION, fecha(r.fechaEmision()));
    List<CampoCorrespondencia> faltantes = CamposMinimos.faltantes(r.tipo(), valores);
    if (!faltantes.isEmpty()) {
      throw new ErrorOperacion(
          HttpStatus.BAD_REQUEST,
          "CAMPOS_MINIMOS_INCOMPLETOS",
          r.tipo() == TipoCorrespondencia.RECIBIDA
              ? "Un oficio recibido requiere asunto, fecha de recepción y origen/remitente."
              : "Un oficio emitido requiere asunto, fecha de emisión y destino/destinatario.",
          faltantes.stream().map(c -> c.nombre() + ": " + c.etiqueta() + " requerido").toList());
    }
  }

  /** Normaliza el valor de un campo corregible (texto recortado o fecha ISO; vacío como nulo). */
  private static String normalizar(CampoCorrespondencia campo, String valor, List<String> errores) {
    String limpio = texto(valor);
    if (limpio == null) {
      return null;
    }
    if (campo.esFecha()) {
      try {
        return LocalDate.parse(limpio).toString();
      } catch (DateTimeParseException e) {
        errores.add(campo.nombre() + ": fecha no válida (use AAAA-MM-DD)");
        return null;
      }
    }
    if (limpio.length() > campo.longitudMaxima()) {
      errores.add(
          campo.nombre() + ": supera el máximo de " + campo.longitudMaxima() + " caracteres");
    }
    return limpio;
  }

  /** El motivo es obligatorio en correcciones y anulaciones (también si se llama sin la API). */
  private static String motivo(String motivo) {
    String limpio = texto(motivo);
    if (limpio == null) {
      throw ErrorOperacion.datosInvalidos(
          "MOTIVO_REQUERIDO", "Indique el motivo de la corrección o anulación.");
    }
    return limpio;
  }

  private static LocalDate fechaDe(String iso) {
    return iso == null ? null : LocalDate.parse(iso);
  }

  private static void validarFechas(
      TipoCorrespondencia tipo, LocalDate fechaRecepcion, LocalDate fechaEmision) {
    if (fechaRecepcion != null && tipo != TipoCorrespondencia.RECIBIDA) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_NO_CORRESPONDE", "La fecha de recepción solo corresponde a oficios recibidos.");
    }
    if (fechaEmision != null && tipo != TipoCorrespondencia.EMITIDA) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_NO_CORRESPONDE", "La fecha de emisión solo corresponde a oficios emitidos.");
    }
  }

  static ErrorOperacion noEncontrada(long id) {
    return ErrorOperacion.noEncontrado(
        "CORRESPONDENCIA_NO_ENCONTRADA", "No existe el registro de correspondencia " + id + ".");
  }

  private Instant ahora() {
    return reloj.instant();
  }

  /**
   * Registra el evento en la bitácora (misma transacción que el cambio). El detalle se pasa como
   * pares clave/valor y nunca incluye contenido de documentos ni datos personales del oficio.
   */
  private void auditar(
      AccionAuditoria accion,
      UsuarioAutenticado actor,
      String ip,
      long entidadId,
      String... detalle) {
    EventoAuditoria.Builder evento =
        EventoAuditoria.de(accion, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("correspondencia", entidadId)
            .ip(ip);
    for (int i = 0; i + 1 < detalle.length; i += 2) {
      evento.detalle(detalle[i], detalle[i + 1]);
    }
    auditoria.registrar(evento.construir());
  }

  private static String texto(String valor) {
    if (valor == null) {
      return null;
    }
    String limpio = valor.strip();
    return limpio.isEmpty() ? null : limpio;
  }

  private static String fecha(LocalDate fecha) {
    return fecha == null ? null : fecha.toString();
  }
}
