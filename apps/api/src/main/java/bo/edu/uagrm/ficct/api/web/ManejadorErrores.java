package bo.edu.uagrm.ficct.api.web;

import bo.edu.uagrm.ficct.api.cuentas.CuentaException;
import bo.edu.uagrm.ficct.api.seguridad.RespuestaError;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Traduce errores de la API a respuestas JSON con código estable. No captura {@code
 * AccessDeniedException}: la gestiona la cadena de seguridad (403 auditado).
 */
@RestControllerAdvice
public class ManejadorErrores {

  @ExceptionHandler(CuentaException.class)
  ResponseEntity<RespuestaError> cuenta(CuentaException e) {
    HttpStatus estado =
        switch (e.tipo()) {
          case DATOS_INVALIDOS -> HttpStatus.BAD_REQUEST;
          case NO_ENCONTRADA -> HttpStatus.NOT_FOUND;
          case CONFLICTO -> HttpStatus.CONFLICT;
        };
    return ResponseEntity.status(estado)
        .body(new RespuestaError(e.codigo(), e.getMessage(), e.detalles()));
  }

  @ExceptionHandler(ErrorOperacion.class)
  ResponseEntity<RespuestaError> operacion(ErrorOperacion e) {
    return ResponseEntity.status(e.estado())
        .body(new RespuestaError(e.codigo(), e.getMessage(), e.detalles()));
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  ResponseEntity<RespuestaError> cargaDemasiadoGrande(MaxUploadSizeExceededException e) {
    return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
        .body(
            new RespuestaError(
                "ARCHIVO_DEMASIADO_GRANDE", "El archivo supera el tamaño máximo permitido."));
  }

  @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
  ResponseEntity<RespuestaError> cargaInvalida(Exception e) {
    return ResponseEntity.badRequest()
        .body(new RespuestaError("ARCHIVO_REQUERIDO", "Adjunte un archivo en el campo «archivo»."));
  }

  @ExceptionHandler({
    MethodArgumentTypeMismatchException.class,
    MissingServletRequestParameterException.class
  })
  ResponseEntity<RespuestaError> parametroInvalido(Exception e) {
    return ResponseEntity.badRequest()
        .body(
            new RespuestaError("PARAMETRO_INVALIDO", "Un parámetro de la consulta no es válido."));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<RespuestaError> validacion(MethodArgumentNotValidException e) {
    List<String> detalles =
        e.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .sorted()
            .toList();
    return ResponseEntity.badRequest()
        .body(new RespuestaError("DATOS_INVALIDOS", "Revise los datos enviados.", detalles));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<RespuestaError> cuerpoIlegible(HttpMessageNotReadableException e) {
    return ResponseEntity.badRequest()
        .body(new RespuestaError("DATOS_INVALIDOS", "El cuerpo de la solicitud no es válido."));
  }
}
