package com.chipin.grupo;

import com.chipin.auth.UsuarioActual;
import com.chipin.usuario.UsuarioNoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

@NullMarked
@RestController
@RequestMapping("miembros")
@Tag(name = "Grupos", description = "Grupos creados para la recaudación de un bote.")
public class MiembroGrupoController {
    private final GrupoService grupoService;

    @Autowired
    public MiembroGrupoController(GrupoService grupoService) {
        this.grupoService = grupoService;
    }

    // Endpoint para unirse a un grupo con su código de invitación. No se usa /grupos/{id}/miembros porque quien
    // se une todavía no puede ver el grupo, así que no conoce su id
    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
            summary = "Unirse a un grupo",
            description = "Quien hace la petición se une como miembro al grupo de ese código de invitación. El grupo " +
                    "tiene que estar `ABIERTO`."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "Te has unido al grupo",
                            headers = @Header(
                                    name = "Location",
                                    description = "URL del nuevo miembro (/grupos/{id}/miembros/{usuarioId})"),
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = MiembroDTO.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Falta el código de invitación o es demasiado largo",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "401",
                            description = "Token ausente o inválido",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Código de invitación no válido",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "El grupo no está abierto, o ya eres miembro",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<MiembroDTO> join(@RequestBody @Valid UnirseGrupoDTO peticion, @UsuarioActual Long usuarioId)
            throws CodigoInvitacionNoValidoException, GrupoNoAbiertoException,
            YaEsMiembroException, UsuarioNoEncontradoException {
        MiembroDTO miembro = grupoService.join(peticion.codigoInvitacion(), usuarioId);
        return ResponseEntity
                .created(MvcUriComponentsBuilder
                .fromMethodName(GrupoController.class, "getMiembro",
                        miembro.grupoId(), miembro.usuarioId(), null).build().toUri()).body(miembro);
    }
}
