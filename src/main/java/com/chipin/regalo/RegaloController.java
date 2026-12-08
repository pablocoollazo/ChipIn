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

import java.util.List;

@Tag(name = "Regalo", description = "Regalo del grupo e historial de precios")
@NullMarked
@RestController
@RequestMapping("grupos/{grupoId}/regalo")
public class RegaloController {
    private final RegaloService regaloService;

    @Autowired
    public RegaloController(RegaloService regaloService) {
        this.regaloService = regaloService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Obtener el regalo",
            description = "Solo miembros del grupo.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Regalo encontrado"),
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
    public ResponseEntity<RegaloDTO> get(@PathVariable("grupoId") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        return ResponseEntity.ok(regaloService.get(grupoId, usuarioActual));
    }

    @GetMapping(path = "historial-precios", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Listar el historial de precios",
            description = "Del más antiguo al más reciente. Solo miembros del grupo.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Historial de precios"),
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
    public ResponseEntity<List<HistorialPrecioDTO>> getHistorialPrecios(
            @PathVariable("grupoId") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        return ResponseEntity.ok(regaloService.getHistorialPrecios(grupoId, usuarioActual));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Crear o reemplazar el regalo",
            description = "Lo crea si el grupo no tenía (`201`) o lo sustituye entero (`200`): los campos no enviados"
                    + " quedan vacíos y `moneda` vuelve a `EUR`. Excepción, `precioActual`: si no se envía y el enlace"
                    + " es nuevo, se consulta en la tienda (y también el nombre y la imagen, si no se envían); si el"
                    + " enlace es el mismo, se conserva el precio. Solo el creador del grupo.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Regalo reemplazado"),
                @ApiResponse(
                        responseCode = "201",
                        description = "Regalo creado",
                        headers = @Header(name = "Location", description = "URL del regalo")),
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
                        description = "No eres el creador del grupo",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Grupo no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<RegaloDTO> put(
            @PathVariable("grupoId") Long grupoId,
            @RequestBody @Valid RegaloDTO regalo,
            @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        RegaloService.ResultadoGuardar resultado = regaloService.guardar(grupoId, regalo, usuarioActual);
        if (resultado.creado()) {
            return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                            .build()
                            .toUri())
                    .body(resultado.regalo());
        }
        return ResponseEntity.ok(resultado.regalo());
    }

    @DeleteMapping
    @Operation(
            summary = "Borrar el regalo",
            description = "Borra también su historial y sus alertas. Solo el creador del grupo.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "204", description = "Regalo borrado"),
                @ApiResponse(
                        responseCode = "401",
                        description = "Token ausente o inválido",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "403",
                        description = "No eres el creador del grupo",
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
    public ResponseEntity<Void> delete(@PathVariable("grupoId") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        regaloService.delete(grupoId, usuarioActual);
        return ResponseEntity.noContent().build();
    }
}
