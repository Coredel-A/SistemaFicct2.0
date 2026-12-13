package bo.edu.uagrm.ficct.api.reportes;

import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.EstadoAlerta;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Regla;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.RespuestaAlertas;
import bo.edu.uagrm.ficct.api.alertas.AlertasService;
import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaService;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.DetalleOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Grupo;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.ResumenOferta;
import bo.edu.uagrm.ficct.api.oferta.OfertaService;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ResumenGestion;
import bo.edu.uagrm.ficct.api.poa.PoaService;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Area;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Cifra;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Columna;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.DatoNecesario;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Estimaciones;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Fila;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Filtro;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.OpcionArea;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Opciones;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Reporte;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Tabla;
import bo.edu.uagrm.ficct.api.reportes.ReportesDtos.Unidad;
import bo.edu.uagrm.ficct.api.reportes.ReportesRepositorio.EventosDelMes;
import bo.edu.uagrm.ficct.api.reportes.ReportesRepositorio.Extremos;
import bo.edu.uagrm.ficct.api.reportes.ReportesRepositorio.InventarioOferta;
import bo.edu.uagrm.ficct.api.reportes.ReportesRepositorio.OficiosDelMes;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.TodasLasPaginas;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ConteoTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Temporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudService;
import bo.edu.uagrm.ficct.api.solicitudes.TemporadaService;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reportes descriptivos por área, que también alimentan el tablero (Incremento 7, MOD-16;
 * FEAT-ANA-001). Reutiliza los servicios de cada módulo para no repetir sus reglas ni sus permisos;
 * un dato ausente se informa como ausente, no como cero.
 */
@Service
public class ReportesService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_REPORTES')";
  static final String EXPORTAR = "hasAuthority('PERM_EXPORTAR_REPORTES')";
  static final String ESTIMACIONES = "hasAuthority('PERM_CONSULTAR_ESTIMACIONES')";

  private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");

  private final ReportesRepositorio repositorio;
  private final CorrespondenciaService correspondencia;
  private final TemporadaService temporadas;
  private final SolicitudService solicitudes;
  private final OfertaService ofertas;
  private final PoaService poa;
  private final AlertasService alertas;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;
  private final ZoneId zona;

  ReportesService(
      ReportesRepositorio repositorio,
      CorrespondenciaService correspondencia,
      TemporadaService temporadas,
      SolicitudService solicitudes,
      OfertaService ofertas,
      PoaService poa,
      AlertasService alertas,
      RegistroAuditoria auditoria,
      Clock reloj,
      @Value("${ficct.zona-horaria}") ZoneId zona) {
    this.repositorio = repositorio;
    this.correspondencia = correspondencia;
    this.temporadas = temporadas;
    this.solicitudes = solicitudes;
    this.ofertas = ofertas;
    this.poa = poa;
    this.alertas = alertas;
    this.auditoria = auditoria;
    this.reloj = reloj;
    this.zona = zona;
  }

  // ---------- consulta ----------

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Opciones opciones(UsuarioAutenticado actor) {
    LocalDate hoy = hoy();
    return new Opciones(
        Arrays.stream(Area.values())
            .filter(a -> puede(actor, a.consulta()))
            .map(a -> new OpcionArea(a, a.titulo()))
            .toList(),
        hoy.withDayOfYear(1),
        hoy,
        puede(actor, Area.TRAMITES.consulta()) ? solicitudes.periodos() : List.of(),
        puede(actor, Area.OFERTA.consulta())
            ? ultimasOfertas().stream().map(ResumenOferta::periodo).distinct().toList()
            : List.of(),
        puede(actor, Area.POA.consulta())
            ? poa.gestiones(actor).stream().map(ResumenGestion::anio).toList()
            : List.of());
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Reporte reporte(Area area, Filtro filtro, UsuarioAutenticado actor) {
    return calcular(area, filtro, actor);
  }

  /** CSV del área con los mismos filtros y permisos de la consulta. Queda en la auditoría. */
  @PreAuthorize(CONSULTAR + " and " + EXPORTAR)
  @Transactional
  public String exportar(Area area, Filtro filtro, UsuarioAutenticado actor, String ip) {
    Reporte reporte = calcular(area, filtro, actor);
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.REPORTE_EXPORTADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("reporte", area.name())
            .ip(ip)
            .detalle("periodo", reporte.periodo())
            .construir());
    return ReporteCsv.de(reporte, zona);
  }

  /**
   * Por qué no hay estimaciones de demanda (RF-30, CU-29). No hay método, variable ni métrica
   * aprobados (DEC-T-006), ni datos de inscripción: solo se informa el inventario.
   */
  @PreAuthorize(ESTIMACIONES)
  @Transactional(readOnly = true)
  public Estimaciones estimaciones() {
    InventarioOferta oferta = repositorio.inventarioOferta();
    return new Estimaciones(
        false,
        reloj.instant(),
        "El sistema no tiene inscritos por materia con qué calcular ni comprobar una estimación, y"
            + " la Dirección aún no definió el método ni el error aceptable.",
        List.of(
            new DatoNecesario(
                "Inscritos por materia y periodo",
                "Ninguno: el sistema no los registra",
                "Una fuente autorizada, en datos agregados"),
            new DatoNecesario(
                "Oferta de varios periodos seguidos",
                oferta.periodos() == 0
                    ? "Ninguno"
                    : oferta.periodos() == 1 ? "1 periodo" : oferta.periodos() + " periodos",
                "Definir con la Dirección cuántos hacen falta"),
            new DatoNecesario(
                "Capacidad planificada por grupo",
                oferta.grupos() == 0
                    ? "No hay grupos registrados"
                    : oferta.conCapacidad() + " de " + oferta.grupos() + " grupos",
                oferta.grupos() > 0 && oferta.conCapacidad() == oferta.grupos()
                    ? "Nada en los grupos registrados"
                    : "Registrarla en los grupos que no la tienen"),
            new DatoNecesario(
                "Método y error aceptable",
                "Sin definir",
                "Decisión de la Dirección y del responsable técnico")));
  }

  // ---------- áreas ----------

  private Reporte calcular(Area area, Filtro filtro, UsuarioAutenticado actor) {
    if (!puede(actor, area.consulta())) {
      throw new AccessDeniedException("Sin permiso sobre la fuente del reporte " + area);
    }
    return switch (area) {
      case CORRESPONDENCIA -> deCorrespondencia(rango(filtro));
      case TRAMITES -> deTramites(texto(filtro.periodo()));
      case OFERTA -> deOferta(texto(filtro.periodo()));
      case POA -> dePoa(filtro.gestion(), actor);
      case EVENTOS -> deEventos(rango(filtro));
      case ALERTAS -> deAlertas(actor);
    };
  }

  private Reporte deCorrespondencia(Rango r) {
    List<OficiosDelMes> meses = repositorio.oficiosPorMes(r.desde(), r.hasta(), zona);
    boolean vacio = meses.isEmpty();
    long recibidos = meses.stream().mapToLong(OficiosDelMes::recibidos).sum();
    long emitidos = meses.stream().mapToLong(OficiosDelMes::emitidos).sum();
    long sinRespuesta = meses.stream().mapToLong(OficiosDelMes::sinRespuesta).sum();
    long vencidos =
        correspondencia.alertas(null).stream()
            .filter(o -> r.contiene(LocalDate.ofInstant(o.creadoEn(), zona)))
            .count();
    Map<YearMonth, OficiosDelMes> porMes =
        meses.stream().collect(Collectors.toMap(OficiosDelMes::mes, Function.identity()));
    List<Fila> filas = new ArrayList<>();
    for (YearMonth m : mesesCon(r, repositorio.extremosOficios(zona), vacio)) {
      OficiosDelMes o = porMes.get(m);
      filas.add(
          new Fila(
              MES.format(m), o == null ? valores(0, 0) : valores(o.recibidos(), o.emitidos())));
    }
    return new Reporte(
        Area.CORRESPONDENCIA,
        Area.CORRESPONDENCIA.titulo(),
        "Correspondencia, sin los oficios anulados",
        r.texto("fecha de registro"),
        repositorio.ultimoOficio(r.desde(), r.hasta(), zona),
        reloj.instant(),
        vacio,
        List.of(
            cantidad("registrados", "Oficios registrados", vacio ? null : recibidos + emitidos),
            cantidad("recibidos", "Recibidos", vacio ? null : recibidos),
            cantidad("emitidos", "Emitidos", vacio ? null : emitidos),
            cantidad("sinRespuesta", "Sin respuesta registrada", vacio ? null : sinRespuesta),
            cantidad(
                "seguimientoVencido",
                "Con seguimiento vencido",
                vacio ? null : vencidos,
                "Al " + FECHA.format(hoy()))),
        List.of(
            new Tabla(
                "mes",
                "Oficios registrados por mes",
                "Mes",
                columnas("Recibidos", "Emitidos"),
                filas)),
        List.of(),
        List.of(
            "«Sin respuesta registrada» no significa que el oficio necesite respuesta.",
            "Los meses empiezan en el primero con oficios en el sistema."));
  }

  private record Situacion(String nombre, ToIntFunction<ConteoTemporada> conteo) {}

  private static final List<Situacion> SITUACIONES =
      List.of(
          new Situacion("Recibidas", ConteoTemporada::recibidas),
          new Situacion("En revisión", ConteoTemporada::enRevision),
          new Situacion("Observadas", ConteoTemporada::observadas),
          new Situacion("Aprobadas", ConteoTemporada::aprobadas),
          new Situacion("Rechazadas", ConteoTemporada::rechazadas),
          new Situacion("Finalizadas", ConteoTemporada::finalizadas));

  private Reporte deTramites(String periodo) {
    Map<String, List<ConteoTemporada>> porTipo = new TreeMap<>();
    for (Temporada t :
        TodasLasPaginas.de(
            n -> temporadas.listar(null, null, n, TodasLasPaginas.TAMANO), p -> p.elementos())) {
      if (t.solicitudes().total() > 0 && (periodo == null || periodo.equals(t.periodo()))) {
        porTipo
            .computeIfAbsent(t.tipoTramite().nombre(), k -> new ArrayList<>())
            .add(t.solicitudes());
      }
    }
    List<ConteoTemporada> todas = porTipo.values().stream().flatMap(List::stream).toList();
    long total = suma(todas, ConteoTemporada::total);
    long sinResultado =
        suma(todas, ConteoTemporada::recibidas) + suma(todas, ConteoTemporada::enRevision);
    long registradas = repositorio.solicitudes(periodo);
    boolean vacio = total == 0;
    List<String> avisos =
        registradas == total
            ? List.of()
            : List.of(
                "Las cifras están incompletas: "
                    + (registradas - total)
                    + " de "
                    + registradas
                    + " solicitudes no pertenecen a una temporada de recepción y no se cuentan.");
    List<Fila> porSituacion =
        vacio
            ? List.of()
            : SITUACIONES.stream()
                .map(s -> new Fila(s.nombre(), valores(suma(todas, s.conteo()))))
                .toList();
    List<Fila> porTramite =
        porTipo.entrySet().stream()
            .map(e ->
                new Fila(
                    e.getKey(),
                    Stream.concat(
                            Stream.of(suma(e.getValue(), ConteoTemporada::total)),
                            SITUACIONES.stream().map(s -> suma(e.getValue(), s.conteo())))
                        .map(BigDecimal::valueOf)
                        .toList()))
            .toList();
    return new Reporte(
        Area.TRAMITES,
        Area.TRAMITES.titulo(),
        "Solicitudes de las temporadas de recepción, sin las anuladas",
        periodo == null ? "Todos los periodos académicos" : periodo,
        repositorio.ultimaSolicitud(periodo),
        reloj.instant(),
        vacio,
        List.of(
            cantidad("solicitudes", "Solicitudes", vacio ? null : total),
            cantidad(
                "sinResultado",
                "Sin resultado registrado",
                vacio ? null : sinResultado,
                "Recibidas y en revisión"),
            cantidad(
                "derivaciones",
                "Derivaciones sin respuesta registrada",
                vacio ? null : repositorio.derivacionesSinRespuesta(periodo),
                "Enviadas a otra unidad")),
        List.of(
            new Tabla(
                "situacion",
                "Solicitudes por situación",
                "Situación",
                columnas("Solicitudes"),
                porSituacion),
            new Tabla(
                "tipo",
                "Solicitudes por tipo de trámite y situación",
                "Tipo de trámite",
                columnas(
                    Stream.concat(Stream.of("Total"), SITUACIONES.stream().map(Situacion::nombre))
                        .toArray(String[]::new)),
                porTramite)),
        avisos,
        List.of(
            "La situación es la última registrada por el personal.",
            "Las solicitudes no miden la demanda de una materia."));
  }

  private static long suma(List<ConteoTemporada> conteos, ToIntFunction<ConteoTemporada> cual) {
    return conteos.stream().mapToLong(cual::applyAsInt).sum();
  }

  private Reporte deOferta(String pedido) {
    List<ResumenOferta> ultimas = ultimasOfertas();
    String periodo = pedido != null || ultimas.isEmpty() ? pedido : ultimas.getFirst().periodo();
    List<DetalleOferta> detalles =
        ultimas.stream()
            .filter(o -> o.periodo().equals(periodo))
            .map(o -> ofertas.detalle(o.id()))
            .toList();
    List<Grupo> grupos = detalles.stream().flatMap(d -> d.grupos().stream()).toList();
    boolean vacio = grupos.isEmpty();
    long conCapacidad = conCapacidad(grupos);
    List<String> avisos = new ArrayList<>();
    if (!vacio && conCapacidad == 0) {
      avisos.add(
          "Ningún grupo tiene capacidad registrada: no se puede informar la capacidad planificada.");
    } else if (conCapacidad < grupos.size()) {
      avisos.add(
          "La capacidad planificada está incompleta: "
              + (grupos.size() - conCapacidad)
              + " de "
              + grupos.size()
              + " grupos no la tienen registrada.");
    }
    Map<String, List<Grupo>> porSemestre = new LinkedHashMap<>();
    grupos.stream()
        .sorted(
            Comparator.comparing(
                Grupo::semestre, Comparator.nullsLast(Comparator.<Integer>naturalOrder())))
        .forEach(g ->
            porSemestre
                .computeIfAbsent(
                    g.semestre() == null ? "Sin semestre" : "Semestre " + g.semestre(),
                    k -> new ArrayList<>())
                .add(g));
    String versiones =
        detalles.stream()
            .map(d -> "versión " + d.oferta().numero())
            .distinct()
            .collect(Collectors.joining(", "));
    return new Reporte(
        Area.OFERTA,
        Area.OFERTA.titulo(),
        vacio ? "Oferta académica" : "Oferta académica, " + versiones + " (la última registrada)",
        periodo == null ? "Sin periodos registrados" : periodo,
        detalles.stream()
            .map(d -> d.oferta().registradoEn())
            .max(Comparator.naturalOrder())
            .orElse(null),
        reloj.instant(),
        vacio,
        List.of(
            cantidad("grupos", "Grupos", vacio ? null : (long) grupos.size()),
            cantidad(
                "materias",
                "Materias con grupos",
                vacio ? null : grupos.stream().map(Grupo::materiaSigla).distinct().count()),
            cantidad(
                "capacidad",
                "Capacidad planificada",
                capacidad(grupos),
                vacio
                    ? null
                    : "Según "
                        + conCapacidad
                        + " de "
                        + grupos.size()
                        + " grupos. No es matrícula"),
            cantidad(
                "sinDocente",
                "Grupos sin docente",
                vacio ? null : grupos.stream().filter(g -> g.docente() == null).count())),
        List.of(
            new Tabla(
                "semestre",
                "Grupos y capacidad planificada por semestre",
                "Semestre",
                columnas("Grupos", "Grupos con capacidad registrada", "Capacidad planificada"),
                porSemestre.entrySet().stream()
                    .map(e ->
                        new Fila(
                            e.getKey(),
                            valores(
                                e.getValue().size(),
                                conCapacidad(e.getValue()),
                                capacidad(e.getValue()))))
                    .toList())),
        avisos,
        List.of(
            "La capacidad es la planificada. El sistema no registra inscritos ni demanda.",
            "Registrar una oferta no la convierte en la oficial publicada."));
  }

  private static long conCapacidad(List<Grupo> grupos) {
    return grupos.stream().filter(g -> g.capacidad() != null).count();
  }

  /** Suma de las capacidades registradas; nula si ninguna lo está. */
  private static Long capacidad(List<Grupo> grupos) {
    return grupos.stream()
        .map(Grupo::capacidad)
        .filter(Objects::nonNull)
        .map(Integer::longValue)
        .reduce(Long::sum)
        .orElse(null);
  }

  /** La última versión de cada periodo; primero la registrada más recientemente. */
  private List<ResumenOferta> ultimasOfertas() {
    return AlertasService.ultimasVersiones(ofertas).stream()
        .sorted(Comparator.comparing(ResumenOferta::registradoEn).reversed())
        .toList();
  }

  private Reporte dePoa(Integer pedida, UsuarioAutenticado actor) {
    List<ResumenGestion> gestiones = poa.gestiones(actor);
    // Sin operador ternario: mezclar Integer e int desempaqueta el nulo cuando no hay gestiones.
    Integer ultima = gestiones.stream().findFirst().map(ResumenGestion::anio).orElse(null);
    Integer anio = pedida == null ? ultima : pedida;
    ResumenGestion g =
        gestiones.stream().filter(x -> Objects.equals(x.anio(), anio)).findFirst().orElse(null);
    boolean vacio = g == null;
    boolean conAvance = !vacio && g.conAvance() > 0;
    int faltan = vacio ? 0 : g.actividades() - g.conAvance();
    List<Cifra> cifras = new ArrayList<>();
    cifras.add(cantidad("actividades", "Actividades", vacio ? null : (long) g.actividades()));
    cifras.add(
        cantidad(
            "conAvance", "Actividades con avance registrado", vacio ? null : (long) g.conAvance()));
    cifras.add(
        new Cifra(
            "avance",
            "Avance físico promedio",
            conAvance ? g.avancePromedio() : null,
            Unidad.PORCENTAJE,
            conAvance && faltan > 0 ? "Las actividades sin avance cuentan como 0 %" : null));
    if (puede(actor, Permiso.VER_MONTOS_POA)) {
      cifras.add(monto("total", "Presupuesto total", vacio ? null : g.presupuestoTotal()));
      cifras.add(monto("asignado", "Presupuesto asignado", vacio ? null : g.presupuestoAsignado()));
      cifras.add(monto("ejecutado", "Monto ejecutado", conAvance ? g.montoEjecutado() : null));
    }
    List<String> avisos =
        faltan == 0
            ? List.of()
            : List.of(
                conAvance
                    ? faltan
                        + " de "
                        + g.actividades()
                        + " actividades no tienen avance registrado."
                    : "Ninguna actividad tiene avance registrado: no se puede informar el avance.");
    return new Reporte(
        Area.POA,
        Area.POA.titulo(),
        "POA de la gestión y sus últimos avances",
        anio == null ? "Sin gestiones registradas" : "Gestión " + anio,
        vacio ? null : repositorio.ultimoPoa(g.id()),
        reloj.instant(),
        vacio,
        cifras,
        List.of(
            new Tabla(
                "estado",
                "Actividades por estado",
                "Estado",
                columnas("Actividades"),
                vacio
                    ? List.of()
                    : List.of(
                        new Fila("Cumplidas", valores(g.cumplidas())),
                        new Fila("En curso", valores(g.enCurso())),
                        new Fila("Pendientes o sin avance", valores(g.pendientes()))))),
        avisos,
        List.of("Describe lo registrado; no pronostica ni reemplaza el cálculo contable."));
  }

  private Reporte deEventos(Rango r) {
    List<EventosDelMes> meses = repositorio.eventosPorMes(r.desde(), r.hasta());
    boolean vacio = meses.isEmpty();
    long eventos = meses.stream().mapToLong(EventosDelMes::eventos).sum();
    long asistentes = meses.stream().mapToLong(EventosDelMes::asistentes).sum();
    Map<YearMonth, EventosDelMes> porMes =
        meses.stream().collect(Collectors.toMap(EventosDelMes::mes, Function.identity()));
    List<Fila> filas = new ArrayList<>();
    for (YearMonth m : mesesCon(r, repositorio.extremosEventos(), vacio)) {
      EventosDelMes e = porMes.get(m);
      filas.add(
          new Fila(
              MES.format(m), e == null ? valores(0, 0) : valores(e.eventos(), e.asistentes())));
    }
    return new Reporte(
        Area.EVENTOS,
        Area.EVENTOS.titulo(),
        "Eventos de la memoria institucional",
        r.texto("fecha de inicio del evento"),
        repositorio.ultimoEvento(r.desde(), r.hasta()),
        reloj.instant(),
        vacio,
        List.of(
            cantidad("eventos", "Eventos", vacio ? null : eventos),
            cantidad(
                "asistentes",
                "Asistentes registrados",
                vacio ? null : asistentes,
                "Una persona cuenta una vez por evento")),
        List.of(
            new Tabla(
                "mes",
                "Eventos por mes",
                "Mes",
                columnas("Eventos", "Asistentes registrados"),
                filas)),
        List.of(),
        List.of(
            "Solo cuenta los asistentes registrados por el personal.",
            "Los meses empiezan en el primero con eventos en el sistema."));
  }

  /** Aquí el cero es un dato: las reglas se revisaron y ninguna se cumple. */
  private Reporte deAlertas(UsuarioAutenticado actor) {
    RespuestaAlertas r = alertas.vigentes(actor);
    Instant ultimaAtencion =
        r.alertas().stream()
            .flatMap(a -> a.atenciones().stream().limit(1))
            .map(a -> a.registradoEn())
            .max(Comparator.naturalOrder())
            .orElse(null);
    return new Reporte(
        Area.ALERTAS,
        Area.ALERTAS.titulo(),
        "Reglas revisadas sobre correspondencia, solicitudes y oferta",
        "Al " + FECHA.format(hoy()),
        ultimaAtencion,
        r.calculadoEn(),
        false,
        List.of(
            cantidad("pendientes", "Pendientes", contar(r, null, EstadoAlerta.PENDIENTE)),
            cantidad(
                "atendidas",
                "Atendidas que siguen vigentes",
                contar(r, null, EstadoAlerta.ATENDIDA))),
        List.of(
            new Tabla(
                "regla",
                "Alertas por regla",
                "Regla",
                columnas("Pendientes", "Atendidas"),
                r.reglas().stream()
                    .map(x ->
                        new Fila(
                            x.nombre(),
                            valores(
                                contar(r, x.regla(), EstadoAlerta.PENDIENTE),
                                contar(r, x.regla(), EstadoAlerta.ATENDIDA))))
                    .toList())),
        List.of(),
        List.of("Solo cuenta las alertas vigentes en el momento del cálculo.", r.aviso()));
  }

  private static long contar(RespuestaAlertas r, Regla regla, EstadoAlerta estado) {
    return r.alertas().stream()
        .filter(a -> regla == null || a.regla() == regla)
        .filter(a -> a.estado() == estado)
        .count();
  }

  // ---------- comunes ----------

  private record Rango(LocalDate desde, LocalDate hasta) {
    boolean contiene(LocalDate fecha) {
      return !fecha.isBefore(desde) && !fecha.isAfter(hasta);
    }

    String texto(String criterio) {
      return "Del " + FECHA.format(desde) + " al " + FECHA.format(hasta) + " (" + criterio + ")";
    }
  }

  /** Sin fechas, el año en curso hasta hoy. */
  private Rango rango(Filtro f) {
    LocalDate hasta = f.hasta() == null ? hoy() : f.hasta();
    LocalDate desde = f.desde() == null ? hasta.withDayOfYear(1) : f.desde();
    if (desde.isAfter(hasta)) {
      throw ErrorOperacion.datosInvalidos(
          "RANGO_FECHAS_INVALIDO", "La fecha «desde» no puede ser posterior a «hasta».");
    }
    return new Rango(desde, hasta);
  }

  /**
   * Meses del rango sobre los que se sabe algo: desde el primero con registros en el sistema hasta
   * hoy, o hasta el último registro si es posterior. Fuera de ahí un cero no sería un dato.
   */
  private List<YearMonth> mesesCon(Rango r, Extremos registros, boolean vacio) {
    if (vacio) {
      return List.of();
    }
    LocalDate conocido = mayor(registros.ultima(), hoy());
    YearMonth primero = YearMonth.from(mayor(r.desde(), registros.primera()));
    YearMonth ultimo = YearMonth.from(conocido.isBefore(r.hasta()) ? conocido : r.hasta());
    return Stream.iterate(primero, m -> !m.isAfter(ultimo), m -> m.plusMonths(1)).toList();
  }

  private static LocalDate mayor(LocalDate a, LocalDate b) {
    return a.isAfter(b) ? a : b;
  }

  private static Cifra cantidad(String clave, String nombre, Long valor) {
    return cantidad(clave, nombre, valor, null);
  }

  private static Cifra cantidad(String clave, String nombre, Long valor, String detalle) {
    return new Cifra(
        clave, nombre, valor == null ? null : BigDecimal.valueOf(valor), Unidad.CANTIDAD, detalle);
  }

  private static Cifra monto(String clave, String nombre, BigDecimal valor) {
    return new Cifra(clave, nombre, valor, Unidad.BOLIVIANOS, null);
  }

  private static List<Columna> columnas(String... nombres) {
    return Arrays.stream(nombres).map(n -> new Columna(n, Unidad.CANTIDAD)).toList();
  }

  /** Admite nulos: una cantidad sin datos. */
  private static List<BigDecimal> valores(Number... numeros) {
    return Arrays.stream(numeros)
        .map(n -> n == null ? null : BigDecimal.valueOf(n.longValue()))
        .toList();
  }

  private static boolean puede(UsuarioAutenticado actor, Permiso permiso) {
    return MatrizPermisos.tienePermiso(actor.perfil(), permiso);
  }

  private static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }

  private LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), zona);
  }
}
