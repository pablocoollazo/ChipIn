package com.chipin.pago;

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
public class PagoErrorHandler {
    @ExceptionHandler(PagoNoDisponibleException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErrorResponse handle(PagoNoDisponibleException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        problemDetail.setTitle("Pago con tarjeta no disponible");
        problemDetail.setDetail(ex.getMessage());
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "pago-no-disponible")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(FirmaWebhookNoValidaException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handle(FirmaWebhookNoValidaException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problemDetail.setTitle("Firma del webhook no válida");
        problemDetail.setDetail(ex.getMessage());
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "firma-webhook-no-valida")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }
}
