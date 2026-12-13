package bo.edu.uagrm.ficct.api.malla;

import static bo.edu.uagrm.ficct.api.malla.TextoMalla.clave;

import bo.edu.uagrm.ficct.api.malla.BorradorDtos.LecturaMalla;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.MateriaBorrador;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.Prerrequisito;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;

/**
 * Malla escrita en una hoja de cálculo, de dos formas: una tabla con una fila por materia (columnas
 * reconocidas por su título) o un cuadro con un semestre por columna. No hay un formato oficial: se
 * toma la primera hoja en la que se reconoce una de las dos.
 */
final class LectorHojaMalla {

  private LectorHojaMalla() {}

  private enum Columna {
    SEMESTRE,
    SIGLA,
    NOMBRE,
    PREVIOS,
    ELECTIVA,
    AREA,
    MENCION
  }

  private record Fila(
      String sigla,
      String nombre,
      Integer semestre,
      boolean electiva,
      String area,
      String mencion,
      String previos) {}

  static LecturaMalla leer(List<List<List<String>>> hojas) {
    for (List<List<String>> hoja : hojas) {
      List<Fila> filas = tabla(hoja);
      if (filas.isEmpty()) {
        filas = cuadro(hoja);
      }
      if (!filas.isEmpty()) {
        return lectura(filas);
      }
    }
    return new LecturaMalla(null, List.of(), List.of());
  }

  // ---------- tabla: una fila por materia ----------

  private static Columna columna(String titulo) {
    String t = clave(titulo);
    if (t.matches("semestre|nivel|sem")) {
      return Columna.SEMESTRE;
    }
    if (t.matches("sigla|codigo|cod|(sigla|codigo) (de la )?materia")) {
      return Columna.SIGLA;
    }
    if (t.matches("materias?|asignaturas?|nombre|nombre (de la )?(materia|asignatura)")) {
      return Columna.NOMBRE;
    }
    if (t.matches("(pre ?r?)?requisitos?( .*)?")) {
      return Columna.PREVIOS;
    }
    if (t.matches("electivas?")) {
      return Columna.ELECTIVA;
    }
    if (t.matches("area( .*)?")) {
      return Columna.AREA;
    }
    return t.matches("mencion( .*)?") ? Columna.MENCION : null;
  }

  private static List<Fila> tabla(List<List<String>> hoja) {
    Map<Integer, Columna> columnas = Map.of();
    List<Fila> filas = new ArrayList<>();
    Integer semestre = null;
    for (List<String> celdas : hoja) {
      Map<Integer, Columna> titulos = new LinkedHashMap<>();
      for (int i = 0; i < celdas.size(); i++) {
        Columna c = columna(celdas.get(i));
        if (c != null && !titulos.containsValue(c)) {
          titulos.put(i, c);
        }
      }
      if (titulos.size() >= 2
          && (titulos.containsValue(Columna.NOMBRE) || titulos.containsValue(Columna.SIGLA))) {
        columnas = titulos;
        continue;
      }
      List<String> escritas = celdas.stream().filter(c -> !c.isBlank()).toList();
      Integer seccion =
          escritas.size() == 1 ? TextoMalla.semestre(escritas.getFirst(), true) : null;
      if (seccion != null) {
        // Título de sección: «Semestre 3» sobre sus materias.
        semestre = seccion;
        continue;
      }
      Map<Columna, String> valores = new EnumMap<>(Columna.class);
      for (Map.Entry<Integer, Columna> c : columnas.entrySet()) {
        valores.put(c.getValue(), c.getKey() < celdas.size() ? celdas.get(c.getKey()) : "");
      }
      // Una celda de semestre vacía repite la anterior (celdas combinadas).
      Integer propio = TextoMalla.semestre(valores.getOrDefault(Columna.SEMESTRE, ""), false);
      semestre = propio == null ? semestre : propio;
      String sigla = valores.getOrDefault(Columna.SIGLA, "");
      String nombre = valores.getOrDefault(Columna.NOMBRE, "");
      if (!sigla.isBlank() || !nombre.isBlank()) {
        filas.add(
            new Fila(
                sigla,
                nombre,
                semestre,
                clave(valores.getOrDefault(Columna.ELECTIVA, "")).matches("si|x|electiva|1|true"),
                valores.get(Columna.AREA),
                valores.get(Columna.MENCION),
                valores.getOrDefault(Columna.PREVIOS, "")));
      }
    }
    return filas;
  }

  // ---------- cuadro: un semestre por columna ----------

  private static List<Fila> cuadro(List<List<String>> hoja) {
    TreeMap<Integer, Integer> semestres = new TreeMap<>();
    Map<Integer, String> siglaSuelta = new HashMap<>();
    List<Fila> filas = new ArrayList<>();
    for (List<String> celdas : hoja) {
      if (semestres.isEmpty()) {
        for (int i = 0; i < celdas.size(); i++) {
          Integer s = TextoMalla.semestre(celdas.get(i), true);
          if (s != null) {
            semestres.put(i, s);
          }
        }
        if (semestres.size() < 3) {
          semestres.clear();
        }
        continue;
      }
      for (int i = 0; i < celdas.size() && i <= semestres.lastKey() + 1; i++) {
        // Un título combinado queda en su primera columna.
        Map.Entry<Integer, Integer> titulo = semestres.floorEntry(i);
        String celda = celdas.get(i);
        if (celda.isBlank() || titulo == null) {
          continue;
        }
        Matcher m = TextoMalla.SIGLA.matcher(celda);
        String sigla = m.find() ? m.group() : "";
        String nombre = celda.replace(sigla, "").replaceAll("^[\\s:–-]+|[\\s:–-]+$", "");
        if (nombre.isEmpty()) {
          // La sigla está en su propia celda y el nombre, en la siguiente.
          siglaSuelta.put(titulo.getKey(), sigla);
        } else if (nombre.codePoints().filter(Character::isLetter).count() >= 3) {
          String previa = siglaSuelta.remove(titulo.getKey());
          filas.add(
              new Fila(
                  sigla.isEmpty() && previa != null ? previa : sigla,
                  nombre,
                  titulo.getValue(),
                  false,
                  null,
                  null,
                  ""));
        }
      }
    }
    return filas;
  }

  // ---------- resultado ----------

  private static LecturaMalla lectura(List<Fila> leidas) {
    // Una materia repetida (por ejemplo, una fila por grupo) se toma una sola vez.
    Map<String, Fila> unicas = new LinkedHashMap<>();
    for (Fila f : leidas) {
      unicas.putIfAbsent(f.sigla().isBlank() ? clave(f.nombre()) : clave(f.sigla()), f);
    }
    List<Fila> filas = unicas.values().stream().limit(300).toList();
    Map<String, String> claves = new HashMap<>();
    for (int i = 0; i < filas.size(); i++) {
      claves.putIfAbsent(clave(filas.get(i).nombre()), "l" + (i + 1));
    }
    for (int i = 0; i < filas.size(); i++) {
      claves.put(clave(filas.get(i).sigla()), "l" + (i + 1));
    }
    claves.remove("");
    List<MateriaBorrador> materias = new ArrayList<>();
    Set<String> sinHallar = new LinkedHashSet<>();
    for (int i = 0; i < filas.size(); i++) {
      Fila f = filas.get(i);
      String id = "l" + (i + 1);
      Set<String> previos = previos(f.previos(), claves, sinHallar);
      previos.remove(id);
      materias.add(
          new MateriaBorrador(
              id,
              corto(f.sigla(), 20),
              corto(f.nombre(), 200),
              f.semestre(),
              f.electiva(),
              null,
              corto(f.area(), 100),
              corto(f.mencion(), 100),
              true,
              previos.stream().limit(30).map(p -> new Prerrequisito(p, null)).toList()));
    }
    List<String> avisos = new ArrayList<>();
    if (materias.stream().allMatch(m -> m.prerrequisitos().isEmpty())) {
      avisos.add("No se encontraron prerrequisitos en la hoja: agréguelos en cada materia.");
    }
    if (!sinHallar.isEmpty()) {
      avisos.add(
          "Estos prerrequisitos no coinciden con ninguna materia de la hoja: "
              + String.join(", ", sinHallar.stream().limit(15).toList())
              + ".");
    }
    return new LecturaMalla(
        materias.stream()
            .map(MateriaBorrador::semestre)
            .filter(Objects::nonNull)
            .max(Integer::compare)
            .orElse(null),
        materias,
        avisos);
  }

  private static Set<String> previos(
      String texto, Map<String, String> claves, Set<String> sinHallar) {
    Set<String> salida = new LinkedHashSet<>();
    // Primero la celda entera: un nombre puede llevar comas.
    if (claves.containsKey(clave(texto))) {
      salida.add(claves.get(clave(texto)));
      return salida;
    }
    for (String parte : texto.split("[,;/\\n+]")) {
      String c = clave(parte);
      if (c.matches("(ningun[oa]|no|no tiene|sin (pre)?r?requisitos?|n a)?")) {
        continue;
      }
      if (claves.containsKey(c)) {
        salida.add(claves.get(c));
        continue;
      }
      Matcher m = TextoMalla.SIGLA.matcher(parte);
      boolean hallada = false;
      while (m.find()) {
        String id = claves.get(clave(m.group()));
        if (id != null) {
          salida.add(id);
          hallada = true;
        }
      }
      if (!hallada) {
        sinHallar.add(corto(parte, 60));
      }
    }
    return salida;
  }

  private static String corto(String texto, int maximo) {
    if (texto == null) {
      return null;
    }
    String t = texto.replaceAll("\\s+", " ").strip();
    return t.length() <= maximo ? t : t.substring(0, maximo);
  }
}
