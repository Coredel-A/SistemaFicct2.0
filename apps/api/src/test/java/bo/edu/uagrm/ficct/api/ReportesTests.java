package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 7, MOD-16 (RF-30, RF-33; CU-29, CU-30; FEAT-ANA-001): reportes agregados con fuente y
 * periodo, sin ceros inventados, montos del POA solo para el Director y sin estimaciones. Datos
 * ficticios en años que no usan otras pruebas.
 */
class ReportesTests extends PruebaIntegracionApi {

  private JsonNode reporte(MockHttpSession sesion, String consulta) throws Exception {
    return json.readTree(
        mvc.perform(get("/api/reportes/" + consulta).session(sesion))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8));
  }

  private String csv(MockHttpSession sesion, String area, String filtros) throws Exception {
    return mvc.perform(get("/api/reportes/" + area + "/csv" + filtros).session(sesion))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString(StandardCharsets.UTF_8);
  }

  private static JsonNode cifra(JsonNode reporte, String clave) {
    return StreamSupport.stream(reporte.get("cifras").spliterator(), false)
        .filter(c -> c.get("clave").asString().equals(clave))
        .findFirst()
        .orElse(null);
  }

  private static int valor(JsonNode reporte, String clave) {
    return cifra(reporte, clave).get("valor").intValue();
  }

  private void oficio(String tipo, String creado, String seguimiento, boolean anulado) {
    long autor = crearUsuario(nombreUnico("autor"), Perfil.SECRETARIA);
    jdbc.update(
        """
        INSERT INTO correspondencia (tipo, asunto, remitente, fecha_seguimiento, creado_en,
          creado_por_id, anulada_en, anulada_por_id, motivo_anulacion)
        VALUES (?, 'Asunto reservado', 'Remitente reservado', CAST(? AS date),
          CAST(? AS timestamptz), ?, CAST(? AS timestamptz), ?, ?)
        """,
        tipo,
        seguimiento,
        creado,
        autor,
        anulado ? creado : null,
        anulado ? autor : null,
        anulado ? "Motivo ficticio" : null);
  }

  private void evento(String fecha) {
    jdbc.update(
        """
        INSERT INTO evento (nombre, tipo, fecha_inicio, fecha_fin, lugar_o_enlace, expositor,
          registrado_en, registrado_por_id)
        VALUES ('Evento ficticio', 'Taller', CAST(? AS date), CAST(? AS date), 'Aula',
          'Expositor Reservado', now(), ?)
        """,
        fecha,
        fecha,
        crearUsuario(nombreUnico("autor"), Perfil.SECRETARIA));
  }

  // ---------- origen y permisos ----------

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void cada_area_informa_fuente_periodo_y_momento_del_calculo(Perfil perfil) throws Exception {
    MockHttpSession sesion = sesionDe(perfil);
    JsonNode opciones = reporte(sesion, "opciones");
    assertThat(opciones.get("areas").size()).isEqualTo(6);
    for (JsonNode a : opciones.get("areas")) {
      JsonNode r = reporte(sesion, a.get("area").asString().toLowerCase());
      for (String campo : new String[] {"titulo", "fuente", "periodo", "calculadoEn"}) {
        assertThat(r.get(campo).asString()).as(a + " " + campo).isNotBlank();
      }
      assertThat(r.get("cifras").size()).isPositive();
    }
  }

  @Test
  void sin_sesion_o_con_un_area_inexistente_no_hay_reporte() throws Exception {
    for (String ruta : new String[] {"opciones", "poa", "poa/csv", "estimaciones"}) {
      mvc.perform(get("/api/reportes/" + ruta)).andExpect(status().isUnauthorized());
    }
    mvc.perform(get("/api/reportes/postulantes").session(sesionDe(Perfil.DIRECTOR)))
        .andExpect(status().isNotFound());
  }

  // ---------- correspondencia ----------

  @Test
  void la_correspondencia_se_cuenta_por_periodo_sin_anulados() throws Exception {
    oficio("RECIBIDA", "2004-03-10T15:00:00Z", "2004-03-20", false);
    oficio("EMITIDA", "2004-05-10T15:00:00Z", null, false);
    oficio("EMITIDA", "2004-05-11T15:00:00Z", "2004-05-12", true);

    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    JsonNode r = reporte(sesion, "correspondencia?desde=2004-03-01&hasta=2004-05-31");
    assertThat(valor(r, "registrados")).isEqualTo(2);
    assertThat(valor(r, "recibidos")).isEqualTo(1);
    assertThat(valor(r, "sinRespuesta")).isEqualTo(2);
    assertThat(valor(r, "seguimientoVencido")).isEqualTo(1);
    assertThat(r.get("periodo").asString()).startsWith("Del 01/03/2004 al 31/05/2004");
    assertThat(r.get("actualizadoEn").asString()).startsWith("2004-05-10");
    // Abril no tuvo oficios y el sistema ya los registraba: ese cero sí es un dato.
    JsonNode meses = r.get("tablas").get(0).get("filas");
    assertThat(meses.size()).isEqualTo(3);
    assertThat(meses.get(1).get("nombre").asString()).isEqualTo("04/2004");
    assertThat(meses.get(1).get("valores").get(0).intValue()).isZero();
    assertThat(r.toString()).doesNotContain("reservado");

    mvc.perform(
            get("/api/reportes/correspondencia?desde=2004-05-31&hasta=2004-03-01").session(sesion))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("RANGO_FECHAS_INVALIDO"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"correspondencia", "eventos"})
  void sin_registros_no_hay_ceros_ni_en_el_csv(String area) throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    String filtros = "?desde=1991-01-01&hasta=1991-12-31";
    JsonNode r = reporte(sesion, area + filtros);
    assertThat(r.get("sinRegistros").asBoolean()).isTrue();
    assertThat(r.get("actualizadoEn").isNull()).isTrue();
    assertThat(r.get("cifras")).allMatch(c -> c.get("valor").isNull());
    assertThat(r.get("tablas").get(0).get("filas").size()).isZero();

    String[] lineas = csv(sesion, area, filtros).strip().split("\r\n");
    assertThat(lineas).hasSize(r.get("cifras").size() + 1);
    for (int i = 1; i < lineas.length; i++) {
      assertThat(lineas[i].split(";")[4]).isEqualTo("sin datos");
    }
  }

  // ---------- trámites ----------

  @Test
  void los_tramites_se_agrupan_por_tipo_y_situacion() throws Exception {
    String periodo = nombreUnico("R");
    abrirTemporada("CAMBIO_CARRERA", periodo);
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    Map<String, Object> datos = SolicitudesTests.solicitud("CAMBIO_CARRERA", "Persona Reservada");
    datos.put("periodo", periodo);
    for (int i = 0; i < 2; i++) {
      mvc.perform(
              org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                      "/api/solicitudes")
                  .session(director)
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(cuerpo(datos)))
          .andExpect(status().isCreated());
    }
    JsonNode r = reporte(director, "tramites?periodo=" + periodo);
    assertThat(valor(r, "solicitudes")).isEqualTo(2);
    assertThat(valor(r, "sinResultado")).isEqualTo(2);
    JsonNode fila = r.get("tablas").get(1).get("filas").get(0);
    assertThat(fila.get("valores").get(0).intValue()).isEqualTo(2);
    assertThat(fila.get("valores").get(1).intValue()).isEqualTo(2);
    assertThat(r.toString()).doesNotContain("Reservada", "FICTICIO");
  }

  // ---------- oferta ----------

  /** Oferta de tres grupos con las capacidades indicadas (nulo: sin registrar). */
  private String oferta(Integer... capacidades) {
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    String periodo = nombreUnico("O");
    long malla =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', 1, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            nombreUnico("REP"),
            autor);
    long materia =
        jdbc.queryForObject(
            """
            INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
            VALUES (?, 1, 'PRB-101', 'Materia ficticia', 1) RETURNING id
            """,
            Long.class,
            malla);
    long oferta =
        jdbc.queryForObject(
            """
            INSERT INTO oferta_version (carrera_codigo, periodo, numero, malla_version_id, fuente,
              registrado_en, registrado_por_id)
            SELECT carrera_codigo, ?, 1, id, 'Fuente ficticia', now(), ? FROM malla_version
            WHERE id = ? RETURNING id
            """,
            Long.class,
            periodo,
            autor,
            malla);
    int orden = 1;
    for (Integer capacidad : capacidades) {
      jdbc.update(
          """
          INSERT INTO oferta_grupo (oferta_id, malla_version_id, materia_id, orden, codigo,
            modalidad, capacidad, capacidad_origen)
          VALUES (?, ?, ?, ?, ?, 'PRESENCIAL', ?, ?)
          """,
          oferta,
          malla,
          materia,
          orden,
          "S" + orden++,
          capacidad,
          capacidad == null ? null : "Dato ficticio");
    }
    return periodo;
  }

  @Test
  void la_capacidad_ausente_no_es_cero_y_la_parcial_se_avisa() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);
    JsonNode sin = reporte(sesion, "oferta?periodo=" + oferta(null, null));
    assertThat(valor(sin, "grupos")).isEqualTo(2);
    assertThat(cifra(sin, "capacidad").get("valor").isNull()).isTrue();
    assertThat(sin.get("avisos").get(0).asString()).contains("Ningún grupo tiene capacidad");
    assertThat(sin.get("tablas").get(0).get("filas").get(0).get("valores").get(2).isNull())
        .isTrue();

    JsonNode parcial = reporte(sesion, "oferta?periodo=" + oferta(40, 35, null));
    assertThat(valor(parcial, "capacidad")).isEqualTo(75);
    assertThat(valor(parcial, "materias")).isEqualTo(1);
    assertThat(parcial.get("avisos").get(0).asString()).contains("1 de 3 grupos");
    assertThat(cifra(parcial, "capacidad").get("detalle").asString()).contains("No es matrícula");

    JsonNode completa = reporte(sesion, "oferta?periodo=" + oferta(40));
    assertThat(completa.get("avisos").size()).isZero();
  }

  // ---------- POA ----------

  @Test
  void los_montos_del_poa_solo_llegan_al_director() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    int anio =
        jdbc.queryForObject(
            "SELECT max(y) FROM generate_series(2000, 2100) y"
                + " WHERE y NOT IN (SELECT anio FROM poa_gestion)",
            Integer.class);
    Map<String, Object> gestion = PoaTests.gestion(anio);
    gestion.put("presupuestoTotal", "7654321.00");
    mvc.perform(
            multipart("/api/poa")
                .file(
                    new MockMultipartFile(
                        "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(gestion).getBytes()))
                .file(
                    new MockMultipartFile(
                        "firmado", "poa.pdf", "application/pdf", ArchivosDePrueba.pdf()))
                .session(director)
                .with(csrf()))
        .andExpect(status().isCreated());

    JsonNode r = reporte(director, "poa?gestion=" + anio);
    assertThat(valor(r, "total")).isEqualTo(7654321);
    // Sin avances no hay avance ni ejecución que informar.
    assertThat(cifra(r, "avance").get("valor").isNull()).isTrue();
    assertThat(cifra(r, "ejecutado").get("valor").isNull()).isTrue();
    assertThat(r.get("avisos").get(0).asString()).contains("Ninguna actividad tiene avance");
    assertThat(csv(director, "poa", "?gestion=" + anio)).contains("7654321;Bs");

    for (Perfil perfil : new Perfil[] {Perfil.COORDINACION, Perfil.SECRETARIA}) {
      MockHttpSession sesion = sesionDe(perfil);
      JsonNode suyo = reporte(sesion, "poa?gestion=" + anio);
      assertThat(valor(suyo, "actividades")).isEqualTo(2);
      assertThat(cifra(suyo, "total")).isNull();
      assertThat(suyo.toString()).doesNotContain("7654321", "BOLIVIANOS");
      assertThat(csv(sesion, "poa", "?gestion=" + anio)).doesNotContain("7654321", ";Bs;");
    }
  }

  // ---------- eventos y exportación ----------

  @Test
  void el_csv_lleva_periodo_y_fuente_en_cada_cifra_y_queda_auditado() throws Exception {
    evento("2005-02-10");
    evento("2005-02-20");
    MockHttpSession sesion = sesionDe(Perfil.COORDINACION);
    long antes = auditoriaDeEntidad("REPORTE_EXPORTADO", "reporte", "EVENTOS").size();

    String filtros = "?desde=2005-02-01&hasta=2005-02-28";
    mvc.perform(get("/api/reportes/eventos/csv" + filtros).session(sesion))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
        .andExpect(
            header().string("Content-Disposition", "attachment; filename=\"reporte-eventos.csv\""));
    String[] lineas = csv(sesion, "eventos", filtros).strip().split("\r\n");
    assertThat(lineas[0]).startsWith((char) 0xFEFF + "Área;Cuadro;Categoría;Indicador;Valor");
    for (int i = 1; i < lineas.length; i++) {
      assertThat(lineas[i])
          .contains("Del 01/02/2005 al 28/02/2005", "Eventos de la memoria institucional");
    }
    assertThat(lineas[1]).startsWith("Eventos institucionales;Resumen;;Eventos;2;cantidad;");
    assertThat(String.join("", lineas)).doesNotContain("Reservado");
    assertThat(auditoriaDeEntidad("REPORTE_EXPORTADO", "reporte", "EVENTOS"))
        .hasSize((int) antes + 2);
  }

  // ---------- estimaciones ----------

  @Test
  void no_hay_estimaciones_y_se_explica_por_que() throws Exception {
    for (Perfil perfil : new Perfil[] {Perfil.DIRECTOR, Perfil.COORDINACION}) {
      JsonNode e = reporte(sesionDe(perfil), "estimaciones");
      assertThat(e.get("disponible").asBoolean()).isFalse();
      assertThat(e.get("motivo").asString()).contains("no tiene inscritos");
      assertThat(e.get("datos").size()).isEqualTo(4);
    }
    mvc.perform(get("/api/reportes/estimaciones").session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(status().isForbidden());
  }
}
