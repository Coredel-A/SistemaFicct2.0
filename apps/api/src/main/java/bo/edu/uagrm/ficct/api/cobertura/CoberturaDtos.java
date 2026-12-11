package bo.edu.uagrm.ficct.api.cobertura;

import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contratos HTTP de la cobertura docente (Incremento 4, MOD-09; DEC-F-018 provisional). */
public final class CoberturaDtos {

  private CoberturaDtos() {}

  public enum TipoCobertura {
    INTERINATO,
    SUPLENCIA,
    ANIO_SABATICO
  }

  public enum EstadoCobertura {
    POR_CUBRIR,
    PROPUESTO,
    DESIGNADO,
    FINALIZADO;

    /** De propuesto se puede volver a por cubrir, si la propuesta no prospera. */
    public boolean puedePasarA(EstadoCobertura destino) {
      return switch (this) {
        case POR_CUBRIR -> destino == PROPUESTO || destino == FINALIZADO;
        case PROPUESTO -> destino == DESIGNADO || destino == POR_CUBRIR || destino == FINALIZADO;
        case DESIGNADO -> destino == FINALIZADO;
        case FINALIZADO -> false;
      };
    }
  }

  /** El grupo es el de una oferta registrada, que no se modifica. */
  public record NuevaCobertura(
      @NotNull TipoCobertura tipo,
      @NotNull Long grupoId,
      Long docenteAusenteId,
      @NotNull LocalDate desde,
      LocalDate hasta,
      @Size(max = 1000) String nota) {}

  public record NuevoEstado(
      @NotNull EstadoCobertura estado, Long reemplazoId, @Size(max = 1000) String observacion) {}

  public record GrupoCubierto(
      long id,
      long ofertaId,
      String carreraCodigo,
      String periodo,
      int ofertaNumero,
      String materiaSigla,
      String materiaNombre,
      String codigo) {}

  /** Advertencias consultivas. */
  public enum TipoAdvertencia {
    SIN_REEMPLAZO,
    POR_TERMINAR,
    TERMINO_VENCIDO,
    CHOQUE_HORARIO
  }

  public record Advertencia(TipoAdvertencia tipo, String mensaje) {}

  public record Cobertura(
      long id,
      TipoCobertura tipo,
      EstadoCobertura estado,
      GrupoCubierto grupo,
      Persona docenteAusente,
      Persona reemplazo,
      LocalDate desde,
      LocalDate hasta,
      String nota,
      Instant registradoEn,
      Persona registradoPor,
      List<Advertencia> advertencias) {

    Cobertura con(List<Advertencia> nuevas) {
      return new Cobertura(
          id,
          tipo,
          estado,
          grupo,
          docenteAusente,
          reemplazo,
          desde,
          hasta,
          nota,
          registradoEn,
          registradoPor,
          nuevas);
    }
  }

  public record CambioEstado(
      EstadoCobertura estado,
      Persona reemplazo,
      String observacion,
      Documento documento,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetalleCobertura(Cobertura cobertura, List<CambioEstado> cambios, String aviso) {}
}
