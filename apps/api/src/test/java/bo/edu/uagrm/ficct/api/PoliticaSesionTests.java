package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.MockHttpSession;

/** DEC-T-004: 30 minutos de inactividad y 8 horas como máximo (valores iniciales revisables). */
class PoliticaSesionTests extends PruebaIntegracionApi {

  @Test
  void laSesionDelServidorSeConfiguraConTreintaMinutosDeInactividad() throws Exception {
    MockHttpSession sesion = sesionDe(Perfil.SECRETARIA);

    assertThat(sesion.getMaxInactiveInterval()).isEqualTo(30 * 60);
  }

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void laActividadAntesDeTreintaMinutosMantieneLaSesion(Perfil perfil) throws Exception {
    MockHttpSession sesion = sesionDe(perfil);

    for (int i = 0; i < 3; i++) {
      reloj.avanzar(Duration.ofMinutes(29));
      mvc.perform(get("/api/auth/sesion").session(sesion)).andExpect(status().isOk());
    }
  }

  @ParameterizedTest
  @EnumSource(Perfil.class)
  void treintaMinutosSinActividadCierranLaSesion(Perfil perfil) throws Exception {
    String nombre = nombreUnico(perfil.name().toLowerCase());
    long id = crearUsuario(nombre, perfil);
    MockHttpSession sesion = iniciarSesion(nombre);

    reloj.avanzar(Duration.ofMinutes(30));

    mvc.perform(get("/api/auth/sesion").session(sesion))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.codigo").value("SESION_EXPIRADA"));
    assertThat(sesion.isInvalid()).isTrue();
    assertThat(auditoriaDe("SESION_FINALIZADA", id).getFirst().get("detalle").toString())
        .contains("INACTIVIDAD");
  }

  @Test
  void laSesionTerminaALasOchoHorasAunqueHayaActividad() throws Exception {
    String nombre = nombreUnico("coordinacion");
    long id = crearUsuario(nombre, Perfil.COORDINACION);
    MockHttpSession sesion = iniciarSesion(nombre);

    // Actividad cada 20 minutos durante 7 h 40 min: la sesión sigue vigente.
    for (int i = 0; i < 23; i++) {
      reloj.avanzar(Duration.ofMinutes(20));
      mvc.perform(get("/api/auth/sesion").session(sesion)).andExpect(status().isOk());
    }
    reloj.avanzar(Duration.ofMinutes(20)); // 8 h exactas desde el inicio.

    mvc.perform(get("/api/auth/sesion").session(sesion))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.codigo").value("SESION_EXPIRADA"));
    assertThat(auditoriaDe("SESION_FINALIZADA", id).getFirst().get("detalle").toString())
        .contains("DURACION_MAXIMA");
  }

  @Test
  void unaSesionVencidaNoImpideVolverAIniciarSesion() throws Exception {
    String nombre = nombreUnico("director");
    crearUsuario(nombre, Perfil.DIRECTOR);
    MockHttpSession vencida = iniciarSesion(nombre);
    reloj.avanzar(Duration.ofHours(1));

    MockHttpSession nueva = iniciarSesion(nombre);

    mvc.perform(get("/api/auth/sesion").session(nueva)).andExpect(status().isOk());
    mvc.perform(get("/api/auth/sesion").session(vencida)).andExpect(status().isUnauthorized());
  }
}
