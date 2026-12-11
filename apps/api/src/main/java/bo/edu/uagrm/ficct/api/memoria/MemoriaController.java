package bo.edu.uagrm.ficct.api.memoria;

import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.DetalleEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.DetallePasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.DetalleTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Evento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.MetaEventos;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevaPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoDocumentoEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoEstadoPasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoEstadoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoEvento;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoNumeroTitulo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoParticipante;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoTitulado;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.NuevoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Participante;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Pasantia;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.ResumenTitulados;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.TipoTrabajo;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Titulado;
import bo.edu.uagrm.ficct.api.memoria.MemoriaDtos.Trabajo;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Memoria institucional (Incremento 5, MOD-12). Sin modificación ni borrado. */
@RestController
public class MemoriaController {

  private final MemoriaService memoria;
  private final EventosService eventos;

  public MemoriaController(MemoriaService memoria, EventosService eventos) {
    this.memoria = memoria;
    this.eventos = eventos;
  }

  // ---------- titulados ----------

  @GetMapping("/api/titulados")
  public Pagina<Titulado> titulados(
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) Integer anio,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return memoria.titulados(texto, anio, pagina, tamano);
  }

  @GetMapping("/api/titulados/resumen")
  public ResumenTitulados resumenTitulados(
      @RequestParam(defaultValue = "2021") int desde,
      @RequestParam(defaultValue = "2026") int hasta) {
    return memoria.resumenTitulados(desde, hasta);
  }

  @GetMapping("/api/titulados/modalidades")
  public List<String> modalidades() {
    return memoria.modalidades();
  }

  @GetMapping("/api/titulados/{id}")
  public Titulado titulado(@PathVariable long id) {
    return memoria.titulado(id);
  }

  @PostMapping(value = "/api/titulados", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public Titulado registrarTitulado(
      @Valid @RequestPart("datos") NuevoTitulado datos,
      @RequestPart(value = "documento", required = false) MultipartFile acta,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return memoria.registrarTitulado(datos, acta, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/titulados/{id}/titulo")
  @ResponseStatus(HttpStatus.CREATED)
  public Titulado registrarNumeroTitulo(
      @PathVariable long id,
      @Valid @RequestBody NuevoNumeroTitulo datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return memoria.registrarNumeroTitulo(id, datos, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/titulados/{id}/acta")
  public ResponseEntity<InputStreamResource> acta(
      @PathVariable long id,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(memoria.acta(id, actor, request.getRemoteAddr()));
  }

  // ---------- trabajos de grado ----------

  @GetMapping("/api/trabajos-grado")
  public Pagina<Trabajo> trabajos(
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) TipoTrabajo tipo,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return memoria.trabajos(texto, tipo, pagina, tamano);
  }

  @GetMapping("/api/trabajos-grado/{id}")
  public DetalleTrabajo trabajo(@PathVariable long id) {
    return memoria.trabajo(id);
  }

  @PostMapping("/api/trabajos-grado")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleTrabajo registrarTrabajo(
      @Valid @RequestBody NuevoTrabajo datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return memoria.registrarTrabajo(datos, actor, request.getRemoteAddr());
  }

  @PostMapping("/api/trabajos-grado/{id}/estado")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleTrabajo cambiarEstadoTrabajo(
      @PathVariable long id,
      @Valid @RequestBody NuevoEstadoTrabajo datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return memoria.cambiarEstadoTrabajo(id, datos, actor, request.getRemoteAddr());
  }

  // ---------- pasantías ----------

  @GetMapping("/api/pasantias")
  public Pagina<Pasantia> pasantias(
      @RequestParam(required = false) String texto,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return memoria.pasantias(texto, pagina, tamano);
  }

  @GetMapping("/api/pasantias/{id}")
  public DetallePasantia pasantia(@PathVariable long id) {
    return memoria.pasantia(id);
  }

  @PostMapping(value = "/api/pasantias", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetallePasantia registrarPasantia(
      @Valid @RequestPart("datos") NuevaPasantia datos,
      @RequestPart(value = "documento", required = false) MultipartFile carta,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return memoria.registrarPasantia(datos, carta, actor, request.getRemoteAddr());
  }

  @PostMapping(value = "/api/pasantias/{id}/estado", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetallePasantia cambiarEstadoPasantia(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevoEstadoPasantia datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return memoria.cambiarEstadoPasantia(id, datos, documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/pasantias/{id}/documentos/{documentoId}")
  public ResponseEntity<InputStreamResource> documentoPasantia(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(
        memoria.documentoPasantia(id, documentoId, actor, request.getRemoteAddr()));
  }

  // ---------- eventos ----------

  @GetMapping("/api/eventos")
  public Pagina<Evento> eventos(
      @RequestParam(required = false) String texto,
      @RequestParam(required = false) Integer anio,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return eventos.eventos(texto, anio, pagina, tamano);
  }

  @GetMapping("/api/eventos/meta")
  public MetaEventos meta(@RequestParam int anio) {
    return eventos.meta(anio);
  }

  @GetMapping("/api/eventos/tipos")
  public List<String> tiposDeEvento() {
    return memoria.tiposDeEvento();
  }

  @GetMapping("/api/eventos/{id}")
  public DetalleEvento evento(@PathVariable long id) {
    return eventos.evento(id);
  }

  @PostMapping("/api/eventos")
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleEvento registrarEvento(
      @Valid @RequestBody NuevoEvento datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return eventos.registrar(datos, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/eventos/{id}/participantes")
  public Pagina<Participante> participantes(
      @PathVariable long id,
      @RequestParam(required = false) String texto,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "20") int tamano) {
    return eventos.participantes(id, texto, pagina, tamano);
  }

  @PostMapping("/api/eventos/{id}/participantes")
  @ResponseStatus(HttpStatus.CREATED)
  public Participante registrarParticipante(
      @PathVariable long id,
      @Valid @RequestBody NuevoParticipante datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return eventos.registrarParticipante(id, datos, actor, request.getRemoteAddr());
  }

  @PostMapping(
      value = "/api/eventos/{id}/documentos",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DetalleEvento agregarDocumento(
      @PathVariable long id,
      @Valid @RequestPart("datos") NuevoDocumentoEvento datos,
      @RequestPart(value = "documento", required = false) MultipartFile documento,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return eventos.agregarDocumento(id, datos, documento, actor, request.getRemoteAddr());
  }

  @GetMapping("/api/eventos/{id}/documentos/{documentoId}")
  public ResponseEntity<InputStreamResource> documentoEvento(
      @PathVariable long id,
      @PathVariable long documentoId,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return DocumentosPlanificacion.respuesta(
        eventos.documento(id, documentoId, actor, request.getRemoteAddr()));
  }
}
