package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/**
 * Incremento 4, etapa B (MOD-09; FEAT-ACAD-001; DEC-F-024): directorio mínimo de docentes activos
 * con historial de vigencias de solo inserción. Nombres y fuentes ficticios.
 */
class DirectorioDocentesTests extends PruebaIntegracionApi {

  static Map<String, Object> docente(String nombre, String identificador) {
    Map<String, Object> d = new HashMap<>();
    d.put("nombreCompleto", nombre);
    String codigo =
        identificador != null
            ? identificador
            : "DOC-" + java.util.UUID.randomUUID().toString().substring(0, 8);
    d.put("identificador", codigo);
    d.put("correoInstitucional", "docente." + codigo.toLowerCase() + "@ejemplo.test");
    d.put("categoria", "TITULAR");
    d.put("activoDesde", "2026-02-01");
    d.put("fuente", "Memorándum ficticio 01/2026");
    return d;
  }

  ResultActions registrarDocente(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    return mvc.perform(
        post("/api/docentes")
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  ResultActions registrarVigencia(MockHttpSession sesion, long id, String estado, String desde)
      throws Exception {
    return mvc.perform(
        post("/api/docentes/" + id + "/vigencias")
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                cuerpo(
                    Map.of("estado", estado, "desde", desde, "fuente", "Nota ficticia 02/2026"))));
  }

  JsonNode leer(ResultActions resultado) throws Exception {
    return json.readTree(resultado.andReturn().getResponse().getContentAsString());
  }

  @Test
  void la_matriz_permite_consultar_a_los_tres_y_registrar_a_director_y_coordinacion() {
    for (Perfil perfil : Perfil.values()) {
      assertThat(MatrizPermisos.permisosDe(perfil)).contains(Permiso.CONSULTAR_DOCENTES);
    }
    assertThat(MatrizPermisos.permisosDe(Perfil.DIRECTOR)).contains(Permiso.ADMINISTRAR_DOCENTES);
    assertThat(MatrizPermisos.permisosDe(Perfil.COORDINACION))
        .contains(Permiso.ADMINISTRAR_DOCENTES);
    assertThat(MatrizPermisos.permisosDe(Perfil.SECRETARIA))
        .doesNotContain(Permiso.ADMINISTRAR_DOCENTES);
  }

  @Test
  void coordinacion_registra_un_docente_activo_con_su_fuente_y_se_audita() throws Exception {
    MockHttpSession coordinacion = sesionDe(Perfil.COORDINACION);
    String identificador = nombreUnico("DOC");
    JsonNode detalle =
        leer(
            registrarDocente(coordinacion, docente("Docente ficticio uno", identificador))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.docente.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.docente.estadoDesde").value("2026-02-01"))
                .andExpect(jsonPath("$.historial.length()").value(1))
                .andExpect(jsonPath("$.historial[0].fuente").value("Memorándum ficticio 01/2026"))
                .andExpect(jsonPath("$.asignaciones.length()").value(0))
                .andExpect(jsonPath("$.aviso").isNotEmpty()));
    long id = detalle.get("docente").get("id").asLong();
    assertThat(auditoriaDe("DOCENTE_REGISTRADO", String.valueOf(id))).hasSize(1);

    MockHttpSession secretaria = sesionDe(Perfil.SECRETARIA);
    mvc.perform(get("/api/docentes").param("texto", identificador).session(secretaria))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].nombreCompleto").value("Docente ficticio uno"));
    registrarDocente(secretaria, docente("Otro docente ficticio", null))
        .andExpect(status().isForbidden());
  }

  @Test
  void el_identificador_no_se_repite_sin_distinguir_mayusculas() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String identificador = nombreUnico("doc");
    registrarDocente(director, docente("Docente ficticio A", identificador))
        .andExpect(status().isCreated());
    registrarDocente(director, docente("Docente ficticio B", identificador.toUpperCase()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("IDENTIFICADOR_DUPLICADO"));
  }

  @Test
  void faltan_la_fuente_o_la_fecha_y_se_rechaza() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    Map<String, Object> sinFuente = docente("Docente ficticio", null);
    sinFuente.put("fuente", " ");
    registrarDocente(director, sinFuente).andExpect(status().isBadRequest());
    Map<String, Object> sinFecha = docente("Docente ficticio", null);
    sinFecha.remove("activoDesde");
    registrarDocente(director, sinFecha).andExpect(status().isBadRequest());
  }

  @Test
  void la_vigencia_se_agrega_al_historial_sin_modificar_la_anterior() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String nombre = nombreUnico("Docente ficticio");
    long id =
        leer(registrarDocente(director, docente(nombre, null))).get("docente").get("id").asLong();

    registrarVigencia(director, id, "ACTIVO", "2026-03-01")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("ESTADO_SIN_CAMBIO"));
    registrarVigencia(director, id, "INACTIVO", "2026-01-15")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("FECHA_ANTERIOR_A_VIGENCIA"));
    registrarVigencia(director, id, "INACTIVO", "2026-07-01")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.docente.estado").value("INACTIVO"))
        .andExpect(jsonPath("$.historial.length()").value(2))
        .andExpect(jsonPath("$.historial[0].estado").value("INACTIVO"))
        .andExpect(jsonPath("$.historial[1].estado").value("ACTIVO"));
    assertThat(auditoriaDe("DOCENTE_VIGENCIA_REGISTRADA", String.valueOf(id))).hasSize(1);

    mvc.perform(
            get("/api/docentes").param("estado", "ACTIVO").param("texto", nombre).session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")]").isEmpty());
    mvc.perform(
            get("/api/docentes")
                .param("estado", "INACTIVO")
                .param("texto", nombre)
                .session(director))
        .andExpect(jsonPath("$.elementos[?(@.id == " + id + ")]").isNotEmpty());
    registrarVigencia(director, 999_999_999L, "INACTIVO", "2026-07-01")
        .andExpect(status().isNotFound());
  }

  @Test
  void no_hay_operaciones_de_modificacion_ni_borrado_y_la_base_las_rechaza() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    long id =
        leer(registrarDocente(director, docente("Docente ficticio", null)))
            .get("docente")
            .get("id")
            .asLong();
    mvc.perform(
            put("/api/docentes/" + id)
                .session(director)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/docentes/" + id).session(director).with(csrf()))
        .andExpect(status().isForbidden());

    assertThatThrownBy(
            () -> jdbc.update("UPDATE docente SET nombre_completo = 'x' WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM docente_vigencia WHERE docente_id = ?", id))
        .rootCause()
        .hasMessageContaining("solo inserción");
  }

  @Test
  void sin_sesion_se_rechaza() throws Exception {
    mvc.perform(get("/api/docentes")).andExpect(status().isUnauthorized());
    for (String ruta : List.of("/api/docentes", "/api/docentes/1/vigencias")) {
      mvc.perform(post(ruta).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
          .andExpect(status().isUnauthorized());
    }
  }

  @Test
  void la_busqueda_sugiere_por_palabras_sin_distinguir_tildes_y_filtra_por_ids() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String marca = nombreUnico("Zq").replace("-", "");
    long uno =
        leer(registrarDocente(director, docente("Ramón Ñandú " + marca, null)))
            .get("docente")
            .get("id")
            .asLong();
    long dos =
        leer(registrarDocente(director, docente("Raquel Ortíz " + marca, null)))
            .get("docente")
            .get("id")
            .asLong();

    // Sin tildes, en otro orden y con mayúsculas distintas.
    mvc.perform(
            get("/api/docentes")
                .param("estado", "ACTIVO")
                .param("texto", marca.toUpperCase() + " nandu RAMON")
                .param("tamano", "8")
                .session(director))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].id").value(uno));
    mvc.perform(get("/api/docentes").param("texto", "ortiz " + marca).session(director))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].id").value(dos));
    mvc.perform(get("/api/docentes").param("texto", marca).session(director))
        .andExpect(jsonPath("$.total").value(2));

    // Solo los docentes indicados.
    mvc.perform(
            get("/api/docentes").param("ids", String.valueOf(dos), "999999999").session(director))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.elementos[0].id").value(dos));
  }
}
