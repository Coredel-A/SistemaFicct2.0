package bo.edu.uagrm.ficct.api.memoria;

import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Documento;
import bo.edu.uagrm.ficct.api.planificacion.PlanificacionDtos.Persona;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Contratos HTTP de la memoria institucional (Incremento 5, MOD-12; RF-23, CU-23; Validación del
 * Incremento 5). El estudiante se identifica por nombre y registro: no hay registro central.
 */
public final class MemoriaDtos {

  private MemoriaDtos() {}

  /** Cambio de estado de un trabajo o una pasantía, del más reciente al más antiguo. */
  public record CambioEstado(
      String estado,
      String observacion,
      Documento documento,
      Instant registradoEn,
      Persona registradoPor) {}

  // ---------- titulados ----------

  public record NuevoTitulado(
      @NotBlank @Size(max = 200) String estudianteNombre,
      @NotBlank @Size(max = 20) String estudianteRegistro,
      @NotBlank @Size(max = 100) String modalidad,
      @NotNull LocalDate fechaDefensa,
      @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
          BigDecimal notaFinal,
      @Size(max = 1000) String observacion) {}

  public record NuevoNumeroTitulo(@NotBlank @Size(max = 60) String numero) {}

  public record Titulado(
      long id,
      String estudianteNombre,
      String estudianteRegistro,
      String modalidad,
      LocalDate fechaDefensa,
      BigDecimal notaFinal,
      String numeroTitulo,
      String observacion,
      Documento acta,
      Instant registradoEn,
      Persona registradoPor) {}

  public record CantidadTitulados(int anio, String modalidad, long cantidad) {}

  public record ResumenTitulados(int desde, int hasta, List<CantidadTitulados> filas) {}

  // ---------- trabajos de grado e investigaciones ----------

  public enum TipoTrabajo {
    TESIS,
    PROYECTO_GRADO,
    INVESTIGACION_DOCENTE
  }

  public enum EstadoTrabajo {
    EN_CURSO,
    CONCLUIDO,
    CANCELADO
  }

  public record NuevoTrabajo(
      @NotBlank @Size(max = 300) String titulo,
      @NotNull TipoTrabajo tipo,
      @Size(max = 200) String estudianteNombre,
      @Size(max = 20) String estudianteRegistro,
      @NotNull Long docenteTutorId,
      @NotBlank @Size(max = 200) String lineaInvestigacion,
      @NotNull LocalDate fechaRegistro) {}

  public record NuevoEstadoTrabajo(
      @NotNull EstadoTrabajo estado, @Size(max = 1000) String observacion) {}

  public record Trabajo(
      long id,
      String titulo,
      TipoTrabajo tipo,
      String estudianteNombre,
      String estudianteRegistro,
      Persona tutor,
      String lineaInvestigacion,
      LocalDate fechaRegistro,
      EstadoTrabajo estado,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetalleTrabajo(Trabajo trabajo, List<CambioEstado> historial) {}

  // ---------- pasantías y trabajo dirigido ----------

  public enum TipoPasantia {
    PASANTIA,
    TRABAJO_DIRIGIDO
  }

  /**
   * Carta del estudiante → carta del Director a la empresa → respuesta → visto bueno (entrevista
   * con la Dirección; Validación del Incremento 5, ajuste 5).
   */
  public enum EstadoPasantia {
    SOLICITADA,
    CARTA_ENVIADA,
    ACEPTADA_POR_EMPRESA,
    RECHAZADA_POR_EMPRESA,
    CON_VISTO_BUENO;

    boolean puedePasarA(EstadoPasantia otro) {
      return switch (this) {
        case SOLICITADA -> otro == CARTA_ENVIADA;
        case CARTA_ENVIADA -> otro == ACEPTADA_POR_EMPRESA || otro == RECHAZADA_POR_EMPRESA;
        case ACEPTADA_POR_EMPRESA -> otro == CON_VISTO_BUENO;
        default -> false;
      };
    }
  }

  public record NuevaPasantia(
      @NotNull TipoPasantia tipo,
      @NotBlank @Size(max = 200) String estudianteNombre,
      @NotBlank @Size(max = 20) String estudianteRegistro,
      @NotBlank @Size(max = 200) String empresaDestino,
      @NotNull LocalDate fechaSolicitud) {}

  public record NuevoEstadoPasantia(
      @NotNull EstadoPasantia estado, @Size(max = 1000) String observacion) {}

  public record Pasantia(
      long id,
      TipoPasantia tipo,
      String estudianteNombre,
      String estudianteRegistro,
      String empresaDestino,
      LocalDate fechaSolicitud,
      EstadoPasantia estado,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetallePasantia(Pasantia pasantia, Documento carta, List<CambioEstado> historial) {}

  // ---------- eventos ----------

  public record NuevoEvento(
      @NotBlank @Size(max = 200) String nombre,
      @NotBlank @Size(max = 60) String tipo,
      @NotNull LocalDate fechaInicio,
      @NotNull LocalDate fechaFin,
      @NotBlank @Size(max = 300) String lugarOEnlace,
      @NotBlank @Size(max = 200) String expositor,
      @Positive Integer participantesEstimados) {}

  /** Datos mínimos del asistente (minimización): el celular y el registro son opcionales. */
  public record NuevoParticipante(
      @NotBlank @Size(max = 200) String nombreCompleto,
      @Size(max = 20) String registroUniversitario,
      @NotBlank @Email @Size(max = 200) String correo,
      @Size(max = 30) String celular) {}

  public enum TipoDocumentoEvento {
    LISTA_ASISTENCIA,
    CERTIFICADO
  }

  public record NuevoDocumentoEvento(@NotNull TipoDocumentoEvento tipo, Long participanteId) {}

  public record Evento(
      long id,
      String nombre,
      String tipo,
      LocalDate fechaInicio,
      LocalDate fechaFin,
      String lugarOEnlace,
      String expositor,
      Integer participantesEstimados,
      long asistentes,
      Instant registradoEn,
      Persona registradoPor) {}

  public record Participante(
      long id,
      String nombreCompleto,
      String registroUniversitario,
      String correo,
      String celular,
      long certificados,
      Instant registradoEn) {}

  public record DocumentoEvento(
      long id,
      TipoDocumentoEvento tipo,
      Long participanteId,
      String participanteNombre,
      Documento documento,
      Instant registradoEn,
      Persona registradoPor) {}

  public record DetalleEvento(Evento evento, List<DocumentoEvento> documentos, String aviso) {}

  public record EventosDelMes(int mes, long eventos) {}

  /** Eventos por mes de un año frente a la meta de referencia (configurable). */
  public record MetaEventos(int anio, int meta, List<EventosDelMes> meses) {}
}
