package bo.edu.uagrm.ficct.api.cobertura;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.Advertencia;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.Cobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.DetalleCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.EstadoCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.NuevaCobertura;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.NuevoEstado;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.TipoAdvertencia;
import bo.edu.uagrm.ficct.api.cobertura.CoberturaDtos.TipoCobertura;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.EstadoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteRepositorio;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.Contenido;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Cobertura docente: interinatos, suplencias y año sabático (Incremento 4, MOD-09; DEC-F-018
 * provisional). Registra el caso, el reemplazo y la resolución. No decide a quién designar, no
 * verifica requisitos ni antigüedad, no calcula pagos y no modifica la oferta ni usa postulantes.
 */
@Service
public class CoberturaService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_COBERTURA')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_COBERTURA')";

  /** Días de anticipación con que se avisa que una cobertura termina. Valor técnico revisable. */
  static final int DIAS_AVISO = 15;

  static final String AVISO =
      "Registro de apoyo: el sistema no designa a nadie ni cambia la oferta. Las advertencias son"
          + " informativas.";

  private final CoberturaRepositorio repositorio;
  private final DocenteRepositorio docentes;
  private final DocumentosPlanificacion documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;
  private final ZoneId zona;

  CoberturaService(
      CoberturaRepositorio repositorio,
      DocenteRepositorio docentes,
      DocumentosPlanificacion documentos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj,
      @Value("${ficct.zona-horaria}") ZoneId zona) {
    this.repositorio = repositorio;
    this.docentes = docentes;
    this.documentos = documentos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
    this.zona = zona;
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Cobertura> listar(EstadoCobertura estado, int pagina, int tamano) {
    Pagina<Cobertura> p = repositorio.listar(estado, pagina, tamano);
    return new Pagina<>(
        p.elementos().stream().map(c -> c.con(advertencias(c))).toList(),
        p.pagina(),
        p.tamano(),
        p.total());
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleCobertura detalle(long id) {
    Cobertura c = buscar(id);
    return new DetalleCobertura(c.con(advertencias(c)), repositorio.cambios(id), AVISO);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public DetalleCobertura registrar(NuevaCobertura s, UsuarioAutenticado actor, String ip) {
    if (!repositorio.existeGrupo(s.grupoId())) {
      throw ErrorOperacion.datosInvalidos(
          "GRUPO_INEXISTENTE", "El grupo indicado no existe en ninguna oferta.");
    }
    if (s.hasta() != null && s.hasta().isBefore(s.desde())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHAS_INVALIDAS", "La fecha final no puede ser anterior a la inicial.");
    }
    if (s.docenteAusenteId() == null && s.tipo() != TipoCobertura.INTERINATO) {
      throw ErrorOperacion.datosInvalidos(
          "DOCENTE_AUSENTE_REQUERIDO", "Indique el docente que estará ausente.");
    }
    if (s.docenteAusenteId() != null
        && !docentes.estados(List.of(s.docenteAusenteId())).containsKey(s.docenteAusenteId())) {
      throw docenteInexistente();
    }
    long id = repositorio.insertar(s, texto(s.nota()), reloj.instant(), actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.COBERTURA_DOCENTE_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("cobertura_docente", id)
            .ip(ip)
            .detalle("tipo", s.tipo().name())
            .detalle("grupoId", String.valueOf(s.grupoId()))
            .construir());
    return detalle(id);
  }

  @PreAuthorize(REGISTRAR)
  public DetalleCobertura cambiarEstado(
      long id, NuevoEstado s, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    buscar(id);
    String observacion = texto(s.observacion());
    boolean conDocumento = documento != null && !documento.isEmpty();
    ArchivoValidado archivo = null;
    try {
      if (conDocumento || s.estado() == EstadoCobertura.DESIGNADO) {
        archivo = documentos.validar(documento, "Adjunte la resolución en PDF.", actor, ip);
      }
      ArchivoValidado validado = archivo;
      transaccion.executeWithoutResult(tx -> {
        repositorio.bloquear(id);
        Cobertura actual = buscar(id);
        if (!actual.estado().puedePasarA(s.estado())) {
          throw ErrorOperacion.conflicto(
              "CAMBIO_ESTADO_INVALIDO",
              "La cobertura ya no admite ese cambio. Vuelva a abrirla para ver su estado actual.");
        }
        if (s.estado() == EstadoCobertura.FINALIZADO
            && actual.estado() != EstadoCobertura.DESIGNADO
            && observacion == null) {
          throw ErrorOperacion.datosInvalidos(
              "OBSERVACION_REQUERIDA", "Indique por qué se cierra sin una designación.");
        }
        Long reemplazoId = reemplazo(actual, s);
        Instant ahora = reloj.instant();
        Long documentoId =
            validado == null ? null : documentos.guardar(validado, ahora, actor.id());
        repositorio.insertarEstado(
            id, s.estado(), reemplazoId, observacion, documentoId, ahora, actor.id());
        auditoria.registrar(
            EventoAuditoria.de(
                    AccionAuditoria.COBERTURA_DOCENTE_ESTADO_CAMBIADO, ResultadoAuditoria.EXITO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("cobertura_docente", id)
                .ip(ip)
                .detalle("anterior", actual.estado().name())
                .detalle("estado", s.estado().name())
                .construir());
      });
    } finally {
      documentos.descartar(archivo);
    }
    return detalle(id);
  }

  /** El reemplazo se elige al proponer y se conserva al designar y finalizar. */
  private Long reemplazo(Cobertura actual, NuevoEstado s) {
    if (s.estado() == EstadoCobertura.POR_CUBRIR) {
      return null;
    }
    if (s.estado() != EstadoCobertura.PROPUESTO) {
      return actual.reemplazo() == null ? null : actual.reemplazo().id();
    }
    if (s.reemplazoId() == null) {
      throw ErrorOperacion.datosInvalidos(
          "REEMPLAZO_REQUERIDO", "Elija el docente propuesto como reemplazo.");
    }
    if (actual.docenteAusente() != null && actual.docenteAusente().id() == s.reemplazoId()) {
      throw ErrorOperacion.datosInvalidos(
          "REEMPLAZO_INVALIDO", "El reemplazo no puede ser el mismo docente ausente.");
    }
    EstadoDocente estado = docentes.estados(List.of(s.reemplazoId())).get(s.reemplazoId());
    if (estado == null) {
      throw docenteInexistente();
    }
    if (estado != EstadoDocente.ACTIVO) {
      throw ErrorOperacion.datosInvalidos(
          "DOCENTE_NO_ACTIVO", "El docente propuesto no figura como activo en el directorio.");
    }
    return s.reemplazoId();
  }

  @PreAuthorize(CONSULTAR)
  public Contenido documento(long id, long documentoId, UsuarioAutenticado actor, String ip) {
    boolean suyo =
        repositorio.cambios(id).stream()
            .anyMatch(c -> c.documento() != null && c.documento().id() == documentoId);
    if (!suyo) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    return documentos.abrir(documentoId, "cobertura_docente", id, actor, ip);
  }

  private List<Advertencia> advertencias(Cobertura c) {
    List<Advertencia> lista = new ArrayList<>();
    if (c.estado() == EstadoCobertura.FINALIZADO) {
      return lista;
    }
    LocalDate hoy = LocalDate.now(reloj.withZone(zona));
    if (c.estado() == EstadoCobertura.POR_CUBRIR) {
      lista.add(
          new Advertencia(
              TipoAdvertencia.SIN_REEMPLAZO,
              c.desde().isAfter(hoy)
                  ? "El grupo aún no tiene reemplazo."
                  : "El grupo está sin reemplazo y la ausencia ya empezó."));
    }
    if (c.hasta() != null && c.hasta().isBefore(hoy)) {
      lista.add(
          new Advertencia(
              TipoAdvertencia.TERMINO_VENCIDO,
              "La fecha final ya pasó y la cobertura sigue abierta."));
    } else if (c.hasta() != null && !c.hasta().isAfter(hoy.plusDays(DIAS_AVISO))) {
      lista.add(
          new Advertencia(
              TipoAdvertencia.POR_TERMINAR,
              "La cobertura termina en los próximos " + DIAS_AVISO + " días."));
    }
    if (c.reemplazo() != null) {
      List<String> choques = repositorio.choques(c.id(), c.reemplazo().id());
      if (!choques.isEmpty()) {
        lista.add(
            new Advertencia(
                TipoAdvertencia.CHOQUE_HORARIO,
                "El horario del reemplazo se cruza con: " + String.join(", ", choques) + "."));
      }
    }
    return lista;
  }

  private Cobertura buscar(long id) {
    return repositorio
        .cobertura(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "COBERTURA_NO_ENCONTRADA", "No existe la cobertura indicada."));
  }

  private static ErrorOperacion docenteInexistente() {
    return ErrorOperacion.datosInvalidos(
        "DOCENTE_INEXISTENTE", "El docente indicado no existe en el directorio.");
  }

  private static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}
