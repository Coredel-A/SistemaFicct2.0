package bo.edu.uagrm.ficct.api.poa;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.uagrm.ficct.api.ocr.MotorOcr.PaginaTabla;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.Trozo;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.ActividadLeida;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.LecturaPoa;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.PartidaLeida;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** RF-22: reconocimiento de las tablas de un POA. Textos y montos ficticios. */
class LectorPoaTests {

  private static final int ANCHO = 100;
  private static final int ALTO = 20;

  /** Cuadrícula desde {@code y}; una celda vacía no tiene texto y no llega al lector. */
  private static List<Trozo> cuadro(int y, String... filas) {
    List<Trozo> celdas = new ArrayList<>();
    for (int f = 0; f < filas.length; f++) {
      String[] textos = filas[f].split("\\|", -1);
      for (int c = 0; c < textos.length; c++) {
        if (!textos[c].isBlank()) {
          celdas.add(new Trozo(textos[c].strip(), c * ANCHO, y + f * ALTO, ANCHO, ALTO));
        }
      }
    }
    return celdas;
  }

  private static PaginaTabla pagina(String texto, List<Trozo> celdas) {
    return new PaginaTabla(
        true, Arrays.stream(texto.split(" ")).map(p -> new Trozo(p, 0, 0, 1, 1)).toList(), celdas);
  }

  @Test
  void lee_actividades_partidas_gestion_y_total() {
    List<Trozo> celdas =
        new ArrayList<>(
            cuadro(
                100,
                "Código|Actividad|Indicador|Meta|Unidad responsable|Presupuesto (Bs)",
                "1.1|Equipos ficticios|Equipos|10 equipos|Laboratorio|1.200,50",
                "1.2|Curso ficticio|||Coordinación|800"));
    celdas.add(new Trozo("TOTAL", 0, 160, 500, ALTO));
    celdas.add(new Trozo("2.000,50", 500, 160, ANCHO, ALTO));
    List<Trozo> segunda =
        cuadro(
            50,
            "Partida|Descripción|Monto (Bs)",
            "20000|Servicios ficticios|1.000,00",
            "21000|Servicios básicos ficticios|1.000,00",
            "40000|Activos ficticios|1.000,50");

    LecturaPoa l =
        LectorPoa.leer(
            List.of(
                pagina("Aprobado en 2025 Gestión: 2026 Presupuesto total: Bs 2.000,50", celdas),
                pagina("", segunda)));

    assertThat(l.anio()).isEqualTo(2026);
    assertThat(l.presupuestoTotal()).isEqualByComparingTo("2000.50");
    assertThat(l.digital()).isTrue();
    assertThat(l.actividades())
        .containsExactly(
            new ActividadLeida(
                "1.1",
                "Equipos ficticios",
                "Equipos",
                "10 equipos",
                "Laboratorio",
                new BigDecimal("1200.50")),
            new ActividadLeida(
                "1.2", "Curso ficticio", null, null, "Coordinación", new BigDecimal("800")));
    // El grupo 20000 solo suma su detalle: no se cuenta dos veces.
    assertThat(l.partidas()).extracting(PartidaLeida::codigo).containsExactly("21000", "40000");
    assertThat(l.avisos()).isEmpty();
  }

  @Test
  void sigue_la_tabla_en_otra_pagina_y_avisa_lo_que_no_pudo_leer() {
    LecturaPoa l =
        LectorPoa.leer(
            List.of(
                pagina(
                    "POA 2024 y 2025",
                    cuadro(0, "Operaciones|Meta Gestión|Monto Programado", "Primera|5|1.000")),
                pagina(
                    "",
                    cuadro(0, "Segunda|7|1O.0x0", "Objetivo de otra sección||", "TOTAL||3.000"))));

    assertThat(l.actividades())
        .extracting(ActividadLeida::descripcion)
        .containsExactly("Primera", "Segunda");
    assertThat(l.actividades().get(1).presupuesto()).isNull();
    assertThat(l.presupuestoTotal()).isEqualByComparingTo("3000");
    assertThat(l.avisos())
        .hasSize(2)
        .anyMatch(a -> a.contains("no se pudo leer"))
        .anyMatch(a -> a.contains("no coincide"));
  }

  @Test
  void con_titulos_en_varios_niveles_toma_el_total_y_omite_las_filas_que_suman() {
    List<Trozo> celdas = new ArrayList<>();
    celdas.add(new Trozo("Código", 0, 0, 100, 40));
    celdas.add(new Trozo("Descripción de Operación - Actividad", 100, 0, 100, 40));
    celdas.add(new Trozo("PRESUPUESTO EN BS", 200, 0, 300, 20));
    celdas.add(new Trozo("Corriente", 200, 20, 100, 20));
    celdas.add(new Trozo("Inversión", 300, 20, 100, 20));
    celdas.add(new Trozo("TOTAL", 400, 20, 100, 20));
    celdas.addAll(
        cuadro(
            40,
            "1.1|Operación ficticia|200|300|500",
            "1.1.1|Actividad ficticia uno|100|100|200",
            "1.1.2|Actividad ficticia dos|100|200|300"));

    LecturaPoa l = LectorPoa.leer(List.of(pagina("sin año", celdas)));

    assertThat(l.actividades())
        .extracting(ActividadLeida::codigo)
        .containsExactly("1.1.1", "1.1.2");
    assertThat(l.actividades().get(0).presupuesto()).isEqualByComparingTo("200");
    assertThat(l.anio()).isNull();
    assertThat(l.avisos()).anyMatch(a -> a.contains("año")).anyMatch(a -> a.contains("omitidas"));
  }

  @Test
  void un_documento_sin_tablas_de_poa_no_inventa_datos() {
    LecturaPoa l =
        LectorPoa.leer(List.of(pagina("Una carta", cuadro(0, "Nombre|Cargo", "Alguien|Otro"))));
    assertThat(l.actividades()).isEmpty();
    assertThat(l.partidas()).isEmpty();
    assertThat(l.presupuestoTotal()).isNull();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = ';',
      value = {
        "12.500,00;12500",
        "12,500.75;12500.75",
        "Bs 12 500;12500",
        "Bs. 1.234.567,8;1234567.8",
        "12.500;12500",
        "350;350",
        "-;0"
      })
  void entiende_los_montos_habituales(String texto, BigDecimal esperado) {
    assertThat(LectorPoa.monto(texto)).isEqualByComparingTo(esperado);
  }

  @ParameterizedTest
  @ValueSource(strings = {"1O.000", "doce", "1.23.456", "50 %", ""})
  void no_adivina_un_monto_dudoso(String texto) {
    assertThat(LectorPoa.monto(texto)).isNull();
  }
}
