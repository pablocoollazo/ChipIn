package com.chipin.usuario;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import java.util.List;

@NullMarked
@Tag(name = "Usuarios", description = "Registro y gestión de usuarios")
@RestController
@RequestMapping("usuarios")
public class UsuarioController {
    private final UsuarioService usuarioService;

    @Autowired
    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Listar usuarios",
            description = "Resultados paginados. `sort` admite varios campos; con `-` delante, orden descendente (p. ej."
                    + " `-fechaRegistro`).")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Página de usuarios"),
                @ApiResponse(
                        responseCode = "401",
                        description = "Token ausente o inválido",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<Page<UsuarioDTO>> get(
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "sort", required = false, defaultValue = "") List<String> sort) {
        return ResponseEntity.ok(usuarioService.get(PageRequest.of(
                page,
                size,
                Sort.by(sort.stream()
                        .map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key))
                        .toList()))));
    }

    @GetMapping(path = "{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Obtener un usuario")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "Usuario encontrado",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = UsuarioDTO.class))),
                @ApiResponse(
                        responseCode = "401",
                        description = "Token ausente o inválido",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Usuario no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<UsuarioDTO> get(@PathVariable("id") Long id) throws UsuarioNoEncontradoException {
        return ResponseEntity.ok(usuarioService.get(id));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirements({})
    @Operation(
            summary = "Registrar un usuario",
            description = "Público, no requiere token. La contraseña se guarda cifrada y nunca se devuelve.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "201",
                        description = "Usuario creado",
                        headers = @Header(name = "Location", description = "URL del usuario creado")),
                @ApiResponse(
                        responseCode = "400",
                        description = "Datos inválidos",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "409",
                        description = "Email ya registrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<UsuarioDTO> create(@RequestBody @Valid UsuarioDTO usuario) throws EmailDuplicadoException {
        UsuarioDTO creado = usuarioService.create(usuario);
        return ResponseEntity.created(
                        MvcUriComponentsBuilder.fromMethodName(UsuarioController.class, "get", creado.id())
                                .build()
                                .toUri())
                .body(creado);
    }

    @PutMapping(path = "{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Reemplazar un usuario",
            description = "Sustituye todos los campos, contraseña incluida. Solo sobre tu propio usuario.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Usuario actualizado"),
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
                        description = "No es tu usuario",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Usuario no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "409",
                        description = "Email ya registrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<UsuarioDTO> update(
            @PathVariable("id") Long id, @RequestBody @Valid UsuarioDTO usuarioDTO, @UsuarioActual Long usuarioActual)
            throws UsuarioNoEncontradoException, SinPermisoException, EmailDuplicadoException {
        return ResponseEntity.ok(usuarioService.update(id, usuarioDTO, usuarioActual));
    }

    @PatchMapping(path = "{id}", consumes = "application/json-patch+json", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Modificar un usuario",
            description = "Operaciones JSON Patch (`add`, `remove`, `replace`). Solo sobre tu propio usuario.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "200", description = "Usuario actualizado"),
                @ApiResponse(
                        responseCode = "400",
                        description = "Datos o patch inválidos",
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
                        description = "No es tu usuario",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Usuario no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "409",
                        description = "Email ya registrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<UsuarioDTO> patch(
            @PathVariable("id") Long id,
            @RequestBody List<OperacionPatch> operaciones,
            @UsuarioActual Long usuarioActual)
            throws UsuarioNoEncontradoException, SinPermisoException, PatchInvalidoException, EmailDuplicadoException {
        return ResponseEntity.ok(usuarioService.patch(id, operaciones, usuarioActual));
    }

    @DeleteMapping(path = "{id}")
    @Operation(
            summary = "Borrar un usuario",
            description = "Solo tu propio usuario, y solo si no pertenece a ningún grupo.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "204", description = "Usuario borrado"),
                @ApiResponse(
                        responseCode = "401",
                        description = "Token ausente o inválido",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "403",
                        description = "No es tu usuario",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "404",
                        description = "Usuario no encontrado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "409",
                        description = "El usuario pertenece a grupos",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<Void> delete(@PathVariable("id") Long id, @UsuarioActual Long usuarioActual)
            throws UsuarioNoEncontradoException, SinPermisoException, UsuarioConGruposException,
            UsuarioConAportacionesException {
        usuarioService.delete(id, usuarioActual);
        return ResponseEntity.noContent().build();
    }
}
