package bo.edu.uagrm.ficct.api.alertas;

import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Alerta;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Atencion;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.EstadoAlerta;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.NuevaAtencion;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Regla;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.ReglaRevisada;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.RespuestaAlertas;
import bo.edu.uagrm.ficct.api.alertas.AlertasRepositorio.Clave;
import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaService;
import bo.edu.uagrm.ficct.api.correspondencia.TipoCorrespondencia;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Advertencia;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Grupo;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.ResumenOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.TipoAdvertencia;
import bo.edu.uagrm.ficct.api.oferta.OfertaService;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.EstadoPlan;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.TodasLasPaginas;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.EstadoTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Temporada;
import bo.edu.uagrm.ficct.api.solicitudes.TemporadaService;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Alertas operativas (Incremento 7, MOD-15; FEAT-ANA-001). Se calculan al consultarlas a partir de
 * lo que ya entregan los módulos de origen: no se guardan, no cambian datos, no deciden y no se
 * envían. Lo único que se registra es la atención que anota una persona.
 */
@Service
public class AlertasService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_ALERTAS')";
  static final String ATENDER = "hasAuthority('PERM_ATENDER_ALERTAS')";

  static final String AVISO =
      "Las alertas informan; no resuelven, deciden ni envían nada. Atender una alerta deja una"
          + " constancia y no cambia el registro de origen.";

  private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final AlertasRepositorio repositorio;
  private final CorrespondenciaService correspondencia;
  private final TemporadaService temporadas;
  private final OfertaService ofertas;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;
  private final ZoneId zona;
  private final int limiteCapacidad;

  AlertasService(
      AlertasRepositorio repositorio,
      CorrespondenciaService correspondencia,
      TemporadaService temporadas,
      OfertaService ofertas,
      RegistroAuditoria auditoria,
      Clock reloj,
      @Value("${ficct.zona-horaria}") ZoneId zona,
      @Value("${ficct.oferta.capacidad-freno:100}") int limiteCapacidad) {
    this.repositorio = repositorio;
    this.correspondencia = correspondencia;
    this.temporadas = temporadas;
    this.ofertas = ofertas;
    this.auditoria = auditoria;
    this.reloj = reloj;
    this.zona = zona;
    this.limiteCapacidad = limiteCapacidad;
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public RespuestaAlertas vigentes(UsuarioAutenticado actor) {
    List<Regla> reglas =
        Arrays.stream(Regla.values())
            .filter(r -> MatrizPermisos.tienePermiso(actor.perfil(), r.consulta()))
            .toList();
    return new RespuestaAlertas(
        reloj.instant(),
        reglas.stream().map(r -> new ReglaRevisada(r, r.nombre(), r.descripcion())).toList(),
        conAtenciones(reglas.stream().flatMap(r -> calcular(r, actor).stream()).toList()),
        AVISO);
  }

  /** Registra lo que hizo una persona con una alerta vigente. El origen no se modifica. */
  @PreAuthorize(ATENDER)
  @Transactional
  public Alerta atender(NuevaAtencion s, UsuarioAutenticado actor, String ip) {
    if (!MatrizPermisos.tienePermiso(actor.perfil(), s.regla().consulta())
        || !MatrizPermisos.tienePermiso(actor.perfil(), s.regla().operacion())) {
      throw new AccessDeniedException("Sin permiso para atender alertas de " + s.regla());
    }
    Clave clave = new Clave(s.regla(), s.entidadId(), s.condicion());
    Alerta alerta = buscar(clave, actor);
    if (alerta.estado() == s.estado()) {
      throw ErrorOperacion.conflicto(
          "ALERTA_SIN_CAMBIO",
          s.estado() == EstadoAlerta.ATENDIDA
              ? "La alerta ya está atendida."
              : "La alerta ya está pendiente.");
    }
    long id = repositorio.insertar(s, alerta.motivo(), reloj.instant(), actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.ALERTA_ATENCION_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("alerta_atencion", id)
            .ip(ip)
            .detalle("regla", s.regla().name())
            .detalle("registro", String.valueOf(s.entidadId()))
            .detalle("estado", s.estado().name())
            .construir());
    return buscar(clave, actor);
  }

  private Alerta buscar(Clave clave, UsuarioAutenticado actor) {
    return conAtenciones(
            calcular(clave.regla(), actor).stream().filter(a -> Clave.de(a).equals(clave)).toList())
        .stream()
        .findFirst()
        .orElseThrow(() ->
            ErrorOperacion.conflicto(
                "ALERTA_NO_VIGENTE",
                "La alerta ya no se cumple: el registro cambió desde que la abrió."));
  }

  private List<Alerta> conAtenciones(List<Alerta> alertas) {
    Map<Clave, List<Atencion>> atenciones =
        repositorio.atenciones(alertas.stream().map(Alerta::entidadId).collect(Collectors.toSet()));
    return alertas.stream()
        .map(a -> {
          List<Atencion> suyas = atenciones.getOrDefault(Clave.de(a), List.of());
          return new Alerta(
              a.regla(),
              a.entidadId(),
              a.condicion(),
              a.titulo(),
              a.motivo(),
              a.factores(),
              a.fuente(),
              a.periodo(),
              a.desde(),
              a.limitacion(),
              suyas.isEmpty() ? EstadoAlerta.PENDIENTE : suyas.getFirst().estado(),
              a.puedeAtender(),
              suyas);
        })
        .sorted(Comparator.comparing(Alerta::desde).thenComparing(Alerta::entidadId))
        .toList();
  }

  // ---------- reglas ----------

  private List<Alerta> calcular(Regla regla, UsuarioAutenticado actor) {
    boolean puede = MatrizPermisos.tienePermiso(actor.perfil(), regla.operacion());
    return switch (regla) {
      case SEGUIMIENTO_VENCIDO -> seguimientos(puede);
      case SOLICITUDES_SIN_RESULTADO -> solicitudes(puede);
      case CAPACIDAD_SOBRE_LIMITE -> capacidades(puede);
    };
  }

  /** La misma condición de la bandeja de correspondencia (RF-08, DEC-F-015). */
  private List<Alerta> seguimientos(boolean puede) {
    return correspondencia.alertas(null).stream()
        .map(o -> {
          LocalDate fecha = o.fechaSeguimiento();
          return nueva(
              Regla.SEGUIMIENTO_VENCIDO,
              o.id(),
              fecha.toString(),
              "Oficio N.º " + o.id() + " sin respuesta registrada",
              "La fecha de seguimiento del oficio era el "
                  + FECHA.format(fecha)
                  + " y no hay una respuesta registrada.",
              List.of(
                  "Tipo: " + (o.tipo() == TipoCorrespondencia.RECIBIDA ? "recibido" : "emitido"),
                  "Fecha de seguimiento: " + FECHA.format(fecha),
                  "Respuesta registrada: no"),
              "Correspondencia",
              "Al " + FECHA.format(hoy()),
              fecha,
              "La respuesta pudo llegar y no estar registrada. La fecha la fijó el personal para"
                  + " este oficio: no es un plazo normativo.",
              puede);
        })
        .toList();
  }

  /** Sin plazo de resolución aprobado: solo señala lo que sigue sin resultado tras el cierre. */
  private List<Alerta> solicitudes(boolean puede) {
    List<Temporada> cerradas =
        TodasLasPaginas.de(
            n -> temporadas.listar(null, EstadoTemporada.CERRADA, n, TodasLasPaginas.TAMANO),
            p -> p.elementos());
    return cerradas.stream()
        .filter(t -> t.solicitudes().recibidas() + t.solicitudes().enRevision() > 0)
        .map(t -> {
          int recibidas = t.solicitudes().recibidas();
          int enRevision = t.solicitudes().enRevision();
          int sinResultado = recibidas + enRevision;
          return nueva(
              Regla.SOLICITUDES_SIN_RESULTADO,
              t.id(),
              t.hasta().toString(),
              t.tipoTramite().nombre() + ": solicitudes sin resultado",
              "La recepción cerró el "
                  + FECHA.format(t.hasta())
                  + (sinResultado == 1
                      ? " y queda 1 solicitud sin resultado registrado."
                      : " y quedan " + sinResultado + " solicitudes sin resultado registrado."),
              List.of(
                  "Cierre de la recepción: " + FECHA.format(t.hasta()),
                  "Recibidas: " + recibidas,
                  "En revisión: " + enRevision,
                  "Total de solicitudes: " + t.solicitudes().total()),
              "Solicitudes",
              "Periodo " + t.periodo(),
              t.hasta(),
              "No hay un plazo definido para resolver. El resultado pudo emitirse y no estar"
                  + " registrado.",
              puede);
        })
        .toList();
  }

  /** La misma advertencia de la oferta, solo en la última versión de un periodo no cerrado. */
  private List<Alerta> capacidades(boolean puede) {
    List<Alerta> alertas = new ArrayList<>();
    for (ResumenOferta o : ultimasVersiones(ofertas)) {
      if (o.estado() == EstadoPlan.CERRADO) {
        continue;
      }
      var detalle = ofertas.detalle(o.id());
      Set<Long> grupos = new HashSet<>();
      for (Advertencia a : detalle.advertencias()) {
        if (a.tipo() == TipoAdvertencia.CAPACIDAD_SOBRE_FRENO) {
          grupos.addAll(a.grupos());
        }
      }
      if (grupos.isEmpty()) {
        continue;
      }
      List<String> factores = new ArrayList<>();
      factores.add("Límite de aviso: " + limiteCapacidad + " por grupo");
      for (Grupo g : detalle.grupos()) {
        if (grupos.contains(g.id())) {
          factores.add(
              g.materiaSigla() + " grupo " + g.codigo() + ": capacidad de " + g.capacidad());
        }
      }
      factores.add("Aprobación del Vicedecano adjunta: no");
      alertas.add(
          nueva(
              Regla.CAPACIDAD_SOBRE_LIMITE,
              o.id(),
              "v" + o.numero(),
              "Oferta " + o.periodo() + ": grupos por encima del límite de aviso",
              (grupos.size() == 1 ? "1 grupo tiene" : grupos.size() + " grupos tienen")
                  + " una capacidad planificada mayor que "
                  + limiteCapacidad
                  + " y la oferta no tiene adjunta la aprobación del Vicedecano.",
              factores,
              "Oferta académica, versión " + o.numero(),
              "Periodo " + o.periodo(),
              LocalDate.ofInstant(o.registradoEn(), zona),
              "Es la capacidad planificada, no la cantidad de inscritos. El límite avisa y no"
                  + " impide registrar.",
              puede));
    }
    return alertas;
  }

  /** La última versión registrada de la oferta de cada carrera y periodo. */
  public static Collection<ResumenOferta> ultimasVersiones(OfertaService ofertas) {
    Map<String, ResumenOferta> ultimas = new LinkedHashMap<>();
    for (ResumenOferta o :
        TodasLasPaginas.de(
            n -> ofertas.listar(null, null, n, TodasLasPaginas.TAMANO), p -> p.elementos())) {
      ultimas.merge(
          o.carreraCodigo() + "|" + o.periodo(), o, (a, b) -> a.numero() >= b.numero() ? a : b);
    }
    return ultimas.values();
  }

  private static Alerta nueva(
      Regla regla,
      long entidadId,
      String condicion,
      String titulo,
      String motivo,
      List<String> factores,
      String fuente,
      String periodo,
      LocalDate desde,
      String limitacion,
      boolean puedeAtender) {
    return new Alerta(
        regla,
        entidadId,
        condicion,
        titulo,
        motivo,
        factores,
        fuente,
        periodo,
        desde,
        limitacion,
        EstadoAlerta.PENDIENTE,
        puedeAtender,
        List.of());
  }

  private LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), zona);
  }
}
