package com.chipin.aportacion;

import com.chipin.config.ErrorController;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

@RestControllerAdvice
@NullMarked
public class AportacionErrorHandler {
    // Construye el ProblemDetail común a todos los errores de aportación
    private static ProblemDetail problema(HttpStatus status, String titulo, String detalle, String tipo) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(status);
        problemDetail.setTitle(titulo);
        problemDetail.setDetail(detalle);
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", tipo)
                .build()
                .toUri());
        return problemDetail;
    }

    @ExceptionHandler(AportacionNoEncontradaException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handle(AportacionNoEncontradaException ex) {
        return ErrorResponse.builder(ex, problema(HttpStatus.NOT_FOUND, "Aportación no encontrada",
                ex.getMessage(), "aportacion-no-encontrada")).build();
    }

    @ExceptionHandler(MetodoPagoNoSoportadoException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handle(MetodoPagoNoSoportadoException ex) {
        return ErrorResponse.builder(ex, problema(HttpStatus.BAD_REQUEST, "Método de pago no disponible",
                ex.getMessage(), "metodo-pago-no-soportado")).build();
    }

    @ExceptionHandler(ClaveIdempotenciaEnUsoException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(ClaveIdempotenciaEnUsoException ex) {
        return ErrorResponse.builder(ex, problema(HttpStatus.CONFLICT, "Clave de idempotencia en uso",
                ex.getMessage(), "clave-idempotencia-en-uso")).build();
    }

    @ExceptionHandler(GrupoCompletadoException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(GrupoCompletadoException ex) {
        return ErrorResponse.builder(ex, problema(HttpStatus.CONFLICT, "Grupo completado",
                ex.getMessage(), "grupo-completado")).build();
    }

    @ExceptionHandler(TransicionAportacionNoValidaException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(TransicionAportacionNoValidaException ex) {
        return ErrorResponse.builder(ex, problema(HttpStatus.CONFLICT, "Transición de estado inválida",
                ex.getMessage() + " Orden permitido: PENDIENTE -> MARCADA_PAGADA -> CONFIRMADA o RECHAZADA.",
                "transicion-aportacion-no-valida")).build();
    }
}