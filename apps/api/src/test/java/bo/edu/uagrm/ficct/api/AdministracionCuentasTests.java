package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.cuentas.CuentaDtos.SolicitudCrearCuenta;
import bo.edu.uagrm.ficct.api.cuentas.CuentaService;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** RF-02, RF-03, CU-02: alta y desactivación de cuentas solo por el Director. */
class AdministracionCuentasTests extends PruebaIntegracionApi {

  @Autowired CuentaService cuentaService;

  @AfterEach
  void limpiarContexto() {
    SecurityContextHolder.clearContext();
  }

  private ResultActions crearCuenta(MockHttpSession sesion, Map<String, ?> datos) throws Exception {
    return mvc.perform(
        post("/api/cuentas")
            .session(sesion)
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo(datos)));
  }

  private static Map<String, Object> datosCuenta(String nombre, Perfil perfil) {
    return Map.of(
        "nombreUsuario",
        nombre,
        "nombreCompleto",
        "Persona ficticia",
        "perfil",
        perfil.name(),
        "contrasenaInicial",
        CONTRASENA);
  }

  private long contarUsuarios() {
    return jdbc.queryForObject("SELECT count(*) FROM usuarios", Long.class);
  }

  // --- Director: casos positivos ---

  @ParameterizedTest
  @EnumSource(
      value = Perfil.class,
      names = {"COORDINACION", "SECRETARIA"})
  void elDirectorCreaCuentasQuePuedenIniciarSesion(Perfil perfil) throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String nombre = nombreUnico("nueva");

    MvcResult resultado =
        crearCuenta(director, datosCuenta(nombre, perfil))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.nombreUsuario").value(nombre))
            .andExpect(jsonPath("$.perfil").value(perfil.name()))
            .andExpect(jsonPath("$.activo").value(true))
            .andExpect(jsonPath("$.hashContrasena").doesNotExist())
            .andReturn();

    long id = json.readTree(resultado.getResponse().getContentAsString()).get("id").asLong();
    assertThat(auditoriaDe("CUENTA_CREADA", id)).hasSize(1);
    assertThat(bitacoraCompleta()).doesNotContain(CONTRASENA);
    String hash =
        jdbc.queryForObject("SELECT hash_contrasena FROM usuarios WHERE id = ?", String.class, id);
    assertThat(hash).startsWith("{bcrypt}").doesNotContain(CONTRASENA);
    assertThat(intentarInicio(nombre, CONTRASENA).getResponse().getStatus()).isEqualTo(200);
  }

  @Test
  void elDirectorListaCuentasSinExponerHashes() throws Exception {
    mvc.perform(get("/api/cuentas").session(sesionDe(Perfil.DIRECTOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.elementos").isArray())
        .andExpect(jsonPath("$.pagina").value(0))
        .andExpect(jsonPath("$.tamano").value(20))
        .andExpect(jsonPath("$.elementos[0].hashContrasena").doesNotExist());
  }

  @Test
  void elDirectorDesactivaUnaCuentaYSuSesionActivaTermina() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    String nombre = nombreUnico("secretaria");
    long id = crearUsuario(nombre, Perfil.SECRETARIA);
    MockHttpSession sesionAfectada = iniciarSesion(nombre);

    mvc.perform(post("/api/cuentas/{id}/desactivacion", id).session(director).with(csrf()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.activo").value(false));

    mvc.perform(get("/api/auth/sesion").session(sesionAfectada))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.codigo").value("SESION_EXPIRADA"));
    assertThat(intentarInicio(nombre, CONTRASENA).getResponse().getStatus()).isEqualTo(401);
    assertThat(auditoriaDe("CUENTA_DESACTIVADA", id)).hasSize(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM usuarios WHERE id = ?", Long.class, id))
        .as("la cuenta se conserva")
        .isEqualTo(1);
  }

  // --- Director: límites ---

  @Test
  void elDirectorNoPuedeCrearOtraCuentaDirector() throws Exception {
    crearCuenta(sesionDe(Perfil.DIRECTOR), datosCuenta(nombreUnico("otro"), Perfil.DIRECTOR))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("PERFIL_NO_ASIGNABLE"));
  }

  @Test
  void elDirectorNoPuedeDesactivarSuPropiaCuenta() throws Exception {
    String nombre = nombreUnico("director");
    long id = crearUsuario(nombre, Perfil.DIRECTOR);

    mvc.perform(
            post("/api/cuentas/{id}/desactivacion", id).session(iniciarSesion(nombre)).with(csrf()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("AUTODESACTIVACION"));
  }

  @Test
  void contrasenaInicialDebilYNombreDuplicadoSeRechazan() throws Exception {
    MockHttpSession director = sesionDe(Perfil.DIRECTOR);
    Map<String, Object> debil =
        Map.of(
            "nombreUsuario", nombreUnico("debil"),
            "nombreCompleto", "Persona ficticia",
            "perfil", "SECRETARIA",
            "contrasenaInicial", "corta");
    crearCuenta(director, debil)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("CONTRASENA_NO_VALIDA"))
        .andExpect(jsonPath("$.detalles").isNotEmpty());

    String existente = nombreUnico("existente");
    crearUsuario(existente, Perfil.SECRETARIA);
    crearCuenta(director, datosCuenta(existente, Perfil.SECRETARIA))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("NOMBRE_USUARIO_EN_USO"));
  }

  @Test
  void noExisteOperacionDeBorradoDeCuentas() throws Exception {
    long id = crearUsuario(nombreUnico("coordinacion"), Perfil.COORDINACION);

    mvc.perform(delete("/api/cuentas/{id}", id).session(sesionDe(Perfil.DIRECTOR)).with(csrf()))
        .andExpect(status().is4xxClientError());
    assertThatThrownBy(() -> jdbc.update("DELETE FROM usuarios WHERE id = ?", id))
        .rootCause()
        .hasMessageContaining("no se eliminan");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM usuarios WHERE id = ?", Long.class, id))
        .isEqualTo(1);
  }

  // --- Coordinación y Secretaría: casos negativos ---

  @ParameterizedTest
  @EnumSource(
      value = Perfil.class,
      names = {"COORDINACION", "SECRETARIA"})
  void otrosPerfilesNoAdministranCuentasYElIntentoSeAudita(Perfil perfil) throws Exception {
    String nombre = nombreUnico(perfil.name().toLowerCase());
    long actorId = crearUsuario(nombre, perfil);
    MockHttpSession sesion = iniciarSesion(nombre);
    long objetivo = crearUsuario(nombreUnico("objetivo"), Perfil.SECRETARIA);
    long antes = contarUsuarios();

    mvc.perform(get("/api/cuentas").session(sesion))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    crearCuenta(sesion, datosCuenta(nombreUnico("intruso"), Perfil.SECRETARIA))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/cuentas/{id}/desactivacion", objetivo).session(sesion).with(csrf()))
        .andExpect(status().isForbidden());

    assertThat(contarUsuarios()).isEqualTo(antes);
    assertThat(
            jdbc.queryForObject(
                "SELECT activo FROM usuarios WHERE id = ?", Boolean.class, objetivo))
        .isTrue();
    List<Map<String, Object>> denegados = auditoriaDe("ACCESO_DENEGADO", actorId);
    assertThat(denegados).hasSize(3);
    assertThat(denegados).allSatisfy(e -> assertThat(e.get("resultado")).isEqualTo("DENEGADO"));
  }

  @Test
  void sinSesionNoSeAdministranCuentas() throws Exception {
    mvc.perform(get("/api/cuentas"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    mvc.perform(
            post("/api/cuentas")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(datosCuenta(nombreUnico("anonima"), Perfil.SECRETARIA))))
        .andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void rutasNoDeclaradasSeDeniegan(Perfil perfil) throws Exception {
    mvc.perform(get("/api/no-declarada").session(sesionDe(perfil)))
        .andExpect(status().isForbidden());
  }

  @ParameterizedTest
  @EnumSource(
      value = Perfil.class,
      names = {"COORDINACION", "SECRETARIA"})
  void elServicioTambienRechazaPerfilesSinPermiso(Perfil perfil) {
    UsuarioAutenticado usuario =
        new UsuarioAutenticado(999_999L, "ficticio", "Ficticio", perfil, true, null);
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                usuario, null, usuario.getAuthorities()));

    assertThatThrownBy(() ->
            cuentaService.crear(
                new SolicitudCrearCuenta(
                    nombreUnico("directo"), "Ficticio", Perfil.SECRETARIA, CONTRASENA),
                usuario,
                "127.0.0.1"))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> cuentaService.listar(0, 20)).isInstanceOf(AccessDeniedException.class);
  }
}
