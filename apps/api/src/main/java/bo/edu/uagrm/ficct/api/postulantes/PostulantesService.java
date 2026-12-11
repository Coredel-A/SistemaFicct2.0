package bo.edu.uagrm.ficct.api.postulantes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.postulantes.ArchivoCurriculum.ArchivoValidado;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ConfiguracionCurriculum;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.Curriculum;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.DetalleConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.DetallePostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.NuevaConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.NuevaPostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ResumenConvocatoria;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesDtos.ResumenPostulacion;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesRepositorio.ConvocatoriaCompleta;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesRepositorio.CurriculumAlmacenado;
import bo.edu.uagrm.ficct.api.postulantes.PostulantesRepositorio.PostulacionCompleta;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Convocatorias de postulantes docentes, postulaciones y CV (Incremento 5, MOD-10; RF-21, CU-21
 * parciales; DEC-F-014, DEC-F-024).
 *
 * <p>Estructura técnica reversible: Dirección registra cada convocatoria con sus fechas y el texto
 * de sus criterios, las postulaciones que recibe por correo y asocia manualmente el CV en PDF. El
 * sistema no integra el correo, no evalúa ni selecciona postulantes y no da de alta docentes
 * activos: este módulo no escribe ni lee el directorio de MOD-09. Estados, resultados, datos
 * mínimos y retención siguen pendientes.
 *
 * <p>La bitácora registra identificadores, nunca el nombre del postulante ni el del archivo.
 */
@Service
public class PostulantesService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_POSTULANTES')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_POSTULANTES')";
  static final String GESTIONAR_CV = "hasAuthority('PERM_GESTIONAR_CV_POSTULANTES')";

  static final String AVISO_CONVOCATORIA =
      "Los criterios son el texto registrado para esta convocatoria. No son reglas permanentes y"
          + " el sistema no evalúa ni selecciona postulantes.";

  static final String AVISO_POSTULACION =
      "Un postulante no es un docente activo. La evaluación, la selección y el alta en el"
          + " directorio docente son decisiones institucionales fuera de este registro.";

  /** CV listo para enviarse; quien lo recibe debe cerrar el flujo. */
  public record ContenidoCurriculum(
      Curriculum curriculum, String tipoContenido, InputStream flujo) {}

  private final PostulantesRepositorio repositorio;
  private final ArchivoCurriculum archivos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  PostulantesService(
      PostulantesRepositorio repositorio,
      ArchivoCurriculum archivos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.repositorio = repositorio;
    this.archivos = archivos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<ResumenConvocatoria> convocatorias(int pagina, int tamano) {
    return repositorio.convocatorias(pagina, tamano);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleConvocatoria convocatoria(long id) {
    ConvocatoriaCompleta c = buscarConvocatoria(id);
    return new DetalleConvocatoria(c.resumen(), c.criterios(), AVISO_CONVOCATORIA);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public DetalleConvocatoria registrarConvocatoria(
      NuevaConvocatoria s, UsuarioAutenticado actor, String ip) {
    if (s.fechaCierre().isBefore(s.fechaInicio())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHAS_INVALIDAS", "La fecha de cierre no puede ser anterior a la de inicio.");
    }
    long id =
        repositorio.insertarConvocatoria(
            s.titulo().strip(),
            s.fechaInicio(),
            s.fechaCierre(),
            s.criterios().strip(),
            reloj.instant(),
            actor.id());
    auditoria.registrar(
        EventoAuditoria.de(
                AccionAuditoria.CONVOCATORIA_DOCENTE_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("convocatoria_docente", id)
            .ip(ip)
            .detalle("fechaInicio", s.fechaInicio().toString())
            .detalle("fechaCierre", s.fechaCierre().toString())
            .construir());
    return convocatoria(id);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<ResumenPostulacion> postulaciones(long convocatoriaId, int pagina, int tamano) {
    buscarConvocatoria(convocatoriaId);
    return repositorio.postulaciones(convocatoriaId, pagina, tamano);
  }

  /**
   * Registra una postulación recibida junto con su CV en PDF, en una sola operación: sin un CV
   * válido no se registra la postulación. Una fecha de recepción fuera de las fechas de la
   * convocatoria se informa en el resumen, pero no se rechaza: cómo tratar esos casos no está
   * definido. Respeta la habilitación de cargas y los límites provisionales de DEC-T-002.
   */
  @PreAuthorize(REGISTRAR + " and " + GESTIONAR_CV)
  public DetallePostulacion registrarPostulacion(
      long convocatoriaId,
      NuevaPostulacion s,
      MultipartFile curriculum,
      UsuarioAutenticado actor,
      String ip) {
    transaccion.executeWithoutResult(estado -> buscarConvocatoria(convocatoriaId));
    archivos.exigirCargaHabilitada();
    ArchivoValidado validado = null;
    try {
      try {
        validado = archivos.validar(curriculum);
      } catch (ErrorOperacion e) {
        // Aún no existe la postulación: el rechazo se asocia a la convocatoria.
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.POSTULACION_CV_RECHAZADO, ResultadoAuditoria.FALLO)
                .actor(actor.id(), actor.nombreUsuario())
                .entidad("convocatoria_docente", convocatoriaId)
                .ip(ip)
                .detalle("motivo", e.codigo())
                .construir());
        throw e;
      }
      ArchivoValidado listo = validado;
      Long id =
          transaccion.execute(estado -> {
            Instant ahora = reloj.instant();
            long postulacionId =
                repositorio.insertarPostulacion(
                    convocatoriaId,
                    s.nombrePostulante().strip(),
                    s.fechaRecepcion(),
                    texto(s.observacion()),
                    ahora,
                    actor.id());
            auditoria.registrar(
                EventoAuditoria.de(
                        AccionAuditoria.POSTULACION_DOCENTE_REGISTRADA, ResultadoAuditoria.EXITO)
                    .actor(actor.id(), actor.nombreUsuario())
                    .entidad("postulacion_docente", postulacionId)
                    .ip(ip)
                    .detalle("convocatoriaId", String.valueOf(convocatoriaId))
                    .construir());
            guardarCurriculum(postulacionId, listo, actor, ip);
            return postulacionId;
          });
      return transaccion.execute(estado -> armarPostulacion(id));
    } finally {
      archivos.descartar(validado);
    }
  }

  /**
   * Detalle de una postulación con los metadatos de su CV. Exige además el permiso del CV porque
   * los metadatos (nombre del archivo) también identifican al postulante.
   */
  @PreAuthorize(CONSULTAR + " and " + GESTIONAR_CV)
  @Transactional(readOnly = true)
  public DetallePostulacion postulacion(long id) {
    return armarPostulacion(id);
  }

  @PreAuthorize(GESTIONAR_CV)
  public ConfiguracionCurriculum configuracionCurriculum() {
    return archivos.configuracion();
  }

  private void guardarCurriculum(
      long postulacionId, ArchivoValidado listo, UsuarioAutenticado actor, String ip) {
    String clave = archivos.guardar(listo);
    long curriculumId =
        repositorio.insertarCurriculum(
            postulacionId,
            listo.nombre(),
            "PDF",
            "application/pdf",
            listo.tamano(),
            listo.sha256(),
            clave,
            reloj.instant(),
            actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.POSTULACION_CV_AGREGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("postulacion_docente", postulacionId)
            .ip(ip)
            .detalle("curriculumId", String.valueOf(curriculumId))
            .detalle("tamanoBytes", String.valueOf(listo.tamano()))
            .detalle("sha256", listo.sha256())
            .construir());
  }

  /** Abre el CV completo para descargarlo (solo Dirección, DEC-F-014). La descarga se audita. */
  @PreAuthorize(GESTIONAR_CV)
  @Transactional
  public ContenidoCurriculum curriculum(
      long postulacionId, long curriculumId, UsuarioAutenticado actor, String ip) {
    CurriculumAlmacenado almacenado =
        repositorio
            .curriculum(postulacionId, curriculumId)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "CV_NO_ENCONTRADO", "La postulación no tiene el CV indicado."));
    InputStream flujo = archivos.abrir(almacenado.clave(), curriculumId);
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.POSTULACION_CV_DESCARGADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("postulacion_docente", postulacionId)
            .ip(ip)
            .detalle("curriculumId", String.valueOf(curriculumId))
            .construir());
    return new ContenidoCurriculum(almacenado.curriculum(), almacenado.tipoContenido(), flujo);
  }

  private DetallePostulacion armarPostulacion(long id) {
    PostulacionCompleta p = buscarPostulacion(id);
    return new DetallePostulacion(
        p.resumen(),
        p.convocatoriaTitulo(),
        p.observacion(),
        repositorio.curriculums(id),
        AVISO_POSTULACION);
  }

  private ConvocatoriaCompleta buscarConvocatoria(long id) {
    return repositorio
        .convocatoria(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "CONVOCATORIA_NO_ENCONTRADA", "No existe la convocatoria indicada."));
  }

  private PostulacionCompleta buscarPostulacion(long id) {
    return repositorio
        .postulacion(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "POSTULACION_NO_ENCONTRADA", "No existe la postulación indicada."));
  }

  private static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}
