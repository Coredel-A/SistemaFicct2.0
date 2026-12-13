package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.ocr.MotorOcr.PaginaTabla;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.Trozo;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ActividadLeida;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.LecturaPoa;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.PartidaLeida;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reconoce las actividades y el presupuesto de un POA a partir de las celdas de sus tablas. No hay
 * un formato oficial confirmado: las columnas se reconocen por su título, con los nombres
 * habituales de los formularios de POA. Lo que no se reconoce queda vacío; nunca se completa con un
 * valor supuesto.
 */
final class LectorPoa {

  private LectorPoa() {}

  private enum Columna {
    CODIGO,
    PARTIDA,
    DESCRIPCION,
    INDICADOR,
    META,
    RESPONSABLE,
    MONTO
  }

  /** Columnas reconocidas de una tabla, dónde está su encabezado y si es por partidas. */
  private record Tabla(Map<Columna, Trozo> columnas, int inicio, int fin, boolean partidas) {}

  private static final Pattern GESTION = Pattern.compile("gestion\\D{0,20}(20\\d{2})\\b");
  private static final Pattern ANIO_ROTULADO =
      Pattern.compile("(?:anual|poa|ano)\\D{0,20}(20\\d{2})\\b");
  private static final Pattern ANIO = Pattern.compile("\\b(20\\d{2})\\b");
  private static final Pattern TOTAL_ROTULADO =
      Pattern.compile("(?i)presupuesto total\\D{0,15}(\\d[\\d.,]*)");
  private static final Pattern DECIMALES = Pattern.compile("^(.*)[.,](\\d{1,2})$");

  static LecturaPoa leer(List<PaginaTabla> paginas) {
    List<ActividadLeida> actividades = new ArrayList<>();
    List<PartidaLeida> partidas = new ArrayList<>();
    List<BigDecimal> totales = new ArrayList<>();
    Tabla abierta = null;
    for (PaginaTabla pagina : paginas) {
      List<Tabla> tablas = encabezados(pagina.celdas());
      int primera = tablas.isEmpty() ? Integer.MAX_VALUE : tablas.getFirst().inicio();
      if (abierta != null) {
        // La tabla de la página anterior puede seguir aquí sin repetir su encabezado.
        filas(abierta, pagina.celdas(), 0, primera, actividades, partidas, totales);
      }
      for (int i = 0; i < tablas.size(); i++) {
        abierta = tablas.get(i);
        int limite = i + 1 < tablas.size() ? tablas.get(i + 1).inicio() : Integer.MAX_VALUE;
        filas(abierta, pagina.celdas(), abierta.fin(), limite, actividades, partidas, totales);
      }
    }
    return resultado(paginas, actividades, partidas, totales);
  }

  // ---------- encabezados ----------

  private static Columna columna(String t) {
    if (t.length() > 60) {
      return null;
    }
    if (t.matches("partidas?( .*)?|codigo presupuest.*|objeto del gasto|grupos? de gasto")) {
      return Columna.PARTIDA;
    }
    if (t.matches("cod|codigo( .*)?|n|no|nro|numero|item")) {
      return Columna.CODIGO;
    }
    if (rangoDescripcion(t) < 3) {
      return Columna.DESCRIPCION;
    }
    if (t.matches("indicador(es)?( .*)?")) {
      return Columna.INDICADOR;
    }
    if (t.matches("metas?( .*)?")) {
      return Columna.META;
    }
    if (t.matches("(.* )?responsables?( .*)?")) {
      return Columna.RESPONSABLE;
    }
    return t.matches("(presupuesto|monto|importe|costo|total)( .*)?") ? Columna.MONTO : null;
  }

  /** Qué tan claro es que un título nombra la actividad: 0 es lo más claro y 3, que no lo hace. */
  private static int rangoDescripcion(String t) {
    if (t.matches("actividad(es)?( .*)?|descripcion .*(actividad|operacion).*")) {
      return 0;
    }
    if (t.matches("(operacion(es)?|accion(es)?|tareas?)( .*)?")) {
      return 1;
    }
    return t.matches("(descripcion|denominacion|detalle|concepto|objetivos?)( .*)?") ? 2 : 3;
  }

  private static List<Tabla> encabezados(List<Trozo> celdas) {
    List<Trozo> titulos = celdas.stream().filter(c -> columna(clave(c.texto())) != null).toList();
    List<Tabla> tablas = new ArrayList<>();
    for (Trozo ancla : titulos) {
      Columna tipo = columna(clave(ancla.texto()));
      if ((tipo != Columna.DESCRIPCION && tipo != Columna.PARTIDA)
          || (!tablas.isEmpty() && ancla.y() < tablas.getLast().fin())) {
        continue;
      }
      List<Trozo> grupo =
          titulos.stream()
              .filter(c -> c.y() < ancla.y() + ancla.alto() && c.y() + c.alto() > ancla.y())
              .toList();
      Tabla tabla = tabla(grupo);
      if (tabla != null) {
        tablas.add(tabla);
      }
    }
    return tablas;
  }

  private static Tabla tabla(List<Trozo> grupo) {
    int fin = grupo.stream().mapToInt(c -> c.y() + c.alto()).max().orElseThrow();
    int inicio = grupo.stream().mapToInt(Trozo::y).min().orElseThrow();
    Map<Columna, Trozo> columnas = new EnumMap<>(Columna.class);
    // Con títulos en varios niveles se prefiere el más claro y luego el más cercano a los datos.
    grupo.stream()
        .sorted(
            Comparator.<Trozo>comparingInt(c -> preferencia(clave(c.texto())))
                .thenComparingInt(c -> -(c.y() + c.alto()))
                .thenComparingInt(Trozo::x))
        .forEach(c -> columnas.putIfAbsent(columna(clave(c.texto())), c));
    Trozo descripcion = columnas.get(Columna.DESCRIPCION);
    boolean porPartidas =
        columnas.containsKey(Columna.PARTIDA)
            && (descripcion == null || rangoDescripcion(clave(descripcion.texto())) == 2);
    boolean deActividades =
        descripcion != null
            && (columnas.containsKey(Columna.META) || columnas.containsKey(Columna.INDICADOR));
    if (!columnas.containsKey(Columna.MONTO) && (porPartidas || !deActividades)) {
      return null;
    }
    return new Tabla(columnas, inicio, fin, porPartidas);
  }

  private static int preferencia(String titulo) {
    return switch (columna(titulo)) {
      case DESCRIPCION -> rangoDescripcion(titulo);
      case MONTO -> titulo.matches("(.* )?total( .*)?") ? 0 : 1;
      default -> 0;
    };
  }

  // ---------- filas ----------

  private static void filas(
      Tabla tabla,
      List<Trozo> celdas,
      int desde,
      int hasta,
      List<ActividadLeida> actividades,
      List<PartidaLeida> partidas,
      List<BigDecimal> totales) {
    List<Trozo> zona =
        celdas.stream().filter(c -> c.centroY() > desde && c.centroY() < hasta).toList();
    List<Trozo> montos = en(zona, tabla.columnas().get(Columna.MONTO));
    List<Trozo> rotulosTotal =
        zona.stream()
            .filter(c -> clave(c.texto()).matches("(presupuesto |monto |sub ?)?total(es)?( .*)?"))
            .toList();
    for (Trozo rotulo : rotulosTotal) {
      if (!clave(rotulo.texto()).startsWith("sub")) {
        montos.stream()
            .filter(m -> dentro(rotulo, m.centroY()))
            .map(m -> monto(m.texto()))
            .filter(Objects::nonNull)
            .findFirst()
            .ifPresent(totales::add);
      }
    }
    Trozo titulo = tabla.columnas().get(Columna.DESCRIPCION);
    Trozo partida = tabla.columnas().get(Columna.PARTIDA);
    for (Trozo c : en(zona, titulo == null ? partida : titulo)) {
      String descripcion = limpio(c.texto(), tabla.partidas() ? 300 : 500);
      boolean deTotal = rotulosTotal.stream().anyMatch(r -> dentro(r, c.centroY()));
      if (deTotal
          || descripcion == null
          || descripcion.codePoints().filter(Character::isLetter).count() < 3) {
        continue;
      }
      BigDecimal monto =
          montos.stream()
              // Un monto que abarca varias filas no es de una sola actividad.
              .filter(m -> dentro(c, m.centroY()) && m.alto() <= c.alto() * 1.5)
              .map(m -> monto(m.texto()))
              .filter(Objects::nonNull)
              .reduce(BigDecimal::add)
              .orElse(null);
      Function<Columna, String> texto =
          columna ->
              en(zona, tabla.columnas().get(columna)).stream()
                  .filter(x -> dentro(x, c.centroY()))
                  .map(Trozo::texto)
                  .findFirst()
                  .orElse(null);
      if (tabla.partidas()) {
        if (monto != null) {
          String codigo = titulo == null ? null : texto.apply(Columna.PARTIDA);
          partidas.add(new PartidaLeida(limpio(codigo, 30), descripcion, monto));
        }
        continue;
      }
      String meta = limpio(texto.apply(Columna.META), 500);
      if (monto == null && meta == null) {
        // El título de una sección (por ejemplo, un objetivo), no una actividad.
        continue;
      }
      actividades.add(
          new ActividadLeida(
              limpio(texto.apply(Columna.CODIGO), 30),
              descripcion,
              limpio(texto.apply(Columna.INDICADOR), 500),
              meta,
              limpio(texto.apply(Columna.RESPONSABLE), 200),
              monto));
    }
  }

  /** Celdas de una columna; omite las que se extienden sobre otras. */
  private static List<Trozo> en(List<Trozo> celdas, Trozo titulo) {
    return titulo == null
        ? List.of()
        : celdas.stream()
            .filter(c ->
                c.centroX() > titulo.x()
                    && c.centroX() < titulo.x() + titulo.ancho()
                    && c.ancho() <= titulo.ancho() * 1.35)
            .toList();
  }

  private static boolean dentro(Trozo celda, double y) {
    return y > celda.y() && y < celda.y() + celda.alto();
  }

  // ---------- resultado ----------

  private static LecturaPoa resultado(
      List<PaginaTabla> paginas,
      List<ActividadLeida> todas,
      List<PartidaLeida> todasPartidas,
      List<BigDecimal> totales) {
    List<String> avisos = new ArrayList<>();
    List<ActividadLeida> actividades =
        sinFilasResumen(todas, ActividadLeida::codigo, ActividadLeida::presupuesto);
    if (actividades.size() < todas.size()) {
      avisos.add(
          "Filas omitidas porque solo suman sus actividades: "
              + (todas.size() - actividades.size())
              + ".");
    }
    List<PartidaLeida> partidas =
        sinFilasResumen(
            todasPartidas,
            // 20000 resume a 21000, y 21000 a 21100.
            p -> p.codigo() == null ? null : p.codigo().replaceAll("0+$", ""),
            PartidaLeida::monto);
    String texto =
        paginas.stream()
            .flatMap(p -> p.palabras().stream())
            .map(Trozo::texto)
            .collect(Collectors.joining(" "));
    Matcher rotulado = TOTAL_ROTULADO.matcher(texto);
    BigDecimal total = rotulado.find() ? monto(rotulado.group(1)) : null;
    if (total == null) {
      total = totales.stream().max(Comparator.naturalOrder()).orElse(null);
    }
    Integer anio = anio(texto);
    if (anio == null) {
      avisos.add("No se encontró el año de la gestión.");
    }
    long sinMonto = actividades.stream().filter(a -> a.presupuesto() == null).count();
    if (sinMonto > 0) {
      avisos.add("Actividades cuyo presupuesto no se pudo leer: " + sinMonto + ".");
    }
    avisarSiNoSuma(
        avisos, "las actividades leídas", actividades, ActividadLeida::presupuesto, total);
    avisarSiNoSuma(avisos, "las partidas leídas", partidas, PartidaLeida::monto, total);
    return new LecturaPoa(
        anio,
        total,
        paginas.stream().allMatch(PaginaTabla::digital),
        actividades.stream().limit(300).toList(),
        partidas.stream().limit(200).toList(),
        avisos);
  }

  private static <T> void avisarSiNoSuma(
      List<String> avisos,
      String nombre,
      List<T> filas,
      Function<T, BigDecimal> monto,
      BigDecimal total) {
    if (total != null && !filas.isEmpty() && suma(filas, monto).compareTo(total) != 0) {
      avisos.add(
          "La suma de "
              + nombre
              + " no coincide con el presupuesto total. Puede faltar una fila o haber un monto mal"
              + " leído.");
    }
  }

  private static <T> BigDecimal suma(List<T> filas, Function<T, BigDecimal> monto) {
    return filas.stream()
        .map(monto)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  /** Quita las filas cuyo monto es la suma de las que dependen de ellas según su código. */
  private static <T> List<T> sinFilasResumen(
      List<T> filas, Function<T, String> codigo, Function<T, BigDecimal> monto) {
    return filas.stream()
        .filter(fila -> {
          String propio = codigo.apply(fila);
          BigDecimal valor = monto.apply(fila);
          if (propio == null || propio.isEmpty() || valor == null) {
            return true;
          }
          List<T> hijas =
              filas.stream()
                  .filter(f -> {
                    String otro = codigo.apply(f);
                    return otro != null && !otro.equals(propio) && otro.startsWith(propio);
                  })
                  .toList();
          int menor = hijas.stream().mapToInt(f -> codigo.apply(f).length()).min().orElse(0);
          List<T> directas = hijas.stream().filter(f -> codigo.apply(f).length() == menor).toList();
          return directas.isEmpty() || suma(directas, monto).compareTo(valor) != 0;
        })
        .toList();
  }

  private static Integer anio(String texto) {
    String t = clave(texto);
    for (Pattern p : List.of(GESTION, ANIO_ROTULADO)) {
      Matcher m = p.matcher(t);
      if (m.find()) {
        return Integer.valueOf(m.group(1));
      }
    }
    Set<String> hallados = new HashSet<>();
    Matcher m = ANIO.matcher(t);
    while (m.find()) {
      hallados.add(m.group(1));
    }
    // Con varios años sin rotular no se puede saber cuál es.
    return hallados.size() == 1 ? Integer.valueOf(hallados.iterator().next()) : null;
  }

  /** Monto escrito como 12.500,00, 12,500.00, 12 500 o Bs 12500; nulo si no es un monto. */
  static BigDecimal monto(String texto) {
    String t = texto.replaceAll("(?i)\\bbs\\.?|bolivianos", "").replaceAll("\\s", "");
    if (t.matches("[-–—]+")) {
      return BigDecimal.ZERO;
    }
    t = t.replaceAll("[.,]+$", "");
    if (!t.matches("\\d[\\d.,]*")) {
      return null;
    }
    Matcher m = DECIMALES.matcher(t);
    boolean conDecimales = m.matches();
    String entero = conDecimales ? m.group(1) : t;
    if (!entero.matches("\\d{1,12}|\\d{1,3}([.,]\\d{3}){1,3}")) {
      return null;
    }
    entero = entero.replaceAll("[.,]", "");
    return new BigDecimal(conDecimales ? entero + "." + m.group(2) : entero);
  }

  /** Minúsculas, sin tildes y solo con letras, números y un espacio entre palabras. */
  static String clave(String texto) {
    return Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "")
        .toLowerCase(Locale.ROOT)
        .replaceAll("[^a-z0-9]+", " ")
        .strip();
  }

  private static String limpio(String texto, int maximo) {
    if (texto == null || texto.isBlank()) {
      return null;
    }
    String t = texto.replaceAll("\\s+", " ").strip();
    return t.length() <= maximo ? t : t.substring(0, maximo);
  }
}
