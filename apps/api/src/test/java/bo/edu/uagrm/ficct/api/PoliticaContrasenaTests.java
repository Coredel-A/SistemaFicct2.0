package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.uagrm.ficct.api.cuentas.PoliticaContrasena;
import org.junit.jupiter.api.Test;

class PoliticaContrasenaTests {

  private final PoliticaContrasena politica = new PoliticaContrasena(12, 4);

  @Test
  void aceptaUnaContrasenaSuficiente() {
    assertThat(politica.incumplimientos("Frase-larga-ficticia-1", "ana")).isEmpty();
  }

  @Test
  void rechazaContrasenasCortasVaciasLargasOConElUsuario() {
    assertThat(politica.incumplimientos("corta", "ana")).hasSize(1);
    assertThat(politica.incumplimientos("   ", "ana")).hasSize(1);
    assertThat(politica.incumplimientos("x".repeat(73), "ana")).isNotEmpty();
    assertThat(politica.incumplimientos("mi-usuario-JPEREZ-2026", "jperez")).hasSize(1);
  }

  @Test
  void noPermiteConfigurarUnMinimoInseguro() {
    assertThatThrownBy(() -> new PoliticaContrasena(6, 12))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
