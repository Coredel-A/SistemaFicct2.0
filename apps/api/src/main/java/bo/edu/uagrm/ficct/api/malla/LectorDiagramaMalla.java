package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.malla.BorradorDtos.LecturaMalla;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.MateriaBorrador;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.PaginaLeida;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.Trozo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Malla dibujada en un PDF o una imagen, a partir de la posición del texto:
 *
 * <ul>
 *   <li>Con siglas (INF110), cada una marca una materia y el nombre es lo escrito debajo. El
 *       semestre es la fila o la columna, según cómo crezca el número de las siglas.
 *   <li>Sin siglas, cada recuadro de color es una materia y cada columna, un semestre.
 * </ul>
 *
 * Las flechas no se leen: los prerrequisitos se agregan a mano.
 */
final class LectorDiagramaMalla {

  private LectorDiagramaMalla() {}

  /** El OCR confunde la O con el cero y la I con el uno dentro del número. */
  private static final Pattern SIGLA = Pattern.compile("[A-Z]{3}-?(?=\\S*\\d)[0-9OIl]{3}");

  private static final int MINIMO = 6;

  private record Leida(String sigla, String nombre, int semestre) {}

  static LecturaMalla leer(List<PaginaLeida> paginas) {
    for (PaginaLeida p : paginas) {
      List<Trozo> siglas =
          p.palabras().stream().filter(w -> SIGLA.matcher(w.texto()).matches()).toList();
      boolean conSiglas = siglas.size() >= MINIMO;
      List<Leida> leidas = conSiglas ? conSiglas(p.palabras(), siglas) : recuadros(p.recuadros());
      if (leidas.size() >= MINIMO) {
        return lectura(leidas, conSiglas);
      }
    }
    return new LecturaMalla(null, List.of(), List.of());
  }

  private static LecturaMalla lectura(List<Leida> leidas, boolean conSiglas) {
    List<MateriaBorrador> materias = new ArrayList<>();
    Set<String> vistas = new HashSet<>();
    for (Leida l : leidas) {
      if (materias.size() < 300 && (l.sigla().isEmpty() || vistas.add(l.sigla()))) {
        materias.add(
            new MateriaBorrador(
                "l" + (materias.size() + 1),
                l.sigla(),
                l.nombre(),
                Math.min(l.semestre(), 20),
                false,
                null,
                null,
                null,
                true,
                List.of()));
      }
    }
    List<String> avisos = new ArrayList<>();
    avisos.add("Las flechas no se leen: agregue los prerrequisitos en cada materia.");
    avisos.add("El semestre se dedujo de la posición de cada materia en el dibujo.");
    if (!conSiglas) {
      avisos.add("El archivo no muestra siglas: hay que escribirlas.");
    }
    long sinNombre = materias.stream().filter(m -> m.nombre().isEmpty()).count();
    if (sinNombre > 0) {
      avisos.add("Materias cuyo nombre no se pudo leer: " + sinNombre + ".");
    }
    return new LecturaMalla(
        materias.stream().mapToInt(MateriaBorrador::semestre).max().orElse(1), materias, avisos);
  }

  // ---------- con siglas ----------

  private static List<Leida> conSiglas(List<Trozo> palabras, List<Trozo> siglas) {
    double alto = mediana(siglas, Trozo::alto);
    List<List<Trozo>> filas = agrupar(siglas, Trozo::centroY, alto * 1.5);
    List<List<Trozo>> columnas = agrupar(siglas, Trozo::centroX, mediana(siglas, Trozo::ancho));
    double porFila = correlacion(filas);
    double porColumna = correlacion(columnas);
    boolean semestreEsFila = Math.abs(porFila) >= Math.abs(porColumna);
    List<List<Trozo>> grupos = semestreEsFila ? filas : columnas;
    if ((semestreEsFila ? porFila : porColumna) < 0) {
      // El primer semestre está abajo (o a la derecha).
      grupos = grupos.reversed();
    }

    Map<Trozo, List<Trozo>> nombres = nombres(palabras, siglas, filas, alto);
    List<Leida> salida = new ArrayList<>();
    for (int s = 0; s < grupos.size(); s++) {
      for (Trozo t : ordenados(grupos.get(s), semestreEsFila)) {
        salida.add(new Leida(sigla(t.texto()), nombre(nombres.get(t)), s + 1));
      }
    }
    return salida;
  }

  /** Cada palabra va a la sigla más cercana de la fila que tiene encima. */
  private static Map<Trozo, List<Trozo>> nombres(
      List<Trozo> palabras, List<Trozo> siglas, List<List<Trozo>> filas, double alto) {
    List<Double> centros = filas.stream().map(f -> centro(f, Trozo::centroY)).toList();
    // Debajo de la última fila no hay otra que limite: se usa la separación habitual.
    double paso = centros.size() < 2 ? alto * 8 : separacion(centros);
    Map<Trozo, List<Trozo>> salida = new HashMap<>();
    siglas.forEach(s -> salida.put(s, new ArrayList<>()));
    for (Trozo w : palabras) {
      int f = -1;
      for (int i = 0; i < centros.size() && w.centroY() > centros.get(i) + alto * 0.6; i++) {
        f = i;
      }
      if (salida.containsKey(w) || f < 0 || w.centroY() - centros.get(f) > paso) {
        continue;
      }
      ToDoubleFunction<Trozo> distancia = s -> Math.abs(s.centroX() - w.centroX());
      Trozo cercana =
          filas.get(f).stream().min(Comparator.comparingDouble(distancia)).orElseThrow();
      double vecina =
          filas.get(f).stream()
              .filter(s -> s != cercana)
              .mapToDouble(s -> Math.abs(s.centroX() - cercana.centroX()))
              .min()
              .orElse(cercana.ancho() * 4.0);
      if (distancia.applyAsDouble(cercana) <= vecina * 0.6) {
        salida.get(cercana).add(w);
      }
    }
    return salida;
  }

  private static String nombre(List<Trozo> palabras) {
    if (palabras.isEmpty()) {
      return "";
    }
    StringBuilder texto = new StringBuilder();
    double alto = mediana(palabras, Trozo::alto);
    for (List<Trozo> linea : agrupar(palabras, Trozo::centroY, alto * 0.7)) {
      ordenados(linea, true).forEach(w -> texto.append(w.texto()).append(' '));
    }
    return TextoMalla.nombreLeido(texto.toString());
  }

  private static String sigla(String leida) {
    String numero = leida.substring(3).replace("-", "");
    return leida.substring(0, 3) + numero.replace('O', '0').replaceAll("[Il]", "1");
  }

  /** Si el primer dígito de las siglas crece con el orden de los grupos (+1) o al revés (−1). */
  private static double correlacion(List<List<Trozo>> grupos) {
    List<double[]> puntos = new ArrayList<>();
    for (int i = 0; i < grupos.size(); i++) {
      for (Trozo t : grupos.get(i)) {
        int digito = sigla(t.texto()).charAt(3) - '0';
        if (digito > 0) {
          puntos.add(new double[] {i, digito});
        }
      }
    }
    double mx = puntos.stream().mapToDouble(p -> p[0]).average().orElse(0);
    double my = puntos.stream().mapToDouble(p -> p[1]).average().orElse(0);
    double xy = puntos.stream().mapToDouble(p -> (p[0] - mx) * (p[1] - my)).sum();
    double xx = puntos.stream().mapToDouble(p -> (p[0] - mx) * (p[0] - mx)).sum();
    double yy = puntos.stream().mapToDouble(p -> (p[1] - my) * (p[1] - my)).sum();
    return xx == 0 || yy == 0 ? 0 : xy / Math.sqrt(xx * yy);
  }

  // ---------- sin siglas: recuadros por columna ----------

  private static List<Leida> recuadros(List<Trozo> recuadros) {
    if (recuadros.size() < MINIMO) {
      return List.of();
    }
    // Los títulos son mucho más anchos que las materias.
    double ancho = mediana(recuadros, Trozo::ancho);
    List<List<Trozo>> columnas =
        agrupar(
            recuadros.stream().filter(r -> r.ancho() <= ancho * 1.6).toList(),
            Trozo::centroX,
            ancho * 0.6);
    List<Double> centros = columnas.stream().map(c -> centro(c, Trozo::centroX)).toList();
    double paso = columnas.size() < 2 ? 0 : separacion(centros);
    List<Leida> salida = new ArrayList<>();
    for (int s = 0; s < columnas.size(); s++) {
      if (s > 0 && centros.get(s) - centros.get(s - 1) > paso * 1.6) {
        // Una columna separada del resto es la leyenda.
        break;
      }
      for (Trozo t : ordenados(columnas.get(s), false)) {
        salida.add(new Leida("", TextoMalla.nombreLeido(t.texto()), s + 1));
      }
    }
    return salida;
  }

  // ---------- comunes ----------

  private static List<Trozo> ordenados(List<Trozo> trozos, boolean horizontal) {
    ToDoubleFunction<Trozo> eje = horizontal ? Trozo::centroX : Trozo::centroY;
    return trozos.stream().sorted(Comparator.comparingDouble(eje)).toList();
  }

  /** Grupos de valores cercanos, de menor a mayor. */
  private static List<List<Trozo>> agrupar(
      List<Trozo> trozos, ToDoubleFunction<Trozo> valor, double separacion) {
    List<List<Trozo>> grupos = new ArrayList<>();
    double anterior = Double.NEGATIVE_INFINITY;
    for (Trozo t : trozos.stream().sorted(Comparator.comparingDouble(valor)).toList()) {
      if (valor.applyAsDouble(t) - anterior > separacion) {
        grupos.add(new ArrayList<>());
      }
      grupos.getLast().add(t);
      anterior = valor.applyAsDouble(t);
    }
    return grupos;
  }

  private static double centro(List<Trozo> trozos, ToDoubleFunction<Trozo> valor) {
    return trozos.stream().mapToDouble(valor).average().orElse(0);
  }

  /** Separación habitual (mediana) entre centros ordenados. */
  private static double separacion(List<Double> centros) {
    double[] pasos =
        IntStream.range(1, centros.size())
            .mapToDouble(i -> centros.get(i) - centros.get(i - 1))
            .sorted()
            .toArray();
    return pasos[pasos.length / 2];
  }

  private static double mediana(List<Trozo> trozos, ToDoubleFunction<Trozo> valor) {
    double[] v = trozos.stream().mapToDouble(valor).sorted().toArray();
    return v[v.length / 2];
  }
}
