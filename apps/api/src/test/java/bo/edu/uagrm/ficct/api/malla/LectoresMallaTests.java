package bo.edu.uagrm.ficct.api.malla;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.LecturaMalla;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.MateriaBorrador;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.PaginaLeida;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.Trozo;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Reconocimiento de una malla en hojas de cálculo y dibujos (CU-18, CU-24). Datos ficticios. */
class LectoresMallaTests {

  @TempDir Path carpeta;

  private static List<String> fila(String... celdas) {
    return Arrays.asList(celdas);
  }

  private static List<String> previos(LecturaMalla l, int i) {
    return l.materias().get(i).prerrequisitos().stream()
        .map(p ->
            l.materias().stream()
                .filter(m -> m.clave().equals(p.clave()))
                .findFirst()
                .orElseThrow()
                .sigla())
        .toList();
  }

  // ---------- hojas ----------

  @Test
  void lee_una_tabla_por_los_titulos_de_sus_columnas() {
    LecturaMalla l =
        LectorHojaMalla.leer(
            List.of(
                List.of(
                    fila("PLAN FICTICIO"),
                    fila("N°", "SEMESTRE", "SIGLA", "ASIGNATURA", "PRE-REQUISITOS", "Mención"),
                    fila("1", "1er", "FIC110", "Dibujo ficticio I", "Ninguno", ""),
                    fila("2", "", "FIC111", "Lógica, formas y color", "", ""),
                    fila("3", "Segundo semestre", "FIC120", "Dibujo ficticio II", "FIC110, 111"),
                    fila("4", "3", "FIC130", "Taller", "Lógica, formas y color", "Arte"),
                    fila("5", "3", "FIC131", "Proyecto", "FIC-999; fic 120"),
                    fila("6", "3", "FIC131", "Proyecto", "repetida"))));

    assertThat(l.materias())
        .extracting(MateriaBorrador::sigla)
        .containsExactly("FIC110", "FIC111", "FIC120", "FIC130", "FIC131");
    assertThat(l.materias()).extracting(MateriaBorrador::semestre).containsExactly(1, 1, 2, 3, 3);
    assertThat(l.materias()).allMatch(MateriaBorrador::porComprobar);
    assertThat(l.cantidadSemestres()).isEqualTo(3);
    assertThat(l.materias().get(3).mencion()).isEqualTo("Arte");
    assertThat(previos(l, 0)).isEmpty();
    assertThat(previos(l, 2)).containsExactly("FIC110");
    assertThat(previos(l, 3)).containsExactly("FIC111");
    // Lo que no coincide no se adivina: se avisa.
    assertThat(l.avisos()).singleElement().asString().contains("111", "FIC-999", "fic 120");
  }

  @Test
  void lee_secciones_por_semestre_y_un_cuadro_con_un_semestre_por_columna() {
    LecturaMalla secciones =
        LectorHojaMalla.leer(
            List.of(
                List.of(fila("sin relación")),
                List.of(
                    fila("", "PRIMER SEMESTRE"),
                    fila("Código", "Materia"),
                    fila("FIC110", "Dibujo"),
                    fila("", "SEMESTRE 2"),
                    fila("FIC120", "Color"))));
    assertThat(secciones.materias()).extracting(MateriaBorrador::semestre).containsExactly(1, 2);

    LecturaMalla cuadro =
        LectorHojaMalla.leer(
            List.of(
                List.of(
                    fila("Semestre 1", "Semestre 2", "Semestre 3"),
                    fila("FIC110 - Dibujo", "Color", "FIC130"),
                    fila("", "FIC121\nFormas", "Taller"))));
    assertThat(cuadro.materias())
        .extracting(m -> m.semestre() + " " + m.sigla() + " " + m.nombre())
        .containsExactly("1 FIC110 Dibujo", "2  Color", "2 FIC121 Formas", "3 FIC130 Taller");
  }

  @Test
  void una_hoja_sin_malla_no_inventa_materias() {
    assertThat(LectorHojaMalla.leer(List.of(List.of(fila("a", "b"), fila("1", "2")))).materias())
        .isEmpty();
  }

  @Test
  void lee_las_celdas_de_un_xlsx_sin_resolver_entidades_externas() throws IOException {
    Path xlsx =
        xlsx(
            "<sst><si><t>Dibujo</t></si><si><r><t>Co</t></r><r><t>lor</t></r></si></sst>",
            """
            <worksheet><sheetData><row r="1"><c r="A1" t="s"><v>0</v></c>
            <c r="C1" t="s"><v>1</v></c></row><row r="3"><c r="B3"><f>1+1</f><v>2</v></c>
            <c r="C3" t="inlineStr"><is><t>Texto</t></is></c></row></sheetData></worksheet>
            """);
    assertThat(HojaCalculo.leer(xlsx, FormatoDocumento.XLSX))
        .containsExactly(List.of(fila("Dibujo", "", "Color"), fila(), fila("", "2", "Texto")));

    Path conEntidad =
        xlsx(
            "<!DOCTYPE s [<!ENTITY x SYSTEM \"file:///etc/hosts\">]><sst><si><t>&x;</t></si></sst>",
            "<worksheet><c r=\"A1\" t=\"s\"><v>0</v></c></worksheet>");
    assertThatThrownBy(() -> HojaCalculo.leer(conEntidad, FormatoDocumento.XLSX))
        .isInstanceOf(IOException.class);
  }

  @Test
  void lee_csv_con_comillas_y_codificacion_de_excel() throws IOException {
    Path csv = carpeta.resolve("malla.csv");
    Files.write(
        csv,
        "Sigla;Materia\r\nFIC110;\"Diseño; \"\"uno\"\"\""
            .getBytes(Charset.forName("windows-1252")));
    assertThat(HojaCalculo.leer(csv, FormatoDocumento.CSV))
        .containsExactly(List.of(fila("Sigla", "Materia"), fila("FIC110", "Diseño; \"uno\"")));
  }

  private Path xlsx(String textos, String hoja) throws IOException {
    Path archivo = Files.createTempFile(carpeta, "hoja", ".xlsx");
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archivo))) {
      for (String[] e :
          new String[][] {{"xl/sharedStrings.xml", textos}, {"xl/worksheets/sheet1.xml", hoja}}) {
        zip.putNextEntry(new ZipEntry(e[0]));
        zip.write(e[1].getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
      }
    }
    return archivo;
  }

  // ---------- dibujos ----------

  /** Tres semestres en filas, con el primero abajo, y un título que no es de ninguna materia. */
  @Test
  void con_siglas_el_semestre_es_la_fila_y_el_nombre_lo_escrito_debajo() {
    List<Trozo> palabras = new ArrayList<>();
    palabras.add(new Trozo("MALLA", 300, 10, 80, 20));
    String[][] siglas = {{"FIC310", "FIC3I1"}, {"FIC21O", "FIC211"}, {"FIC110", "FIC111"}};
    for (int f = 0; f < 3; f++) {
      for (int c = 0; c < 2; c++) {
        int x = 100 + c * 300;
        int y = 100 + f * 200;
        palabras.add(new Trozo(siglas[f][c], x, y, 60, 20));
        palabras.add(new Trozo("Materia", x - 30, y + 40, 60, 20));
        palabras.add(new Trozo("ficticia", x + 40, y + 41, 60, 20));
        palabras.add(new Trozo("|", x, y + 70, 8, 20));
      }
    }
    LecturaMalla l = LectorDiagramaMalla.leer(List.of(new PaginaLeida(palabras, List.of())));
    assertThat(l.materias())
        .extracting(m -> m.semestre() + " " + m.sigla() + " " + m.nombre())
        .containsExactly(
            "1 FIC110 Materia ficticia I",
            "1 FIC111 Materia ficticia I",
            "2 FIC210 Materia ficticia I",
            "2 FIC211 Materia ficticia I",
            "3 FIC310 Materia ficticia I",
            "3 FIC311 Materia ficticia I");
    assertThat(l.cantidadSemestres()).isEqualTo(3);
    assertThat(l.avisos()).anyMatch(a -> a.contains("flechas"));
  }

  @Test
  void sin_siglas_cada_columna_de_recuadros_es_un_semestre_y_la_leyenda_se_omite() {
    List<Trozo> recuadros = new ArrayList<>();
    recuadros.add(new Trozo("Plan común", 0, 0, 500, 20));
    for (int c = 0; c < 4; c++) {
      for (int f = 0; f < 3; f++) {
        recuadros.add(
            new Trozo("Materia " + (c + 1) + (char) ('a' + f), c * 120, 50 + f * 60, 100, 40));
      }
    }
    recuadros.set(1, new Trozo("~", 0, 50, 100, 40));
    recuadros.add(new Trozo("Área básica", 700, 50, 100, 40));
    LecturaMalla l = LectorDiagramaMalla.leer(List.of(new PaginaLeida(List.of(), recuadros)));

    assertThat(l.materias()).hasSize(12).allMatch(m -> m.sigla().isEmpty());
    assertThat(l.cantidadSemestres()).isEqualTo(4);
    // Un recuadro ilegible se conserva sin nombre.
    assertThat(l.materias().getFirst().nombre()).isEmpty();
    assertThat(l.avisos()).anyMatch(a -> a.contains("no se pudo leer: 1"));
  }

  @Test
  void corrige_los_numeros_romanos_que_confunde_el_ocr() {
    assertThat(TextoMalla.nombreLeido("Cálculo |")).isEqualTo("Cálculo I");
    assertThat(TextoMalla.nombreLeido("Cálculo ll")).isEqualTo("Cálculo II");
    assertThat(TextoMalla.nombreLeido("Cálculo |11")).isEqualTo("Cálculo III");
    assertThat(TextoMalla.nombreLeido("Cálculo IV")).isEqualTo("Cálculo IV");
    assertThat(TextoMalla.nombreLeido("Electiva 2")).isEqualTo("Electiva 2");
    assertThat(TextoMalla.nombreLeido("Control")).isEqualTo("Control");
  }
}
