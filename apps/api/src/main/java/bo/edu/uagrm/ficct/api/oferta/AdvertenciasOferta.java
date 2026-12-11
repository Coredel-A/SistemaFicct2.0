package bo.edu.uagrm.ficct.api.oferta;

import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Advertencia;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Grupo;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.Sesion;
import bo.edu.uagrm.ficct.api.oferta.OfertaDtos.TipoAdvertencia;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Advertencias consultivas de una oferta (FEAT-ACAD-001, criterio 6): datos incompletos y cruces de
 * horario. Solo informan; el sistema no cambia horarios, docentes ni grupos.
 *
 * <p>No se advierten cruces entre grupos de un mismo semestre: varios grupos de una materia o de un
 * semestre se abren justamente para ofrecer horarios alternativos.
 */
final class AdvertenciasOferta {

  private static final String[] DIAS = {
    "", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"
  };

  private AdvertenciasOferta() {}

  static List<Advertencia> de(List<Grupo> grupos) {
    return de(grupos, Integer.MAX_VALUE, true);
  }

  /**
   * Advertencias, incluida la de capacidad mayor que el freno mientras la oferta no tenga adjunta
   * la aprobación del Vicedecano (definición del 2026-12-11). No bloquea el registro.
   */
  static List<Advertencia> de(List<Grupo> grupos, int freno, boolean conAprobacion) {
    List<Advertencia> resultado = new ArrayList<>();
    if (!conAprobacion) {
      for (Grupo g : grupos) {
        if (g.capacidad() != null && g.capacidad() > freno) {
          resultado.add(
              new Advertencia(
                  TipoAdvertencia.CAPACIDAD_SOBRE_FRENO,
                  nombre(g)
                      + ": capacidad de "
                      + g.capacidad()
                      + ", mayor que el freno de "
                      + freno
                      + ". Adjunte la aprobación del Vicedecano.",
                  List.of(g.id())));
        }
      }
    }
    Map<Long, List<Grupo>> porDocente = new LinkedHashMap<>();
    for (Grupo g : grupos) {
      if (g.docente() == null) {
        resultado.add(
            new Advertencia(
                TipoAdvertencia.GRUPO_SIN_DOCENTE,
                nombre(g) + ": sin docente asignado.",
                List.of(g.id())));
      } else {
        porDocente.computeIfAbsent(g.docente().id(), k -> new ArrayList<>()).add(g);
      }
      if (g.sesiones().isEmpty()) {
        resultado.add(
            new Advertencia(
                TipoAdvertencia.GRUPO_SIN_HORARIO,
                nombre(g) + ": sin sesiones de horario.",
                List.of(g.id())));
      }
      List<Sesion> s = g.sesiones();
      for (int i = 0; i < s.size(); i++) {
        for (int j = i + 1; j < s.size(); j++) {
          if (seCruzan(s.get(i), s.get(j))) {
            resultado.add(
                new Advertencia(
                    TipoAdvertencia.SESIONES_SOLAPADAS,
                    nombre(g) + ": dos sesiones se cruzan el " + franja(s.get(i), s.get(j)) + ".",
                    List.of(g.id())));
          }
        }
      }
    }
    for (List<Grupo> delDocente : porDocente.values()) {
      for (int i = 0; i < delDocente.size(); i++) {
        for (int j = i + 1; j < delDocente.size(); j++) {
          Grupo a = delDocente.get(i);
          Grupo b = delDocente.get(j);
          primerCruce(a, b)
              .ifPresent(franja ->
                  resultado.add(
                      new Advertencia(
                          TipoAdvertencia.DOCENTE_SOLAPADO,
                          a.docente().nombreCompleto()
                              + " tiene "
                              + nombre(a)
                              + " y "
                              + nombre(b)
                              + " a la vez el "
                              + franja
                              + ".",
                          List.of(a.id(), b.id()))));
        }
      }
    }
    return resultado;
  }

  private static Optional<String> primerCruce(Grupo a, Grupo b) {
    for (Sesion x : a.sesiones()) {
      for (Sesion y : b.sesiones()) {
        if (seCruzan(x, y)) {
          return Optional.of(franja(x, y));
        }
      }
    }
    return Optional.empty();
  }

  static boolean seCruzan(Sesion a, Sesion b) {
    return a.dia() == b.dia()
        && a.horaInicio().isBefore(b.horaFin())
        && b.horaInicio().isBefore(a.horaFin());
  }

  private static String franja(Sesion a, Sesion b) {
    LocalTime inicio = a.horaInicio().isAfter(b.horaInicio()) ? a.horaInicio() : b.horaInicio();
    LocalTime fin = a.horaFin().isBefore(b.horaFin()) ? a.horaFin() : b.horaFin();
    return DIAS[a.dia()] + " de " + inicio + " a " + fin;
  }

  private static String nombre(Grupo g) {
    return g.materiaSigla() + " grupo " + g.codigo();
  }
}
