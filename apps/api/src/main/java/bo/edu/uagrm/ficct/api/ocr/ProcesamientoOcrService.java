package bo.edu.uagrm.ficct.api.ocr;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.AdjuntoProcesable;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Configuracion;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Detalle;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Estado;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Resumen;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudProcesamiento;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.SolicitudValidacion;
import bo.edu.uagrm.ficct.api.ocr.OcrDtos.Version;
import bo.edu.uagrm.ficct.api.ocr.OcrRepositorio.AdjuntoOrigen;
import bo.edu.uagrm.ficct.api.ocr.OcrRepositorio.Bloqueo;
import bo.edu.uagrm.ficct.api.ocr.OcrRepositorio.Extra;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * OCR de adjuntos de correspondencia (FEAT-DOC-001; CU-24, CU-25; RF-25, RF-26).
 *
 * <p>Cada operación exige su permiso de OCR y, además, poder consultar el registro de origen
 * ({@code CONSULTAR_CORRESPONDENCIA}). El texto extraído es un resultado derivado: no se considera
 * validado hasta que una persona lo confirma, y solo entonces entra en el índice de búsqueda.
 */
@Service
public class ProcesamientoOcrService {

  /** Acceso al registro de origen: la única fuente implementada es la correspondencia. */
  private static final String ORIGEN = " and hasAuthority('PERM_CONSULTAR_CORRESPONDENCIA')";

  static final String PROCESAR = "hasAuthority('PERM_PROCESAR_OCR')" + ORIGEN;
  static final String REVISAR =
      "hasAuthority('PERM_PROCESAR_OCR') and hasAuthority('PERM_REVISAR_OCR')" + ORIGEN;

  /** Cuántos segmentos de menor confianza se devuelven (presentación, no umbral). */
  static final int SEGMENTOS_MOSTRADOS = 50;

  private final OcrRepositorio repositorio;
  private final EjecutorOcr ejecutor;
  private final PropiedadesOcr propiedades;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;
  private final Clock reloj;

  public ProcesamientoOcrService(
      OcrRepositorio repositorio,
      EjecutorOcr ejecutor,
      PropiedadesOcr propiedades,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion,
      Clock reloj) {
    this.repositorio = repositorio;
    this.ejecutor = ejecutor;
    this.propiedades = propiedades;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
    this.reloj = reloj;
  }

  @PreAuthorize(PROCESAR)
  public Configuracion configuracion() {
    return new Configuracion(
        propiedades.habilitado(),
        MotorOcr.FORMATOS_ADMITIDOS.stream().map(Enum::name).sorted().toList());
  }

  @PreAuthorize(PROCESAR)
  public Pagina<Resumen> listar(Estado estado, Long correspondenciaId, int pagina, int tamano) {
    return repositorio.listar(estado, correspondenciaId, pagina, tamano);
  }

  @PreAuthorize(PROCESAR)
  public List<AdjuntoProcesable> adjuntos(long correspondenciaId) {
    if (!repositorio.correspondenciaExiste(correspondenciaId)) {
      throw ErrorOperacion.noEncontrado(
          "CORRESPONDENCIA_NO_ENCONTRADA", "No existe el registro de correspondencia.");
    }
    return repositorio.adjuntosDe(correspondenciaId);
  }

  /** Crea el procesamiento PENDIENTE y lo encola; responde sin esperar al motor (RNF-15). */
  @PreAuthorize(PROCESAR)
  public Resumen solicitar(SolicitudProcesamiento solicitud, UsuarioAutenticado actor, String ip) {
    long correspondenciaId = solicitud.correspondenciaId();
    long adjuntoId = solicitud.adjuntoId();
    if (!propiedades.habilitado()) {
      rechazar(actor, ip, adjuntoId, "OCR_NO_DISPONIBLE");
      throw ErrorOperacion.conflicto(
          "OCR_NO_DISPONIBLE",
          "El procesamiento OCR no está habilitado. El documento y el registro siguen disponibles"
              + " para la gestión manual.");
    }
    AdjuntoOrigen adjunto =
        repositorio
            .adjunto(correspondenciaId, adjuntoId)
            .orElseThrow(() ->
                ErrorOperacion.noEncontrado(
                    "ADJUNTO_NO_ENCONTRADO", "No existe el adjunto en este registro."));
    FormatoDocumento formato = FormatoDocumento.valueOf(adjunto.formato());
    if (!MotorOcr.FORMATOS_ADMITIDOS.contains(formato)) {
      rechazar(actor, ip, adjuntoId, "FORMATO_NO_ADMITIDO_OCR");
      throw new ErrorOperacion(
          HttpStatus.UNPROCESSABLE_CONTENT,
          "FORMATO_NO_ADMITIDO_OCR",
          "Solo se procesan con OCR documentos PDF e imágenes JPEG, PNG o TIFF. Las hojas de"
              + " cálculo y los documentos de texto no se tratan como texto OCR.");
    }
    long id;
    try {
      id =
          transaccion.execute(estado -> {
            Instant ahora = reloj.instant();
            if (repositorio.vigenteDe(adjuntoId).isPresent()) {
              throw yaSolicitado();
            }
            long nuevo =
                repositorio.insertar(
                    correspondenciaId, adjuntoId, adjunto.sha256(), ahora, actor.id());
            auditoria.registrar(
                EventoAuditoria.de(AccionAuditoria.OCR_SOLICITADO, ResultadoAuditoria.EXITO)
                    .actor(actor.id(), actor.nombreUsuario())
                    .entidad("ocr_procesamiento", nuevo)
                    .ip(ip)
                    .detalle("correspondencia", String.valueOf(correspondenciaId))
                    .detalle("adjunto", String.valueOf(adjuntoId))
                    .construir());
            return nuevo;
          });
    } catch (DuplicateKeyException e) {
      // Otra persona lo pidió al mismo tiempo: el índice único lo impide.
      throw yaSolicitado();
    }
    ejecutor.encolar(id);
    return repositorio.resumen(id).orElseThrow();
  }

  @PreAuthorize(PROCESAR)
  public Detalle detalle(long id) {
    Resumen resumen = repositorio.resumen(id).orElseThrow(() -> noEncontrado(id));
    Extra extra = repositorio.extra(id);
    List<Version> versiones = repositorio.versiones(id);
    Integer versionActual = versiones.isEmpty() ? null : versiones.getLast().numero();
    String texto =
        versionActual == null ? null : repositorio.textoVersion(id, versionActual).orElse(null);
    boolean puedeReprocesar =
        resumen.estado() == Estado.FALLIDO && repositorio.vigenteDe(resumen.adjuntoId()).isEmpty();
    return new Detalle(
        resumen,
        extra.mensajeError(),
        extra.motor(),
        extra.paginas(),
        extra.iniciadoEn(),
        extra.finalizadoEn(),
        extra.validadoEn(),
        extra.validadoPor(),
        versionActual,
        texto,
        versiones,
        repositorio.segmentosMenorConfianza(id, SEGMENTOS_MOSTRADOS),
        repositorio.totalSegmentos(id),
        puedeReprocesar);
  }

  /** Registra una versión corregida. Exige la versión sobre la que se trabajó (sin pisar otra). */
  @PreAuthorize(REVISAR)
  public Detalle corregir(
      long id, SolicitudCorreccion solicitud, UsuarioAutenticado actor, String ip) {
    String texto = solicitud.texto();
    if (texto.isBlank()) {
      throw ErrorOperacion.datosInvalidos(
          "TEXTO_VACIO", "El texto corregido no puede quedar vacío.");
    }
    transaccion.executeWithoutResult(estado -> {
      Bloqueo bloqueo = enRevision(id);
      if (solicitud.versionBase() != bloqueo.versionActual()) {
        throw versionDesactualizada(bloqueo.versionActual());
      }
      String actual = repositorio.textoVersion(id, bloqueo.versionActual()).orElse("");
      if (actual.equals(texto)) {
        throw ErrorOperacion.datosInvalidos(
            "SIN_CAMBIOS", "El texto no tiene cambios respecto de la versión actual.");
      }
      int numero = bloqueo.versionActual() + 1;
      repositorio.insertarCorreccion(id, numero, texto, reloj.instant(), actor.id());
      auditoria.registrar(
          EventoAuditoria.de(AccionAuditoria.OCR_TEXTO_CORREGIDO, ResultadoAuditoria.EXITO)
              .actor(actor.id(), actor.nombreUsuario())
              .entidad("ocr_procesamiento", id)
              .ip(ip)
              .detalle("version", String.valueOf(numero))
              .construir());
    });
    return detalle(id);
  }

  /** Confirma una versión: el procesamiento queda VALIDADO y el texto entra en la búsqueda. */
  @PreAuthorize(REVISAR)
  public Detalle validar(
      long id, SolicitudValidacion solicitud, UsuarioAutenticado actor, String ip) {
    transaccion.executeWithoutResult(estado -> {
      Bloqueo bloqueo = enRevision(id);
      if (solicitud.version() != bloqueo.versionActual()) {
        throw versionDesactualizada(bloqueo.versionActual());
      }
      repositorio.validar(bloqueo, solicitud.version(), reloj.instant(), actor.id());
      auditoria.registrar(
          EventoAuditoria.de(AccionAuditoria.OCR_TEXTO_VALIDADO, ResultadoAuditoria.EXITO)
              .actor(actor.id(), actor.nombreUsuario())
              .entidad("ocr_procesamiento", id)
              .ip(ip)
              .detalle("version", String.valueOf(solicitud.version()))
              .detalle("correspondencia", String.valueOf(bloqueo.correspondenciaId()))
              .construir());
    });
    return detalle(id);
  }

  private Bloqueo enRevision(long id) {
    Bloqueo bloqueo = repositorio.bloquear(id).orElseThrow(() -> noEncontrado(id));
    switch (bloqueo.estado()) {
      case EXTRAIDO -> {
        return bloqueo;
      }
      case VALIDADO ->
          throw ErrorOperacion.conflicto(
              "TEXTO_YA_VALIDADO",
              "El texto ya fue validado. La corrección de un texto validado no está definida.");
      case FALLIDO ->
          throw ErrorOperacion.conflicto(
              "PROCESAMIENTO_FALLIDO", "El procesamiento falló: no hay texto que revisar.");
      default ->
          throw ErrorOperacion.conflicto(
              "PROCESAMIENTO_EN_CURSO", "El documento todavía se está procesando.");
    }
  }

  private void rechazar(UsuarioAutenticado actor, String ip, long adjuntoId, String motivo) {
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.OCR_RECHAZADO, ResultadoAuditoria.FALLO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("correspondencia_adjunto", adjuntoId)
            .ip(ip)
            .detalle("motivo", motivo)
            .construir());
  }

  private static ErrorOperacion yaSolicitado() {
    return ErrorOperacion.conflicto(
        "OCR_YA_SOLICITADO",
        "Este documento ya tiene un procesamiento en curso, pendiente de revisión o validado.");
  }

  private static ErrorOperacion versionDesactualizada(int actual) {
    return ErrorOperacion.conflicto(
        "VERSION_DESACTUALIZADA",
        "Otra persona registró una versión más reciente del texto (versión "
            + actual
            + "). Vuelva a cargar el texto antes de continuar.");
  }

  private static ErrorOperacion noEncontrado(long id) {
    return ErrorOperacion.noEncontrado(
        "PROCESAMIENTO_NO_ENCONTRADO", "No existe el procesamiento OCR " + id + ".");
  }
}
