package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

/** RF-01, RF-03, CU-01: inicio y cierre de sesión de los tres perfiles internos. */
class AutenticacionTests extends PruebaIntegracionApi {

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void cadaPerfilIniciaSesionYConsultaSuSesion(Perfil perfil) throws Exception {
    String nombre = nombreUnico(perfil.name().toLowerCase());
    long id = crearUsuario(nombre, perfil);

    MvcResult resultado = intentarInicio(nombre, CONTRASENA);
    assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
    MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);

    mvc.perform(get("/api/auth/sesion").session(sesion))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nombreUsuario").value(nombre))
        .andExpect(jsonPath("$.perfil").value(perfil.name()))
        .andExpect(jsonPath("$.inactividadMaximaSegundos").value(1800))
        .andExpect(jsonPath("$.permisos").isArray());

    List<Map<String, Object>> eventos = auditoriaDe("INICIO_SESION", id);
    assertThat(eventos).hasSize(1);
    assertThat(eventos.getFirst().get("resultado")).isEqualTo("EXITO");
  }

  @Test
  void elDirectorRecibeElPermisoDeAdministrarCuentasYLosDemasNo() throws Exception {
    mvc.perform(get("/api/auth/sesion").session(sesionDe(Perfil.DIRECTOR)))
        .andExpect(jsonPath("$.permisos[?(@ == 'ADMINISTRAR_CUENTAS')]").exists());
    mvc.perform(get("/api/auth/sesion").session(sesionDe(Perfil.COORDINACION)))
        .andExpect(jsonPath("$.permisos[?(@ == 'ADMINISTRAR_CUENTAS')]").doesNotExist());
    mvc.perform(get("/api/auth/sesion").session(sesionDe(Perfil.SECRETARIA)))
        .andExpect(jsonPath("$.permisos[?(@ == 'ADMINISTRAR_CUENTAS')]").doesNotExist());
  }

  @Test
  void contrasenaIncorrectaSeRechazaYSeAuditaSinGuardarLaContrasena() throws Exception {
    String nombre = nombreUnico("secretaria");
    long id = crearUsuario(nombre, Perfil.SECRETARIA);
    String intento = "Intento-erroneo-XYZ-987";

    MvcResult resultado = intentarInicio(nombre, intento);

    assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
    assertThat(resultado.getResponse().getContentAsString())
        .contains("CREDENCIALES_INVALIDAS")
        .doesNotContain(intento);
    assertThat(resultado.getRequest().getSession(false)).isNull();
    List<Map<String, Object>> eventos = auditoriaDe("INICIO_SESION_FALLIDO", id);
    assertThat(eventos).hasSize(1);
    assertThat(eventos.getFirst().get("resultado")).isEqualTo("FALLO");
    assertThat(bitacoraCompleta()).doesNotContain(intento).doesNotContain(CONTRASENA);
  }

  @Test
  void usuarioInexistenteRecibeElMismoErrorYNoSeGuardaElTextoIntroducido() throws Exception {
    String textoIntroducido = "texto-no-registrado-" + nombreUnico("x");

    MvcResult resultado = intentarInicio(textoIntroducido, CONTRASENA);

    assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
    assertThat(resultado.getResponse().getContentAsString()).contains("CREDENCIALES_INVALIDAS");
    assertThat(bitacoraCompleta()).doesNotContain(textoIntroducido);
  }

  @Test
  void inicioDeSesionSinTokenCsrfSeRechaza() throws Exception {
    String nombre = nombreUnico("coordinacion");
    crearUsuario(nombre, Perfil.COORDINACION);

    mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("nombreUsuario", nombre, "contrasena", CONTRASENA))))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
  }

  @Test
  void elInicioDeSesionCreaUnaSesionNuevaContraFijacion() throws Exception {
    String nombre = nombreUnico("secretaria");
    crearUsuario(nombre, Perfil.SECRETARIA);
    MockHttpSession previa = new MockHttpSession();

    MvcResult resultado =
        mvc.perform(
                post("/api/auth/login")
                    .session(previa)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(cuerpo(Map.of("nombreUsuario", nombre, "contrasena", CONTRASENA))))
            .andExpect(status().isOk())
            .andReturn();

    assertThat(previa.isInvalid()).isTrue();
    assertThat(resultado.getRequest().getSession(false).getId()).isNotEqualTo(previa.getId());
  }

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void cerrarSesionInvalidaLaSesionYSeAudita(Perfil perfil) throws Exception {
    String nombre = nombreUnico(perfil.name().toLowerCase());
    long id = crearUsuario(nombre, perfil);
    MockHttpSession sesion = iniciarSesion(nombre);

    mvc.perform(post("/api/auth/logout").session(sesion).with(csrf()))
        .andExpect(status().isNoContent());

    assertThat(sesion.isInvalid()).isTrue();
    mvc.perform(get("/api/auth/sesion"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    assertThat(auditoriaDe("CIERRE_SESION", id)).hasSize(1);
  }

  @Test
  void sinSesionNoSePuedeConsultarNiCerrarSesion() throws Exception {
    mvc.perform(get("/api/auth/sesion"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    mvc.perform(post("/api/auth/logout").with(csrf())).andExpect(status().isUnauthorized());
  }

  @Test
  void cuentaDesactivadaNoPuedeIniciarSesion() throws Exception {
    String nombre = nombreUnico("coordinacion");
    long id = crearUsuario(nombre, Perfil.COORDINACION);
    jdbc.update("UPDATE usuarios SET activo = FALSE, desactivado_en = now() WHERE id = ?", id);

    MvcResult resultado = intentarInicio(nombre, CONTRASENA);

    assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
    assertThat(resultado.getResponse().getContentAsString()).contains("CREDENCIALES_INVALIDAS");
    assertThat(auditoriaDe("INICIO_SESION_FALLIDO", id).getFirst().get("detalle").toString())
        .contains("CUENTA_DESACTIVADA");
  }

  @Test
  void elNombreDeUsuarioNoDistingueMayusculas() throws Exception {
    String nombre = nombreUnico("director");
    crearUsuario(nombre, Perfil.DIRECTOR);

    assertThat(intentarInicio(nombre.toUpperCase(), CONTRASENA).getResponse().getStatus())
        .isEqualTo(200);
  }
}
