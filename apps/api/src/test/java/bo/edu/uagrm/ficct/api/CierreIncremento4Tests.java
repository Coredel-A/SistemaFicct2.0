package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Cierre del Incremento 4 (DECISION_REGISTER, §Definiciones delegadas por el usuario, 2026-12-11):
 * estados del ciclo de la oferta y corrección de una oferta en curso, aviso de capacidad sobre el
 * freno y docente registrado desde su postulación. Datos ficticios.
 */
class CierreIncremento4Tests extends PruebaIntegracionApi {

  private JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  private ResultActions enviarJson(String ruta, MockHttpSession sesion, Map<String, ?> datos)
      throws Exception {
    return mvc.perform(
        post(ruta)
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  private ResultActions enviar(
      String ruta, MockHttpSession sesion, Map<String, ?> datos, byte[] documento)
      throws Exception {
    MockMultipartHttpServletRequestBuilder peticion = multipart(ruta);
    peticion.file(
        new MockMultipartFile(
            "datos", "", MediaType.APPLICATION_JSON_VALUE, cuerpo(datos).getBytes()));
    if (documento != null) {
      peticion.file(
          new MockMultipartFile("documento", "archivo.pdf", "application/pdf", documento));
    }
    return mvc.perform(peticion.session(sesion).with(csrf()));
  }

  private long malla() {
    long id =
        jdbc.queryForObject(
            """
            INSERT INTO malla_version (carrera_codigo, carrera_nombre, numero, fuente,
              registrado_en, registrado_por_id)
            VALUES (?, 'Carrera ficticia', 1, 'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            nombreUnico("PRB").toUpperCase(),
            crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR));
    jdbc.update(
        """
        INSERT INTO malla_materia (version_id, orden, sigla, nombre, semestre)
        VALUES (?, 1, 'PRB-101', 'Materia ficticia', 1)
        """,
        id);
    return id;
  }

  private static Map<String, Object> grupo(Integer capacidad) {
    Map<String, Object> g = new HashMap<>();
    g.put("materiaSigla", "PRB-101");
    g.put("codigo", "SA");
    g.put("modalidad", "PRESENCIAL");
    g.put("capacidad", capacidad);
    g.put("capacidadOrigen", "Planificación ficticia del periodo");
    g.put("sesiones", List.of(Map.of("dia", 1, "horaInicio", "07:00", "horaFin", "08:30")));
    return g;
  }

  private static Map<String, Object> oferta(long malla, Integer capacidad, String oficio) {
    Map<String, Object> o = new HashMap<>();
    o.put("periodo", "2-2027");
    o.put("mallaVersionId", malla);
    o.put("fuente", "Planificación ficticia");
    o.put("grupos", List.of(grupo(capacidad)));
    o.put("oficioCorreccion", oficio);
    return o;
  }

  private static List<String> tipos(JsonNode detalle) {
    return detalle.path("advertencias").valueStream().map(a -> a.path("tipo").asString()).toList();
  }

  @Test
  void solo_el_director_corrige_una_oferta_en_curso() {
    assertThat(MatrizPermisos.tienePermiso(Perfil.DIRECTOR, Permiso.CORREGIR_OFERTA_EN_CURSO))
        .isTrue();
    assertThat(MatrizPermisos.tienePermiso(Perfil.COORDINACION, Permiso.CORREGIR_OFERTA_EN_CURSO))
        .isFalse();
    assertThat(MatrizPermisos.tienePermiso(Perfil.SECRETARIA, Permiso.CORREGIR_OFERTA_EN_CURSO))
        .isFalse();
  }

  @Test
  void la_oferta_aceptada_pasa_a_en_curso_y_a_cerrado_y_se_corrige_con_oficio() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long malla = malla();
    long id =
        leer(enviarJson("/api/ofertas", coordinacion, oferta(malla, 40, null))
                .andExpect(status().isCreated()))
            .at("/oferta/id")
            .asLong();
    String estado = "/api/ofertas/" + id + "/estado";

    // EN_CURSO solo sigue a ACEPTADO.
    enviar(estado, coordinacion, Map.of("estado", "EN_CURSO"), null)
        .andExpect(status().isConflict());
    enviar(estado, coordinacion, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isCreated());
    enviar(estado, coordinacion, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.pdf())
        .andExpect(status().isCreated());
    enviar(estado, coordinacion, Map.of("estado", "EN_CURSO"), ArchivosDePrueba.pdf())
        .andExpect(status().isBadRequest());
    enviar(estado, coordinacion, Map.of("estado", "EN_CURSO"), null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.oferta.estado").value("EN_CURSO"));

    // Corrección del periodo en curso: solo el Director y con el oficio al CPD.
    enviarJson("/api/ofertas", coordinacion, oferta(malla, 40, "OF-FICTICIO-9/2027"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.codigo").value("CORRECCION_SOLO_DIRECTOR"));
    enviarJson("/api/ofertas", director, oferta(malla, 40, " "))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("OFICIO_CPD_REQUERIDO"));
    long correccion =
        leer(enviarJson("/api/ofertas", director, oferta(malla, 45, "OF-FICTICIO-9/2027"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.oferta.numero").value(2))
                .andExpect(jsonPath("$.oferta.oficioCorreccion").value("OF-FICTICIO-9/2027")))
            .at("/oferta/id")
            .asLong();

    // La corrección sigue su propio ciclo hasta en curso y luego se cierra el periodo.
    String estado2 = "/api/ofertas/" + correccion + "/estado";
    enviar(estado2, director, Map.of("estado", "EN_ESPERA"), null).andExpect(status().isCreated());
    enviar(estado2, director, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.pdf())
        .andExpect(status().isCreated());
    enviar(estado2, director, Map.of("estado", "EN_CURSO"), null).andExpect(status().isCreated());
    enviar(estado2, coordinacion, Map.of("estado", "CERRADO"), null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.oferta.estado").value("CERRADO"));
    enviar(estado2, director, Map.of("estado", "EN_CURSO"), null).andExpect(status().isConflict());
    enviarJson("/api/ofertas", director, oferta(malla, 40, "OF-FICTICIO-10/2027"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("PERIODO_CERRADO"));
  }

  @Test
  void los_estados_del_ciclo_no_aplican_a_mesas_ni_cursos() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long id =
        leer(enviar(
                    "/api/mesas-cursos",
                    coordinacion,
                    MesasYCursosTests.registro(
                        "MESA_EXAMINADORA",
                        malla(),
                        List.of(
                            MesasYCursosTests.sesion(
                                "PRB-101", "2026-12-14", "08:00", null, "TODOS", List.of()))),
                    null)
                .andExpect(status().isCreated()))
            .at("/registro/id")
            .asLong();
    String estado = "/api/mesas-cursos/" + id + "/versiones/1/estado";
    enviar(estado, coordinacion, Map.of("estado", "EN_ESPERA"), null)
        .andExpect(status().isCreated());
    enviar(estado, coordinacion, Map.of("estado", "ACEPTADO"), ArchivosDePrueba.pdf())
        .andExpect(status().isCreated());
    enviar(estado, coordinacion, Map.of("estado", "EN_CURSO"), null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("ESTADO_NO_APLICA"));
  }

  @Test
  void la_capacidad_sobre_el_freno_avisa_hasta_adjuntar_la_aprobacion() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    JsonNode normal =
        leer(
            enviarJson("/api/ofertas", coordinacion, oferta(malla(), 100, null))
                .andExpect(status().isCreated()));
    assertThat(tipos(normal)).doesNotContain("CAPACIDAD_SOBRE_FRENO");

    JsonNode alta =
        leer(
            enviarJson("/api/ofertas", coordinacion, oferta(malla(), 120, null))
                .andExpect(status().isCreated()));
    assertThat(tipos(alta)).contains("CAPACIDAD_SOBRE_FRENO");

    String ruta = "/api/ofertas/" + alta.at("/oferta/id").asLong() + "/documentos";
    JsonNode aprobada =
        leer(
            enviar(
                    ruta,
                    coordinacion,
                    Map.of("tipo", "APROBACION_VICEDECANO"),
                    ArchivosDePrueba.pdf())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentos[0].tipo").value("APROBACION_VICEDECANO")));
    assertThat(tipos(aprobada)).doesNotContain("CAPACIDAD_SOBRE_FRENO");
  }

  // ---------- docente desde su postulación ----------

  private long postulacion() {
    long autor = crearUsuario(nombreUnico("autor"), Perfil.DIRECTOR);
    long convocatoria =
        jdbc.queryForObject(
            """
            INSERT INTO convocatoria_docente (titulo, fecha_inicio, fecha_cierre, criterios, fuente,
              registrado_en, registrado_por_id)
            VALUES ('Convocatoria ficticia', '2026-11-01', '2026-11-30', 'Criterios ficticios',
              'Fuente ficticia', now(), ?) RETURNING id
            """,
            Long.class,
            autor);
    return jdbc.queryForObject(
        """
        INSERT INTO postulacion_docente (convocatoria_id, nombre_postulante, fecha_recepcion,
          registrado_en, registrado_por_id)
        VALUES (?, 'Postulante ficticio', '2026-11-10', now(), ?) RETURNING id
        """,
        Long.class,
        convocatoria,
        autor);
  }

  @Test
  void el_director_registra_un_docente_desde_su_postulacion() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    long postulacion = postulacion();

    Map<String, Object> datos = DirectorioDocentesTests.docente("Docente ficticio", null);
    datos.put("postulacionOrigenId", postulacion);
    enviarJson("/api/docentes", coordinacion, datos)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.codigo").value("ORIGEN_SOLO_DIRECTOR"));

    Map<String, Object> inexistente = DirectorioDocentesTests.docente("Docente ficticio", null);
    inexistente.put("postulacionOrigenId", 99_999_999L);
    enviarJson("/api/docentes", director, inexistente)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("POSTULACION_INEXISTENTE"));

    long id =
        leer(enviarJson("/api/docentes", director, datos)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origen.postulacionId").value(postulacion)))
            .at("/docente/id")
            .asLong();

    Map<String, Object> repetido = DirectorioDocentesTests.docente("Otro docente ficticio", null);
    repetido.put("postulacionOrigenId", postulacion);
    enviarJson("/api/docentes", director, repetido)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("POSTULACION_YA_USADA"));

    // El origen solo lo ve quien consulta postulantes (Director).
    mvc.perform(get("/api/docentes/" + id).session(director))
        .andExpect(jsonPath("$.origen.convocatoriaId").isNumber());
    mvc.perform(get("/api/docentes/" + id).session(coordinacion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.origen").doesNotExist());
  }
}
