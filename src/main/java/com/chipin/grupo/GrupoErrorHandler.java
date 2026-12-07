package com.chipin.grupo;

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
public class GrupoErrorHandler {
    @ExceptionHandler(GrupoNoEncontradoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handle(GrupoNoEncontradoException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problemDetail.setTitle("Grupo no encontrado");
        problemDetail.setDetail("No existe ningún grupo con id " + ex.getGrupoId());
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "grupo-no-encontrado")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(CodigoInvitacionNoValidoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handle(CodigoInvitacionNoValidoException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problemDetail.setTitle("Código de invitación inválido");
        problemDetail.setDetail("El código de invitación " + ex.getCodigoInvitacion() + " no es válido.");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "codigo-invitacion-invalido")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(GrupoNoAbiertoException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(GrupoNoAbiertoException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problemDetail.setTitle("Grupo no abierto");
        problemDetail.setDetail("El grupo de id " + ex.getGrupoId() + " no está abierto.");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "grupo-no-abierto")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(YaEsMiembroException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(YaEsMiembroException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problemDetail.setTitle("Usuario ya miembro");
        problemDetail.setDetail(
                "El usuario de id " + ex.getUsuarioId() + " ya es miembro del grupo " + ex.getGrupoId() + ".");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "ya-es-miembro")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(MiembroNoEncontradoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handle(MiembroNoEncontradoException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problemDetail.setTitle("Miembro no encontrado");
        problemDetail.setDetail("El usuario de id " + ex.getUsuarioId() + " no es miembro del grupo " + ex.getGrupoId() + ".");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "miembro-no-encontrado")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(CreadorNoPuedeSalirException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(CreadorNoPuedeSalirException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problemDetail.setTitle("El creador no puede salir o ser expulsado");
        problemDetail.setDetail("El creador no puede salir o ser expulsado del grupo " + ex.getGrupoId() + ".");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "creador-no-salir-expulsado")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(TransicionEstadoNoValidaException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(TransicionEstadoNoValidaException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problemDetail.setTitle("Transición de estado inválida");
        problemDetail.setDetail("El grupo con id " + ex.getGrupoId() +
                " no puede realizar la transición del estado " + ex.getEstadoActual() + " a " + ex.getEstadoNuevo()
                + ". Orden permitido: ABIERTO -> CERRADO -> COMPLETADO.");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "transicion-estado-no-valida")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(AportacionesSinResolverException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(AportacionesSinResolverException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problemDetail.setTitle("Aportaciones sin resolver");
        problemDetail.setDetail("El grupo " + ex.getGrupoId() + " tiene aportaciones pendientes o marcadas como "
                + "pagadas. Confírmalas o recházalas antes de completarlo.");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "aportaciones-sin-resolver")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }

    @ExceptionHandler(MiembroConAportacionesException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handle(MiembroConAportacionesException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problemDetail.setTitle("El miembro tiene aportaciones");
        problemDetail.setDetail("El usuario " + ex.getUsuarioId() + " tiene aportaciones en el grupo "
                + ex.getGrupoId() + ", así que no puede salir ni ser expulsado.");
        problemDetail.setType(MvcUriComponentsBuilder.fromController(ErrorController.class)
                .pathSegment("error", "miembro-con-aportaciones")
                .build()
                .toUri());
        return ErrorResponse.builder(ex, problemDetail).build();
    }
}
