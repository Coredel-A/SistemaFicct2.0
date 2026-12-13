package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.uagrm.ficct.api.ocr.MotorOcr.PaginaTabla;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr.Trozo;
import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

/** RF-22, CU-22: lectura del PDF del POA antes de registrarlo. Textos y montos ficticios. */
@TestPropertySource(
    properties = {
      "ficct.ocr.habilitado=true",
      "ficct.ocr.token-servicio=token-ficticio-de-pruebas-0001"
    })
@Import(LecturaPoaTests.Motor.class)
class LecturaPoaTests extends PruebaIntegracionApi {

  @TestConfiguration
  static class Motor {
    @Bean
    @Primary
    MotorOcrSimulado motorOcrSimulado() {
      return new MotorOcrSimulado();
    }
  }

  @Autowired private MotorOcrSimulado motor;

  ResultActions leer(Perfil perfil, MockMultipartFile... archivos) throws Exception {
    var peticion = multipart("/api/poa/lectura");
    for (MockMultipartFile a : archivos) {
      peticion.file(a);
    }
    return mvc.perform(peticion.session(sesionDe(perfil)).with(csrf()));
  }

  static MockMultipartFile pdf() {
    return new MockMultipartFile("documento", "poa.pdf", "application/pdf", ArchivosDePrueba.pdf());
  }

  int gestiones() {
    return jdbc.queryForObject("SELECT count(*) FROM poa_gestion", Integer.class);
  }

  @Test
  void el_director_lee_el_documento_y_no_se_guarda_nada() throws Exception {
    motor.responderTablas(
        List.of(
            new PaginaTabla(
                false,
                List.of(new Trozo("Gestión", 0, 0, 9, 9), new Trozo("2031", 10, 0, 9, 9)),
                List.of(
                    new Trozo("Actividad", 0, 20, 100, 20),
                    new Trozo("Presupuesto", 100, 20, 100, 20),
                    new Trozo("Actividad ficticia", 0, 40, 100, 20),
                    new Trozo("1.500,00", 100, 40, 100, 20)))));
    int antes = gestiones();
    leer(Perfil.DIRECTOR, pdf())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.anio").value(2031))
        .andExpect(jsonPath("$.digital").value(false))
        .andExpect(jsonPath("$.actividades[0].descripcion").value("Actividad ficticia"))
        .andExpect(jsonPath("$.actividades[0].presupuesto").value(1500.0));
    assertThat(gestiones()).isEqualTo(antes);
    // La bitácora no guarda montos ni textos del POA (RNF-08).
    assertThat(
            jdbc.queryForList(
                "SELECT detalle::text FROM bitacora_auditoria WHERE accion = 'POA_DOCUMENTO_LEIDO'",
                String.class))
        .isNotEmpty()
        .noneMatch(d -> d.contains("ficticia") || d.contains("1500"));
  }

  @Test
  void avisa_si_no_reconoce_el_documento_o_falta() throws Exception {
    motor.responderTablas(List.of(new PaginaTabla(true, List.of(), List.of())));
    leer(Perfil.DIRECTOR, pdf())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("POA_NO_RECONOCIDO"));
    leer(Perfil.DIRECTOR)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("DOCUMENTO_REQUERIDO"));
  }

  @Test
  void los_demas_perfiles_no_leen_documentos_del_poa() throws Exception {
    for (Perfil perfil : List.of(Perfil.COORDINACION, Perfil.SECRETARIA)) {
      leer(perfil, pdf()).andExpect(status().isForbidden());
    }
  }
}
