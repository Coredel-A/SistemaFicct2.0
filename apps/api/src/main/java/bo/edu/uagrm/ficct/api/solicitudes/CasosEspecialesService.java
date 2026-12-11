package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Comparacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.CupoReferencia;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.CuposPeriodo;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Detalle;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.FilaComparacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LimiteMaterias;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaComparacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevoCupoReferencia;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevoLimiteMaterias;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.OrdenComparacion;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos especiales académicos (FEAT-SOL-001; RF-14, RF-15, RF-16 parcial; CU-14, CU-15, CU-16
 * parcial). El límite provisional de materias (DEC-F-003) solo existe aquí: no se aplica a otros
 * trámites. La comparación ordena y muestra datos de referencia; no acepta, rechaza, prioriza ni
 * asigna cupos (DEC-F-002, DEC-F-016). No se usa ningún umbral de PPA.
 */
@Service
public class CasosEspecialesService {

  static final String COMPARAR = "hasAuthority('PERM_COMPARAR_CASOS_ESPECIALES')";
  static final String CONFIGURAR_LIMITE = "hasAuthority('PERM_CONFIGURAR_LIMITE_MATERIAS')";
  static final String REGISTRAR_CUPOS = "hasAuthority('PERM_REGISTRAR_CUPOS_REFERENCIA')";

  static final String TIPO_CASO_ESPECIAL = "CASO_ESPECIAL_ACADEMICO";

  /** Texto fijo que acompaña la comparación (también lo muestra la interfaz). */
  static final String AVISO =
      "Vista de apoyo para la deliberación de las autoridades. Incluye todas las solicitudes del"
          + " periodo. El orden no admite, rechaza ni prioriza: la decisión es humana y se registra"
          + " por separado.";

  private final SolicitudRepositorio repositorio;
  private final EnsambladorSolicitud solicitudes;
  private final RegistroAuditoria auditoria;

  CasosEspecialesService(
      SolicitudRepositorio repositorio,
      EnsambladorSolicitud solicitudes,
      RegistroAuditoria auditoria) {
    this.repositorio = repositorio;
    this.solicitudes = solicitudes;
    this.auditoria = auditoria;
  }

  // ---------- límite de materias ----------

  @PreAuthorize(SolicitudService.CONSULTAR)
  @Transactional(readOnly = true)
  public LimiteMaterias limiteMaterias() {
    return new LimiteMaterias(
        repositorio.limiteVigente(solicitudes.hoy()).orElse(null), repositorio.historialLimite());
  }

  /**
   * Registra un valor nuevo del límite con vigencia, motivo, actor y fecha. No modifica valores
   * anteriores ni el límite ya aplicado a solicitudes registradas, y no admite vigencia
   * retroactiva.
   */
  @PreAuthorize(CONFIGURAR_LIMITE)
  @Transactional
  public LimiteMaterias cambiarLimite(NuevoLimiteMaterias s, UsuarioAutenticado actor, String ip) {
    if (s.vigenteDesde().isBefore(solicitudes.hoy())) {
      throw ErrorOperacion.datosInvalidos(
          "VIGENCIA_RETROACTIVA",
          "La vigencia no puede ser anterior a hoy: un cambio no reescribe periodos pasados.");
    }
    var anterior = repositorio.limiteVigente(solicitudes.hoy());
    long id =
        repositorio.insertarLimite(
            s.valor(),
            s.vigenteDesde(),
            s.motivo().strip(),
            SolicitudService.texto(s.fuente()),
            solicitudes.reloj().instant(),
            actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.LIMITE_MATERIAS_MODIFICADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("parametro_historial", id)
            .ip(ip)
            .detalle("anterior", anterior.map(v -> String.valueOf(v.valor())).orElse("ninguno"))
            .detalle("nuevo", String.valueOf(s.valor()))
            .detalle("vigenteDesde", s.vigenteDesde().toString())
            .construir());
    return limiteMaterias();
  }

  // ---------- cupos de referencia ----------

  @PreAuthorize(SolicitudService.CONSULTAR)
  @Transactional(readOnly = true)
  public CuposPeriodo cupos(String periodo) {
    String p = periodoRequerido(periodo);
    List<CupoReferencia> historial = repositorio.cupos(p);
    return new CuposPeriodo(p, vigentes(historial), historial);
  }

  /** Registra un valor de cupos con su origen; el anterior se conserva en el historial. */
  @PreAuthorize(REGISTRAR_CUPOS)
  @Transactional
  public CuposPeriodo registrarCupo(NuevoCupoReferencia s, UsuarioAutenticado actor, String ip) {
    String periodo = s.periodo().strip();
    long id =
        repositorio.insertarCupo(
            periodo,
            s.materia().strip(),
            SolicitudService.texto(s.grupo()),
            s.cuposDisponibles(),
            s.origen().strip(),
            SolicitudService.texto(s.observacion()),
            solicitudes.reloj().instant(),
            actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.CUPO_REFERENCIA_REGISTRADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("cupo_referencia", id)
            .ip(ip)
            .detalle("periodo", periodo)
            .construir());
    return cupos(periodo);
  }

  // ---------- comparación ----------

  /**
   * Todas las solicitudes de casos especiales del periodo, ordenadas según se pida, junto con los
   * cupos de referencia por materia. Las solicitudes sin PPA se muestran al final en el orden por
   * PPA. La consulta se audita porque presenta PPA de varias personas.
   */
  @PreAuthorize(COMPARAR)
  @Transactional
  public Comparacion comparar(
      String periodo, OrdenComparacion orden, UsuarioAutenticado actor, String ip) {
    String p = periodoRequerido(periodo);
    OrdenComparacion criterio = orden == null ? OrdenComparacion.PPA_DESCENDENTE : orden;
    List<Detalle> detalles =
        repositorio.idsPorTipoYPeriodo(TIPO_CASO_ESPECIAL, p).stream()
            .map(solicitudes::detalle)
            .sorted(comparador(criterio))
            .toList();

    Map<BigDecimal, Long> porPpa = new java.util.HashMap<>();
    detalles.stream()
        .map(Detalle::ppa)
        .filter(Objects::nonNull)
        .forEach(v -> porPpa.merge(v.stripTrailingZeros(), 1L, Long::sum));

    List<FilaComparacion> filas = new ArrayList<>();
    int posicion = 1;
    for (Detalle d : detalles) {
      filas.add(
          new FilaComparacion(
              posicion++,
              d.id(),
              d.estudianteNombre(),
              d.estudianteRegistro(),
              d.ppa(),
              d.ppa() != null && porPpa.get(d.ppa().stripTrailingZeros()) > 1,
              d.fechaRecepcion(),
              d.materias(),
              d.limiteMaterias(),
              d.indicadores()));
    }

    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.COMPARACION_CASOS_CONSULTADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("casos_especiales", p)
            .ip(ip)
            .detalle("solicitudes", String.valueOf(filas.size()))
            .construir());

    return new Comparacion(
        p,
        criterio,
        AVISO,
        repositorio.limiteVigente(solicitudes.hoy()).orElse(null),
        filas.size(),
        (int) detalles.stream().filter(d -> d.ppa() == null).count(),
        filas,
        materias(detalles, vigentes(repositorio.cupos(p))));
  }

  private static Comparator<Detalle> comparador(OrdenComparacion orden) {
    Comparator<Detalle> porId = Comparator.comparingLong(Detalle::id);
    return switch (orden) {
      case PPA_DESCENDENTE ->
          Comparator.comparing(
                  Detalle::ppa, Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder()))
              .thenComparing(porId);
      case PPA_ASCENDENTE ->
          Comparator.comparing(
                  Detalle::ppa, Comparator.nullsLast(Comparator.<BigDecimal>naturalOrder()))
              .thenComparing(porId);
      case FECHA_RECEPCION -> Comparator.comparing(Detalle::fechaRecepcion).thenComparing(porId);
    };
  }

  /** Materias solicitadas en el periodo y materias con cupos registrados, con su cupo vigente. */
  private static List<MateriaComparacion> materias(
      List<Detalle> detalles, List<CupoReferencia> cupos) {
    Map<String, MateriaSolicitada> nombres = new LinkedHashMap<>();
    Map<String, Integer> conteo = new LinkedHashMap<>();
    for (Detalle d : detalles) {
      // Una solicitud cuenta una vez por materia y grupo aunque los repita.
      Map<String, MateriaSolicitada> propias = new LinkedHashMap<>();
      d.materias().forEach(m -> propias.putIfAbsent(clave(m.materia(), m.grupo()), m));
      propias.forEach((k, m) -> {
        nombres.putIfAbsent(k, m);
        conteo.merge(k, 1, Integer::sum);
      });
    }
    Map<String, CupoReferencia> porClave = new LinkedHashMap<>();
    for (CupoReferencia c : cupos) {
      String k = clave(c.materia(), c.grupo());
      porClave.put(k, c);
      nombres.putIfAbsent(k, new MateriaSolicitada(c.materia(), c.grupo()));
    }
    List<MateriaComparacion> resultado = new ArrayList<>();
    nombres.forEach((k, m) -> {
      CupoReferencia c = porClave.get(k);
      resultado.add(
          new MateriaComparacion(
              m.materia(),
              m.grupo(),
              conteo.getOrDefault(k, 0),
              c == null ? null : c.cuposDisponibles(),
              c == null ? null : c.origen(),
              c == null ? null : c.registradoEn()));
    });
    resultado.sort(
        Comparator.comparing((MateriaComparacion m) -> m.materia().toUpperCase(Locale.ROOT))
            .thenComparing(m -> m.grupo() == null ? "" : m.grupo().toUpperCase(Locale.ROOT)));
    return resultado;
  }

  /** Último valor por materia y grupo (el historial llega del más reciente al más antiguo). */
  private static List<CupoReferencia> vigentes(List<CupoReferencia> historial) {
    Map<String, CupoReferencia> ultimo = new LinkedHashMap<>();
    for (CupoReferencia c : historial) {
      ultimo.putIfAbsent(clave(c.materia(), c.grupo()), c);
    }
    return List.copyOf(ultimo.values());
  }

  /** Comparación sin distinguir mayúsculas ni espacios exteriores (no hay catálogo de materias). */
  private static String clave(String materia, String grupo) {
    return materia.strip().toUpperCase(Locale.ROOT)
        + "|"
        + (grupo == null ? "" : grupo.strip().toUpperCase(Locale.ROOT));
  }

  private static String periodoRequerido(String periodo) {
    String p = SolicitudService.texto(periodo);
    if (p == null || p.length() > 20) {
      throw ErrorOperacion.datosInvalidos(
          "PERIODO_REQUERIDO", "Indique el periodo (máximo 20 caracteres).");
    }
    return p;
  }
}
