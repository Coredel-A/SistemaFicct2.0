package bo.edu.uagrm.ficct.api.memoria;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.DetalleEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Evento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.MetaEventos;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoDocumentoEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoParticipante;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Participante;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.TipoDocumentoEvento;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Eventos y talleres con sus asistentes, la lista de asistencia y los certificados en PDF
 * (Incremento 5, MOD-12). El personal registra a los asistentes; el sistema no envía certificados.
 */
@Service
public class EventosService {

  static final String AVISO =
      "Los certificados se emiten y entregan fuera del sistema; aquí solo se vinculan al evento.";

  private final EventosRepositorio repositorio;
  private final DocumentosPlanificacion documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;
  private final int meta;

  EventosService(
      EventosRepositorio repositorio,
      DocumentosPlanificacion documentos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj,
      @Value("${ficct.memoria.meta-eventos-mes:2}") int meta) {
    this.repositorio = repositorio;
    this.documentos = documentos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
    this.meta = meta;
  }

  @PreAuthorize(MemoriaService.CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Evento> eventos(String texto, Integer anio, int pagina, int tamano) {
    return repositorio.eventos(MemoriaService.texto(texto), anio, pagina, tamano);
  }

  @PreAuthorize(MemoriaService.CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleEvento evento(long id) {
    return new DetalleEvento(buscar(id), repositorio.documentos(id), AVISO);
  }

  @PreAuthorize(MemoriaService.CONSULTAR)
  @Transactional(readOnly = true)
  public MetaEventos meta(int anio) {
    return new MetaEventos(anio, meta, repositorio.porMes(anio));
  }

  @PreAuthorize(MemoriaService.CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Participante> participantes(long id, String texto, int pagina, int tamano) {
    buscar(id);
    return repositorio.participantes(id, MemoriaService.texto(texto), pagina, tamano);
  }

  @PreAuthorize(MemoriaService.REGISTRAR)
  @Transactional
  public DetalleEvento registrar(NuevoEvento s, UsuarioAutenticado actor, String ip) {
    if (s.fechaFin().isBefore(s.fechaInicio())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHAS_INVALIDAS", "La fecha de fin no puede ser anterior a la de inicio.");
    }
    long id = repositorio.insertarEvento(s, reloj.instant(), actor.id());
    auditar(AccionAuditoria.EVENTO_REGISTRADO, id, actor, ip, null);
    return evento(id);
  }

  /** Asistente con datos mínimos; un correo una sola vez por evento. */
  @PreAuthorize(MemoriaService.REGISTRAR)
  @Transactional
  public Participante registrarParticipante(
      long id, NuevoParticipante s, UsuarioAutenticado actor, String ip) {
    buscar(id);
    repositorio.bloquearEvento(id);
    if (repositorio.existeCorreo(id, s.correo().strip())) {
      throw ErrorOperacion.conflicto(
          "PARTICIPANTE_DUPLICADO", "Ese correo ya está registrado en el evento.");
    }
    long participante = repositorio.insertarParticipante(id, s, reloj.instant(), actor.id());
    auditar(
        AccionAuditoria.EVENTO_PARTICIPANTE_REGISTRADO,
        id,
        actor,
        ip,
        String.valueOf(participante));
    return repositorio.participante(participante);
  }

  /** Lista de asistencia o certificado en PDF; el certificado puede vincularse a un asistente. */
  @PreAuthorize(MemoriaService.REGISTRAR)
  public DetalleEvento agregarDocumento(
      long id,
      NuevoDocumentoEvento s,
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip) {
    transaccion.executeWithoutResult(estado -> validarParticipante(id, s));
    ArchivoValidado archivo =
        documentos.validar(documento, "Adjunte el documento en PDF.", actor, ip);
    try {
      transaccion.executeWithoutResult(estado -> {
        validarParticipante(id, s);
        Instant ahora = reloj.instant();
        long documentoId = documentos.guardar(archivo, ahora, actor.id());
        repositorio.insertarDocumento(
            id, s.tipo(), s.participanteId(), documentoId, ahora, actor.id());
        auditar(AccionAuditoria.EVENTO_DOCUMENTO_AGREGADO, id, actor, ip, s.tipo().name());
      });
      return transaccion.execute(estado -> evento(id));
    } finally {
      documentos.descartar(archivo);
    }
  }

  private void validarParticipante(long id, NuevoDocumentoEvento s) {
    buscar(id);
    if (s.participanteId() == null) {
      return;
    }
    if (s.tipo() != TipoDocumentoEvento.CERTIFICADO) {
      throw ErrorOperacion.datosInvalidos(
          "PARTICIPANTE_NO_APLICA", "Solo un certificado se vincula a un asistente.");
    }
    if (!repositorio.participanteDelEvento(id, s.participanteId())) {
      throw ErrorOperacion.datosInvalidos(
          "PARTICIPANTE_INEXISTENTE", "El asistente no pertenece a este evento.");
    }
  }

  @PreAuthorize(MemoriaService.CONSULTAR)
  @Transactional
  public DocumentosPlanificacion.Contenido documento(
      long id, long documentoId, UsuarioAutenticado actor, String ip) {
    buscar(id);
    if (!repositorio.documentoDelEvento(id, documentoId)) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    return documentos.abrir(documentoId, "evento", id, actor, ip);
  }

  private Evento buscar(long id) {
    return repositorio
        .evento(id)
        .orElseThrow(
            () -> ErrorOperacion.noEncontrado("EVENTO_NO_ENCONTRADO", "No existe el evento."));
  }

  private void auditar(
      AccionAuditoria accion, long id, UsuarioAutenticado actor, String ip, String detalle) {
    EventoAuditoria.Builder evento =
        EventoAuditoria.de(accion, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("evento", id)
            .ip(ip);
    if (detalle != null) {
      evento.detalle("detalle", detalle);
    }
    auditoria.registrar(evento.construir());
  }
}
