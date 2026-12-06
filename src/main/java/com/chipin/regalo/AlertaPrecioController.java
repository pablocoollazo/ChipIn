package com.chipin.regalo;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.grupo.GrupoNoEncontradoException;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@Tag(
        name = "Alertas de precio",
        description = "Avisos de bajada de precio del regalo; cada usuario gestiona las suyas")
@NullMarked
@RestController
@RequestMapping("grupos/{grupoId}/regalo/alertas-precio")
public class AlertaPrecioController {
    private final AlertaPrecioService alertaPrecioService;

    @Autowired
    public AlertaPrecioController(AlertaPrecioService alertaPrecioService) {
        this.alertaPrecioService = alertaPrecioService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Listar mis alertas",
            description = "Devuelve solo tus alertas. Solo miembros del grupo.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Tus alertas"),
                @ApiResponse(
                        responseCode = "401",
                        description = "Token ausente o inválido",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "403",
                        description = "No eres miembro del grupo",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Grupo o regalo no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<List<AlertaPrecioDTO>> listar(
            @PathVariable("grupoId") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        return ResponseEntity.ok(alertaPrecioService.listar(grupoId, usuarioActual));
    }

    @GetMapping(path = "{alertaId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Obtener una alerta",
            description = "Solo tus propias alertas.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Alerta encontrada"),
                @ApiResponse(
                        responseCode = "401",
                        description = "Token ausente o inválido",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "403",
                        description = "No eres miembro o la alerta no es tuya",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Grupo, regalo o alerta no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<AlertaPrecioDTO> get(
            @PathVariable("grupoId") Long grupoId,
            @PathVariable("alertaId") Long alertaId,
            @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioNoEncontradaException {
        return ResponseEntity.ok(alertaPrecioService.get(grupoId, alertaId, usuarioActual));
    }

    @PutMapping(
            path = "{alertaId}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Reemplazar una alerta",
            description = "Sustituye el umbral y `activa`, y la rearma para que pueda volver a dispararse. Solo tus"
                    + " propias alertas.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Alerta actualizada"),
                @ApiResponse(
                        responseCode = "400",
                        description = "Datos inválidos",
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
                        responseCode = "403",
                        description = "No eres miembro o la alerta no es tuya",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Grupo, regalo o alerta no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<AlertaPrecioDTO> put(
            @PathVariable("grupoId") Long grupoId,
            @PathVariable("alertaId") Long alertaId,
            @RequestBody @Valid AlertaPrecioDTO alerta,
            @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioNoEncontradaException {
        return ResponseEntity.ok(alertaPrecioService.put(grupoId, alertaId, alerta, usuarioActual));
    }

    @DeleteMapping(path = "{alertaId}")
    @Operation(
            summary = "Borrar una alerta",
            description = "Solo tus propias alertas.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "204", description = "Alerta borrada"),
                @ApiResponse(
                        responseCode = "401",
                        description = "Token ausente o inválido",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "403",
                        description = "No eres miembro o la alerta no es tuya",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Grupo, regalo o alerta no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<Void> delete(
            @PathVariable("grupoId") Long grupoId,
            @PathVariable("alertaId") Long alertaId,
            @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioNoEncontradaException {
        alertaPrecioService.delete(grupoId, alertaId, usuarioActual);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Crear una alerta",
            description = "Una por usuario y regalo. `activa` es opcional (por defecto `true`). Solo miembros del grupo.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "201",
                        description = "Alerta creada",
                        headers = @Header(name = "Location", description = "URL de la alerta creada")),
                @ApiResponse(
                        responseCode = "400",
                        description = "Datos inválidos",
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
                        responseCode = "403",
                        description = "No eres miembro del grupo",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Grupo o regalo no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "409",
                        description = "Ya tienes una alerta para este regalo",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<AlertaPrecioDTO> crear(
            @PathVariable("grupoId") Long grupoId,
            @RequestBody @Valid AlertaPrecioDTO alerta,
            @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioDuplicadaException {
        AlertaPrecioDTO creada = alertaPrecioService.crear(grupoId, alerta, usuarioActual);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{alertaId}")
                .buildAndExpand(creada.id())
                .toUri();
        return ResponseEntity.created(location).body(creada);
    }
}
