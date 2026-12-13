package bo.edu.uagrm.ficct.api.solicitudes;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.DocumentoReconocido;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LecturaDocumento;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Lectura de los documentos de un caso especial (CU-09). Los textos imitan la forma en que el OCR
 * lee la carta, la boleta y la malla, con sus errores habituales; las personas son ficticias.
 */
class LectorSolicitudTests {

  private static final String CARTA =
      """
      1/01/30, 12:00 p.m. Carta a director de carrera FICCT E-

      Santa Cruz de la Sierra, 1 de enero de 2030

      Director de Carrera de Ingeniería en Sistemas
      FICCT - UAGRM

      Ref.: SOLICITUD DE CASO ESPECIAL

      Mediante la presente carta solicito a su autoridad la inscripción por caso especial de las siguientes materias:

      $ Materia Sigla

      1 Base de datos | INF312
      2 Programación ll INF21O

      Por los siguientes motivos:

      e Aprobar en menor tiempo.
      e Nivelarme.

      Esperando su aceptación y agradeciéndole de ante mano me despido muy atentamente.

      Univ: PERSONA FICTICIA PRUEBA
      Reg: 200000001
      Cl: 1234567
      Celular: 70000000

      Grupo

      SA
      SB

      1/1
      """;

  @Test
  void la_carta_da_nombre_registro_materias_con_grupo_y_motivos() {
    LecturaDocumento l = LectorSolicitud.leer(CARTA);
    assertThat(l.documento()).isEqualTo(DocumentoReconocido.CARTA);
    assertThat(l.estudianteNombre()).isEqualTo("PERSONA FICTICIA PRUEBA");
    assertThat(l.estudianteRegistro()).isEqualTo("200000001");
    assertThat(l.materias())
        .containsExactly(
            new MateriaSolicitada("INF312 Base de datos I", "SA"),
            new MateriaSolicitada("INF210 Programación II", "SB"));
    assertThat(l.descripcion()).isEqualTo("Aprobar en menor tiempo.\nNivelarme.");
    assertThat(l.ppa()).isNull();
    // No se devuelven el CI ni el teléfono.
    assertThat(l.toString()).doesNotContain("1234567", "70000000");
  }

  @Test
  void la_carta_con_una_tabla_con_bordes_tambien_da_materias_y_grupos() {
    String carta =
        """
        Director de Carrera
        solicito la inscripción de las siguientes materias:

        $ Materia Sigla Grupo

        Base de datos! | INF312 [| SA

        NS]

        Programación Il | INF210 | SB
        """;
    assertThat(LectorSolicitud.leer(carta).materias())
        .containsExactly(
            new MateriaSolicitada("INF312 Base de datos I", "SA"),
            new MateriaSolicitada("INF210 Programación II", "SB"));
  }

  @Test
  void si_los_grupos_no_coinciden_con_las_materias_quedan_vacios() {
    assertThat(LectorSolicitud.leer(CARTA.replace("SB\n", "")).materias())
        .extracting(MateriaSolicitada::grupo)
        .containsOnlyNulls();
  }

  @Test
  void la_boleta_da_el_registro_y_el_nombre_y_no_adivina_una_sigla_incompleta() {
    String boleta =
        """
        Boleta de inscripción Caso Especial

        Nro Registro Col.
        2 0 0 0 0 0 0 0 1 1234567

        Ape. Paterno Ape. Materno Nombres

        FICTICIA PRUEBA PERSONA

        Sigla materia Grupo

        N F 3 1 2 SA
        2 I N F 2 1 0 SB
        """;
    LecturaDocumento l = LectorSolicitud.leer(boleta);
    assertThat(l.documento()).isEqualTo(DocumentoReconocido.BOLETA);
    assertThat(l.estudianteRegistro()).isEqualTo("200000001");
    assertThat(l.estudianteNombre()).isEqualTo("FICTICIA PRUEBA PERSONA");
    assertThat(l.materias()).containsExactly(new MateriaSolicitada("INF210", "SB"));
  }

  @Test
  void la_malla_solo_da_el_nombre() {
    LecturaDocumento l =
        LectorSolicitud.leer(
            """
            Malla curricular de materias FICCT +

            INGENIERÍA EN SISTEMAS
            PERSONA FICTICIA PRUEBA

            Materias aprobadas Materias inscritas Materias caso especial

            INF511 INF512 INF513 INF552
            """);
    assertThat(l.documento()).isEqualTo(DocumentoReconocido.MALLA);
    assertThat(l.estudianteNombre()).isEqualTo("PERSONA FICTICIA PRUEBA");
    assertThat(l.materias()).isEmpty();
  }

  @Test
  void el_historico_del_perfil_da_nombre_registro_y_el_promedio_de_la_carrera() {
    String historico =
        """
        1/01/30, 12:00 p.m.
        Histórico

        ESTUDIANTE :
        200000001
        FICTICIA PRUEBA PERSONA
        Semestre/Año: 1- 2030

        MATERIA
        INF110 - INTRODUCCION A LA INFORMATICA
        Grupo: Z2 | PRESENCIAL | SANTA CRUZ

        P.P.A.C. 67.43

        Fecha: 2030-03-09 | PPS: 56.63

        P.P.A. 67 | P.P.A.E. 70

        PPA = 5) crédito de la materia x notas/ Y créditos
        PPAC = ) crédito de la materia x notas/ ) créditos
        """;
    LecturaDocumento l = LectorSolicitud.leer(historico);
    assertThat(l.documento()).isEqualTo(DocumentoReconocido.HISTORICO);
    assertThat(l.estudianteNombre()).isEqualTo("FICTICIA PRUEBA PERSONA");
    assertThat(l.estudianteRegistro()).isEqualTo("200000001");
    assertThat(l.ppa()).isEqualByComparingTo("67.43");
    // Son las materias cursadas, no las pedidas.
    assertThat(l.materias()).isEmpty();
    // Sin el promedio de la carrera vale el P.P.A.; la fórmula y los otros promedios, nunca.
    assertThat(ppa(historico.replace("P.P.A.C. 67.43", ""))).isEqualTo("67");
    assertThat(
            LectorSolicitud.leer(historico.replace("P.P.A.C. 67.43", "").replace("P.P.A. 67 |", ""))
                .ppa())
        .isNull();
  }

  @Test
  void el_ppa_se_lee_solo_si_el_documento_lo_rotula() {
    assertThat(ppa("Histórico académico\nPPA: 68,45")).isEqualTo("68.45");
    assertThat(ppa("Promedio Ponderado Acumulado (P.P.A.): 71.2")).isEqualTo("71.2");
    assertThat(ppa("P.P.A. 59")).isEqualTo("59");
    for (String texto : List.of("Nota final 68,45", "PPA: 168,45", "PPA pendiente", "")) {
      assertThat(LectorSolicitud.leer(texto).ppa()).as(texto).isNull();
    }
  }

  private static String ppa(String texto) {
    return LectorSolicitud.leer(texto).ppa().toPlainString();
  }
}
