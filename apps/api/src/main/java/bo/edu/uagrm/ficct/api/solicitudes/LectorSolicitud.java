package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.DocumentoReconocido;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LecturaDocumento;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Busca en el texto OCR los datos de una solicitud: los de la carta al Director, la boleta de
 * inscripción y la malla de casos especiales, y el PPA si el documento lo rotula. Lo que no
 * reconoce queda vacío: no completa ni supone. No extrae CI ni teléfono porque el sistema no los
 * guarda.
 */
final class LectorSolicitud {

  private LectorSolicitud() {}

  private static final int OPCIONES =
      Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.MULTILINE;

  private static final String NOMBRE = "(\\p{L}[\\p{L}'´. ]{4,120})$";

  private static final Pattern NOMBRE_ROTULADO =
      Pattern.compile(
          "^\\W*(?:Univ(?:ersitari[oa])?|Estudiante|Alumn[oa]|Nombre(?:s y apellidos| completo)?)"
              + " ?[.:]+ ?"
              + NOMBRE,
          OPCIONES);
  private static final Pattern NOMBRE_BOLETA =
      Pattern.compile("^Ape\\.? ?Paterno.*Nombres?\\n+" + NOMBRE, OPCIONES);
  private static final Pattern NOMBRE_MALLA =
      Pattern.compile("^INGENIER[IÍ]A .*\\n+" + NOMBRE, OPCIONES);

  private static final Pattern REGISTRO_ROTULADO =
      Pattern.compile("^\\W*Reg(?:istro)?(?: universitario)? ?[.:]+ ?(\\d{6,12})\\b", OPCIONES);

  /** Boleta: una cifra por casilla y, en la misma línea, el CI (que se descarta). */
  private static final Pattern REGISTRO_BOLETA =
      Pattern.compile("Registro\\b.*\\n+(\\d(?: \\d){5,11})(?!\\d)", OPCIONES);

  /**
   * Histórico del perfil del estudiante: "ESTUDIANTE :", el registro y el nombre, en tres líneas.
   */
  private static final String CABECERA_HISTORICO = "^ESTUDIANTE ?:?\\n+";

  private static final Pattern REGISTRO_HISTORICO =
      Pattern.compile(CABECERA_HISTORICO + "(\\d{6,12})$", OPCIONES);
  private static final Pattern NOMBRE_HISTORICO =
      Pattern.compile(CABECERA_HISTORICO + "\\d{6,12}\\n+" + NOMBRE, OPCIONES);

  private static final Pattern TITULO_HISTORICO = Pattern.compile("^Hist[óo]rico$", OPCIONES);

  /**
   * El histórico destaca el P.P.A.C. (materias de una carrera) con dos decimales y muestra el
   * P.P.A. redondeado. Se prefiere el primero para poder ordenar; confirmar cuál corresponde
   * (DEC-F-016).
   */
  private static final Pattern PPAC =
      Pattern.compile(
          "\\bP\\.? ?P\\.? ?A\\.? ?C\\b\\.?\\s*[:=]?\\s*(\\d{1,3}(?:[.,]\\d{1,2})?)(?![\\d.,]*\\d| ?\\))",
          OPCIONES);

  /** El paréntesis final descarta la leyenda con la fórmula ("PPA = Σ crédito…", leída "5)"). */
  private static final Pattern PPA =
      Pattern.compile(
          "(?:\\bP\\.? ?P\\.? ?A\\b\\.?|Promedio Ponderado(?: Acumulado)?)(?: ?\\(P\\.?P\\.?A\\.?\\))?"
              + "\\s*[:=]?\\s*(\\d{1,3}(?:[.,]\\d{1,2})?)(?![\\d.,]*\\d| ?\\))",
          OPCIONES);

  /**
   * Fila de la carta: "1 Base de datos | INF312 SA". El OCR confunde I con | y 0 con O, puede
   * perder el número de fila y, si la tabla tiene bordes, los lee como barras o corchetes.
   */
  private static final Pattern FILA_CARTA =
      Pattern.compile(
          "^(?:\\W*\\d{1,2} )?\\W*(\\p{L}.*?) ([A-Z]{3})[ -]?([0-9OIl]{3})(?:([ |\\[\\]]+)([A-Z0-9]{1,3}))?$",
          Pattern.MULTILINE);

  /** Fila de la boleta: "1 I N F 3 1 2 SA". Si falta una letra, no se adivina. */
  private static final Pattern FILA_BOLETA =
      Pattern.compile(
          "^\\W*(?:\\d{1,2} )?([A-Z]) ([A-Z]) ([A-Z]) (\\d) (\\d) (\\d)(?: ([A-Z0-9]{1,3}))?$",
          Pattern.MULTILINE);

  private static final Pattern COLUMNA_GRUPO =
      Pattern.compile("^Grupo\\n+((?:[A-Z0-9]{1,3}(?:\\n+|\\z))+)", Pattern.MULTILINE);

  private static final Pattern MOTIVOS =
      Pattern.compile(
          "siguientes? motivos? ?:?\\n(.*?)(?=^ ?(?:Esperando|Sin otro|Atentamente|Univ)|\\z)",
          OPCIONES | Pattern.DOTALL);

  static LecturaDocumento leer(String textoOcr) {
    String texto =
        textoOcr
            .lines()
            .map(l -> l.replaceAll("\\s+", " ").strip())
            .reduce((a, b) -> a + "\n" + b)
            .orElse("");
    DocumentoReconocido documento = documento(texto);
    // En la malla o el histórico figuran todas las materias, no las pedidas.
    boolean conMaterias =
        documento == DocumentoReconocido.CARTA || documento == DocumentoReconocido.BOLETA;
    return new LecturaDocumento(
        documento,
        nombre(texto, documento),
        registro(texto),
        ppa(texto),
        documento == DocumentoReconocido.CARTA ? motivos(texto) : null,
        conMaterias ? materias(texto) : List.of());
  }

  private static DocumentoReconocido documento(String texto) {
    String t = texto.toLowerCase(Locale.ROOT);
    if (t.contains("boleta de inscrip")) {
      return DocumentoReconocido.BOLETA;
    }
    if (t.contains("director de carrera") && t.contains("solicit")) {
      return DocumentoReconocido.CARTA;
    }
    if (t.contains("histórico acad")
        || t.contains("historico acad")
        || t.contains("historial acad")
        || TITULO_HISTORICO.matcher(texto).find()) {
      return DocumentoReconocido.HISTORICO;
    }
    if (t.contains("malla curricular") || t.contains("materias aprobadas")) {
      return DocumentoReconocido.MALLA;
    }
    if (t.contains("cédula de identidad") || t.contains("cedula de identidad")) {
      return DocumentoReconocido.CARNET;
    }
    return DocumentoReconocido.OTRO;
  }

  private static String nombre(String texto, DocumentoReconocido documento) {
    String rotulado = grupo(NOMBRE_ROTULADO, texto);
    if (rotulado != null) {
      return rotulado;
    }
    return switch (documento) {
      case BOLETA -> grupo(NOMBRE_BOLETA, texto);
      case MALLA -> grupo(NOMBRE_MALLA, texto);
      case HISTORICO -> grupo(NOMBRE_HISTORICO, texto);
      default -> null;
    };
  }

  private static String registro(String texto) {
    String rotulado = grupo(REGISTRO_ROTULADO, texto);
    String valor = rotulado != null ? rotulado : grupo(REGISTRO_HISTORICO, texto);
    if (valor == null) {
      valor = grupo(REGISTRO_BOLETA, texto);
    }
    return valor == null ? null : valor.replace(" ", "");
  }

  private static BigDecimal ppa(String texto) {
    String deCarrera = grupo(PPAC, texto);
    String valor = deCarrera != null ? deCarrera : grupo(PPA, texto);
    if (valor == null) {
      return null;
    }
    BigDecimal ppa = new BigDecimal(valor.replace(',', '.'));
    return ppa.compareTo(BigDecimal.valueOf(100)) > 0 ? null : ppa;
  }

  private static String motivos(String texto) {
    String bloque = grupo(MOTIVOS, texto);
    if (bloque == null) {
      return null;
    }
    // La viñeta suele leerse como "e", "o", "*" o "•".
    List<String> lineas =
        bloque
            .lines()
            .map(l -> l.replaceFirst("^(?:[^\\p{L}\\p{N}]+|[eo0] (?=\\p{Lu}))", ""))
            .filter(l -> !l.isBlank())
            .toList();
    String motivos = String.join("\n", lineas);
    return motivos.isEmpty() || motivos.length() > 4000 ? null : motivos;
  }

  private static List<MateriaSolicitada> materias(String texto) {
    Map<String, MateriaSolicitada> porSigla = new LinkedHashMap<>();
    Matcher carta = FILA_CARTA.matcher(texto);
    while (carta.find()) {
      String sigla =
          carta.group(2) + carta.group(3).replace('O', '0').replace('I', '1').replace('l', '1');
      boolean conBordes = carta.group(4) != null && !carta.group(4).isBlank();
      // El romano final se lee como barras o eles: "datos |" es "datos I"; "datos ll", "datos II".
      // En una tabla con bordes, la última barra es el borde.
      String nombre =
          (conBordes ? carta.group(1).replaceFirst("[ |\\[\\]]+$", "") : carta.group(1))
              .replaceFirst("(?: \\||!)$", " I")
              .replaceFirst(" (?:\\|\\||[Il][Il1]|1l|\\|l|l\\|)$", " II");
      String materia = sigla + " " + nombre;
      porSigla.putIfAbsent(
          sigla,
          new MateriaSolicitada(
              materia.length() > 100 ? materia.substring(0, 100) : materia, carta.group(5)));
    }
    Matcher boleta = FILA_BOLETA.matcher(texto);
    while (boleta.find()) {
      StringBuilder sigla = new StringBuilder();
      for (int i = 1; i <= 6; i++) {
        sigla.append(boleta.group(i));
      }
      porSigla.putIfAbsent(
          sigla.toString(), new MateriaSolicitada(sigla.toString(), boleta.group(7)));
    }
    return conGrupos(List.copyOf(porSigla.values()), texto);
  }

  /** El OCR puede leer la columna de grupos aparte: solo se usa si hay uno por materia. */
  private static List<MateriaSolicitada> conGrupos(List<MateriaSolicitada> materias, String texto) {
    String columna = grupo(COLUMNA_GRUPO, texto);
    if (columna == null || materias.stream().anyMatch(m -> m.grupo() != null)) {
      return materias;
    }
    List<String> grupos = columna.lines().filter(g -> !g.isBlank()).toList();
    if (grupos.size() != materias.size()) {
      return materias;
    }
    List<MateriaSolicitada> resultado = new ArrayList<>();
    for (int i = 0; i < grupos.size(); i++) {
      resultado.add(new MateriaSolicitada(materias.get(i).materia(), grupos.get(i)));
    }
    return resultado;
  }

  private static String grupo(Pattern patron, String texto) {
    Matcher m = patron.matcher(texto);
    return m.find() ? m.group(1).strip() : null;
  }
}
