package bo.edu.uagrm.ficct.api.memoria;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.DetallePasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.DetalleTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.EstadoPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.EstadoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevaPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoEstadoPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoEstadoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoNumeroTitulo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoTitulado;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Pasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.ResumenTitulados;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.TipoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Titulado;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Trabajo;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Titulados, trabajos de grado e investigaciones, pasantías y trabajo dirigido (Incremento 5,
 * MOD-12; RF-23, CU-23). Registran los tres perfiles; el visto bueno de una pasantía es del
 * Director. El estudiante se guarda como nombre y registro (sin registro central).
 */
@Service
public class MemoriaService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_MEMORIA')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_MEMORIA')";

  private final MemoriaRepositorio repositorio;
  private final DocumentosPlanificacion documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  MemoriaService(
      MemoriaRepositorio repositorio,
      DocumentosPlanificacion documentos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.repositorio = repositorio;
    this.documentos = documentos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  // ---------- titulados ----------

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Titulado> titulados(String texto, Integer anio, int pagina, int tamano) {
    return repositorio.titulados(texto(texto), anio, pagina, tamano);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Titulado titulado(long id) {
    return repositorio
        .titulado(id)
        .orElseThrow(
            () -> ErrorOperacion.noEncontrado("TITULADO_NO_ENCONTRADO", "No existe el titulado."));
  }

  /** Cantidad de titulados por año de defensa y modalidad (serie de acreditación). */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public ResumenTitulados resumenTitulados(int desde, int hasta) {
    if (hasta < desde || hasta - desde > 50) {
      throw ErrorOperacion.datosInvalidos(
          "PERIODO_INVALIDO", "Indique un periodo de años válido (máximo 50).");
    }
    return new ResumenTitulados(desde, hasta, repositorio.resumenTitulados(desde, hasta));
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<String> modalidades() {
    return repositorio.usados("titulado", "modalidad");
  }

  /** Tipos de evento ya usados, como sugerencia: no hay catálogo oficial. */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<String> tiposDeEvento() {
    return repositorio.usados("evento", "tipo");
  }

  /** Registra al titulado con su acta en PDF. Un registro universitario se titula una vez. */
  @PreAuthorize(REGISTRAR)
  public Titulado registrarTitulado(
      NuevoTitulado s, MultipartFile acta, UsuarioAutenticado actor, String ip) {
    ArchivoValidado archivo =
        documentos.validar(acta, "Adjunte en PDF el acta de graduación.", actor, ip);
    try {
      long id =
          transaccion.execute(estado -> {
            if (repositorio.existeTitulado(s.estudianteRegistro().strip())) {
              throw ErrorOperacion.conflicto(
                  "TITULADO_DUPLICADO", "Ese registro universitario ya figura como titulado.");
            }
            Instant ahora = reloj.instant();
            long actaId = documentos.guardar(archivo, ahora, actor.id());
            long nuevo =
                repositorio.insertarTitulado(s, texto(s.observacion()), actaId, ahora, actor.id());
            auditar(AccionAuditoria.TITULADO_REGISTRADO, "titulado", nuevo, actor, ip, null);
            return nuevo;
          });
      return transaccion.execute(estado -> titulado(id));
    } finally {
      documentos.descartar(archivo);
    }
  }

  /** Número de título en provisión, obtenido en el campus después del acta. Una sola vez. */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Titulado registrarNumeroTitulo(
      long id, NuevoNumeroTitulo s, UsuarioAutenticado actor, String ip) {
    titulado(id);
    if (!repositorio.insertarNumeroTitulo(id, s.numero().strip(), reloj.instant(), actor.id())) {
      throw ErrorOperacion.conflicto(
          "TITULO_YA_REGISTRADO", "El número de título de este titulado ya está registrado.");
    }
    auditar(AccionAuditoria.TITULADO_TITULO_REGISTRADO, "titulado", id, actor, ip, null);
    return titulado(id);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional
  public DocumentosPlanificacion.Contenido acta(long id, UsuarioAutenticado actor, String ip) {
    Titulado t = titulado(id);
    return documentos.abrir(t.acta().id(), "titulado", id, actor, ip);
  }

  // ---------- trabajos de grado ----------

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Trabajo> trabajos(String texto, TipoTrabajo tipo, int pagina, int tamano) {
    return repositorio.trabajos(texto(texto), tipo, pagina, tamano);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleTrabajo trabajo(long id) {
    Trabajo t =
        repositorio
            .trabajo(id)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado("TRABAJO_NO_ENCONTRADO", "No existe el trabajo."));
    return new DetalleTrabajo(t, repositorio.historialTrabajo(id));
  }

  /** El estudiante es obligatorio salvo en una investigación docente. */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public DetalleTrabajo registrarTrabajo(NuevoTrabajo s, UsuarioAutenticado actor, String ip) {
    String nombre = texto(s.estudianteNombre());
    String registro = texto(s.estudianteRegistro());
    if (s.tipo() != TipoTrabajo.INVESTIGACION_DOCENTE && (nombre == null || registro == null)) {
      throw ErrorOperacion.datosInvalidos(
          "ESTUDIANTE_REQUERIDO", "Indique el nombre y el registro del estudiante.");
    }
    if (!repositorio.existeDocente(s.docenteTutorId())) {
      throw ErrorOperacion.datosInvalidos(
          "DOCENTE_INEXISTENTE", "Elija el tutor del directorio de docentes.");
    }
    Instant ahora = reloj.instant();
    long id = repositorio.insertarTrabajo(s, nombre, registro, ahora, actor.id());
    repositorio.insertarEstadoTrabajo(id, EstadoTrabajo.EN_CURSO, null, ahora, actor.id());
    auditar(AccionAuditoria.TRABAJO_GRADO_REGISTRADO, "trabajo_grado", id, actor, ip, null);
    return trabajo(id);
  }

  /** EN_CURSO → CONCLUIDO | CANCELADO. */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public DetalleTrabajo cambiarEstadoTrabajo(
      long id, NuevoEstadoTrabajo s, UsuarioAutenticado actor, String ip) {
    repositorio.bloquear("trabajo_grado", id);
    EstadoTrabajo actual = trabajo(id).trabajo().estado();
    if (actual != EstadoTrabajo.EN_CURSO || s.estado() == EstadoTrabajo.EN_CURSO) {
      throw ErrorOperacion.conflicto(
          "TRANSICION_NO_PERMITIDA", "Solo un trabajo en curso se concluye o se cancela.");
    }
    repositorio.insertarEstadoTrabajo(
        id, s.estado(), texto(s.observacion()), reloj.instant(), actor.id());
    auditar(
        AccionAuditoria.TRABAJO_GRADO_ESTADO_CAMBIADO,
        "trabajo_grado",
        id,
        actor,
        ip,
        s.estado().name());
    return trabajo(id);
  }

  // ---------- pasantías ----------

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Pasantia> pasantias(String texto, int pagina, int tamano) {
    return repositorio.pasantias(texto(texto), pagina, tamano);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetallePasantia pasantia(long id) {
    Pasantia p =
        repositorio
            .pasantia(id)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado("PASANTIA_NO_ENCONTRADA", "No existe la pasantía."));
    return new DetallePasantia(
        p, repositorio.cartaDePasantia(id), repositorio.historialPasantia(id));
  }

  /** Registra la solicitud con la carta del estudiante en PDF; queda SOLICITADA. */
  @PreAuthorize(REGISTRAR)
  public DetallePasantia registrarPasantia(
      NuevaPasantia s, MultipartFile carta, UsuarioAutenticado actor, String ip) {
    ArchivoValidado archivo =
        documentos.validar(carta, "Adjunte en PDF la carta de solicitud.", actor, ip);
    try {
      long id =
          transaccion.execute(estado -> {
            Instant ahora = reloj.instant();
            long cartaId = documentos.guardar(archivo, ahora, actor.id());
            long nueva = repositorio.insertarPasantia(s, cartaId, ahora, actor.id());
            repositorio.insertarEstadoPasantia(
                nueva, EstadoPasantia.SOLICITADA, null, null, ahora, actor.id());
            auditar(AccionAuditoria.PASANTIA_REGISTRADA, "pasantia", nueva, actor, ip, null);
            return nueva;
          });
      return transaccion.execute(estado -> pasantia(id));
    } finally {
      documentos.descartar(archivo);
    }
  }

  /**
   * Paso siguiente. CARTA_ENVIADA exige la carta del Director en PDF; la respuesta de la empresa
   * puede adjuntarse; CON_VISTO_BUENO solo lo registra el Director.
   */
  @PreAuthorize(REGISTRAR)
  public DetallePasantia cambiarEstadoPasantia(
      long id,
      NuevoEstadoPasantia s,
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip) {
    if (s.estado() == EstadoPasantia.CON_VISTO_BUENO
        && !MatrizPermisos.tienePermiso(actor.perfil(), Permiso.DAR_VISTO_BUENO_PASANTIAS)) {
      throw new ErrorOperacion(
          HttpStatus.FORBIDDEN, "VISTO_BUENO_SOLO_DIRECTOR", "Solo el Director da el visto bueno.");
    }
    transaccion.executeWithoutResult(estado -> exigirTransicion(id, s.estado()));
    boolean conDocumento = documento != null && !documento.isEmpty();
    ArchivoValidado archivo =
        s.estado() == EstadoPasantia.CARTA_ENVIADA || conDocumento
            ? documentos.validar(
                documento, "Adjunte en PDF la carta enviada por el Director.", actor, ip)
            : null;
    try {
      transaccion.executeWithoutResult(estado -> {
        repositorio.bloquear("pasantia", id);
        exigirTransicion(id, s.estado());
        Instant ahora = reloj.instant();
        Long documentoId = archivo == null ? null : documentos.guardar(archivo, ahora, actor.id());
        repositorio.insertarEstadoPasantia(
            id, s.estado(), texto(s.observacion()), documentoId, ahora, actor.id());
        auditar(
            AccionAuditoria.PASANTIA_ESTADO_CAMBIADO, "pasantia", id, actor, ip, s.estado().name());
      });
      return transaccion.execute(estado -> pasantia(id));
    } finally {
      documentos.descartar(archivo);
    }
  }

  private void exigirTransicion(long id, EstadoPasantia nuevo) {
    EstadoPasantia actual = pasantia(id).pasantia().estado();
    if (!actual.puedePasarA(nuevo)) {
      throw ErrorOperacion.conflicto(
          "TRANSICION_NO_PERMITIDA",
          "Una pasantía " + actual.name() + " no puede pasar a " + nuevo.name() + ".");
    }
  }

  @PreAuthorize(CONSULTAR)
  @Transactional
  public DocumentosPlanificacion.Contenido documentoPasantia(
      long id, long documentoId, UsuarioAutenticado actor, String ip) {
    pasantia(id);
    if (!repositorio.documentoDePasantia(id, documentoId)) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    return documentos.abrir(documentoId, "pasantia", id, actor, ip);
  }

  // ---------- común ----------

  private void auditar(
      AccionAuditoria accion,
      String entidad,
      long id,
      UsuarioAutenticado actor,
      String ip,
      String estado) {
    EventoAuditoria.Builder evento =
        EventoAuditoria.de(accion, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad(entidad, id)
            .ip(ip);
    if (estado != null) {
      evento.detalle("estado", estado);
    }
    auditoria.registrar(evento.construir());
  }

  static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}
