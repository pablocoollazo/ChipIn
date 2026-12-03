package com.chipin.regalo;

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
public class RegaloErrorHandler {

    @ExceptionHandler(RegaloNoEncontradoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handle(RegaloNoEncontradoException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problemDetail.setTitle("Regalo no encontrado");
        problemDetail.setDetail("El grupo con id " + ex.getGrupoId() + " no tiene regalo");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "regalo-no-encontrado")
                .build()
                .toUri());

        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(AlertaPrecioNoEncontradaException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handle(AlertaPrecioNoEncontradaException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problemDetail.setTitle("Alerta de precio no encontrada");
        problemDetail.setDetail("No existe la alerta de precio con id " + ex.getAlertaId() + " en este regalo");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "alerta-precio-no-encontrada")
                .build()
                .toUri());

        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(AlertaPrecioDuplicadaException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(AlertaPrecioDuplicadaException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problemDetail.setTitle("Alerta de precio duplicada");
        problemDetail.setDetail("Ya tienes una alerta de precio en el regalo del grupo " + ex.getGrupoId()
                + "; para cambiarla, usa PUT sobre la alerta existente");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "alerta-precio-duplicada")
                .build()
                .toUri());

        return ErrorResponse.builder(ex, problemDetail).build();
    }
}
