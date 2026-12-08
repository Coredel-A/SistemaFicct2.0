package bo.edu.uagrm.ficct.api.web;

import bo.edu.uagrm.ficct.api.cuentas.CuentaException;
import bo.edu.uagrm.ficct.api.seguridad.RespuestaError;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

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
