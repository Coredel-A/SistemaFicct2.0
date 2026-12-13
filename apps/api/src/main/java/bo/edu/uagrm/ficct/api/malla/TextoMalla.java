package bo.edu.uagrm.ficct.api.malla;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reconocimiento de semestres, siglas y nombres en el texto de una malla. */
final class TextoMalla {

  private TextoMalla() {}

  private static final List<String> ORDINALES =
      List.of(
          "primer", "segund", "tercer", "cuart", "quint", "sext", "septim", "octav", "noven",
          "decim");

  private static final Pattern NUMERO =
      Pattern.compile(
          "(?:(semestre|nivel) )?(\\d{1,2}) ?(er|ero|ro|do|to|mo|vo|no|o)?( semestre)?");

  private static final Pattern ROMANO_LEIDO =
      Pattern.compile("^(.*\\p{L}{2,})(?: |(?=[|!]))([|!lI1]{1,3}|[|!lI1]{1,2} [|!lI1])$");

  /** Letras y tres dígitos, con espacio o guion opcional: INF110, MAT-101. */
  static final Pattern SIGLA = Pattern.compile("\\b([A-Z]{2,4})[ -]?(\\d{3})\\b");

  /** Minúsculas, sin tildes y solo con letras, números y un espacio entre palabras. */
  static String clave(String texto) {
    return Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "")
        .toLowerCase(Locale.ROOT)
        .replaceAll("[^a-z0-9]+", " ")
        .strip();
  }

  /**
   * Semestre escrito en una celda («1», «3er», «Semestre 4», «QUINTO SEMESTRE»), o nulo. Con {@code
   * titulo}, no basta un número suelto.
   */
  static Integer semestre(String texto, boolean titulo) {
    String t = clave(texto);
    for (int i = 0; i < ORDINALES.size(); i++) {
      if (t.matches(ORDINALES.get(i) + "[oa]?( (semestre|nivel))?")) {
        return i + 1;
      }
    }
    Matcher m = NUMERO.matcher(t);
    if (!m.matches()) {
      return null;
    }
    boolean rotulado = m.group(1) != null || m.group(3) != null || m.group(4) != null;
    int n = Integer.parseInt(m.group(2));
    return n >= 1 && n <= 20 && (rotulado || !titulo) ? n : null;
  }

  /**
   * Corrige lo que el OCR confunde al final de un nombre: los números romanos se leen como «|»,
   * «ll» o «1». Lo demás queda como se leyó.
   */
  static String nombreLeido(String texto) {
    String t = texto.replaceAll("\\s+", " ").replaceAll("^[^\\p{L}]+", "").strip();
    if (t.codePoints().filter(Character::isLetter).count() < 3) {
      return "";
    }
    Matcher m = ROMANO_LEIDO.matcher(t);
    if (m.matches()) {
      t = m.group(1) + " " + "I".repeat(m.group(2).replace(" ", "").length());
    }
    return t.length() <= 200 ? t : t.substring(0, 200);
  }
}
