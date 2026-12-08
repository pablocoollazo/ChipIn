package com.chipin.grupo;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import java.util.List;

// Controller creado para evitar que, si nos uniésemos por /grupos/{id}/miembros, tuviésemos que buscar el id
@NullMarked
@RestController
@RequestMapping("grupos")
@Tag(name = "Grupos", description = "Grupos creados para la recaudación de un bote.")
public class GrupoController {
    private final GrupoService grupoService;

    @Autowired
    public GrupoController(GrupoService grupoService) {
        this.grupoService = grupoService;
    }

    // Endpoint para el get de /grupos/{id}. Con el id proporcionado, se pasa al service y con el metodo
    // ok creamos la respuesta con código 200 y con lo pasado por argumentos en el body
    @GetMapping(path = "{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Obtener un grupo",
            description = "Solo lo ven sus miembros, y `totalRecaudado` suma las aportaciones confirmadas.")
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Grupo encontrado.",
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = GrupoDTO.class))),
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
                            description = "Grupo no encontrado",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<GrupoDTO> get(@PathVariable("id") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        return ResponseEntity.ok(grupoService.get(grupoId, usuarioActual));
    }

    // Endpoint para la creación de un grupo
    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
            summary = "Crear un grupo",
            description = "El usuario que hace la petición queda como creador y primer miembro. El grupo " +
                    "empieza abierto con un código de invitación generado."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "Grupo creado correctamente.",
                            headers = @Header(name = "Location", description = "Ubicación del grupo creado."),
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = GrupoDTO.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Datos inválidos.",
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
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<GrupoDTO> create(@RequestBody @Valid GrupoDTO grupo, @UsuarioActual Long usuarioId)
            throws UsuarioNoEncontradoException {
        GrupoDTO grupoCreado = grupoService.create(grupo, usuarioId);
        // MvcUriComponentsBuilder usa fromMethodName para buscar en GrupoController el metodo get para crear su URL.
        // Además, rellena el 1er parámetro (el id) con el id proporcionado.
        // El null es pq usuarioActual no se usa para la URL y se necesita poner todos los parámetros
        return ResponseEntity.created(MvcUriComponentsBuilder.
                        fromMethodName(GrupoController.class, "get", grupoCreado.id(), null).build()
                        .toUri()).body(grupoCreado);
    }

    // Endpoint que nos permite ver los miembros del grupo con id {id}
    @GetMapping(path = "{id}/miembros", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Obtener los miembros de un grupo",
            description = "Consulta para obtener los miembros de un grupo, la cual solo puede hacer uno de ellos."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(responseCode = "200", description = "Miembros del grupo"),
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
                            description = "Grupo no encontrado",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<List<MiembroDTO>> getMiembros(@PathVariable("id") Long id, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        return ResponseEntity.ok(grupoService.getMiembros(id, usuarioActual));
    }

    // Endpoint que nos permite ver un miembro concreto del grupo
    @GetMapping(path = "{id}/miembros/{usuarioId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Obtener un miembro del grupo",
            description = "Solo pueden consultarlo los miembros del grupo."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Miembro encontrado",
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = MiembroDTO.class))),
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
                            description = "Grupo no encontrado, o el usuario no es miembro",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<MiembroDTO> getMiembro(@PathVariable("id") Long grupoId,
                                                 @PathVariable("usuarioId") Long usuarioId,
                                                 @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, MiembroNoEncontradoException, SinPermisoException {
        return ResponseEntity.ok(grupoService.getMiembro(grupoId, usuarioId, usuarioActual));
    }

    // Endpoint que nos permite eliminar a un miembro del grupo o salirnos del
    @DeleteMapping(path = "{id}/miembros/{usuarioId}")
    @Operation(
            summary = "Salir de un grupo o expulsar a un miembro",
            description = "Si `usuarioId` eres tú, sales del grupo; si eres el creador, expulsas a ese miembro. " +
                    "El creador no puede salir, y nadie con aportaciones en el grupo puede salir ni ser expulsado."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(responseCode = "204", description = "Miembro eliminado"),
                    @ApiResponse(
                            responseCode = "401",
                            description = "Token ausente o inválido",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "403",
                            description = "No eres miembro, o no eres ni el creador ni ese miembro",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Grupo no encontrado, o el usuario no es miembro",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "El creador no puede salir, o el miembro tiene aportaciones en el grupo",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<Void> deleteMiembro(@PathVariable("id") Long grupoId,
                                              @PathVariable("usuarioId") Long usuarioId,
                                              @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, MiembroNoEncontradoException, CreadorNoPuedeSalirException,
            SinPermisoException, MiembroConAportacionesException {
        grupoService.deleteMiembro(grupoId, usuarioId, usuarioActual);
        return ResponseEntity.noContent().build();
    }

    // Endpoint que nos permite modificar mediante PATCH un miembro
    @PatchMapping(path = "{id}/miembros/{usuarioId}", consumes = "application/json-patch+json",
                    produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Asignar o quitar la cuota de un miembro",
            description = "Solo el creador. Operaciones JSON Patch sobre `/cuotaAsignada`: `replace` con un valor " +
                    "positivo para asignarla, o `remove` para quitarla."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Cuota actualizada",
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = MiembroDTO.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Ruta no permitida o cuota inválida",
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
                            description = "No eres miembro, o no eres el creador",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Grupo no encontrado, o el usuario no es miembro",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<MiembroDTO> patchMiembro(@PathVariable("id") Long grupoId,
                                                   @PathVariable("usuarioId") Long usuarioId,
                                                   @RequestBody List<OperacionPatch> operaciones,
                                                   @UsuarioActual Long usuarioActual)
        throws GrupoNoEncontradoException, MiembroNoEncontradoException, SinPermisoException, PatchInvalidoException {
        return ResponseEntity.ok(grupoService.patchMiembro(grupoId, usuarioId, operaciones, usuarioActual));
    }

    // Endpoint que nos permite modificar mediante un PATCH a un grupo
    @PatchMapping(path = "{id}", consumes = "application/json-patch+json", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Modificar un grupo",
            description = "Solo el creador. Operaciones JSON Patch sobre `/nombre`, `/descripcion`, " +
                    "`/importeObjetivo`, `/fechaLimite`, `/personasPrevistas` y `/estado`. El estado solo avanza (`ABIERTO` → `CERRADO` → " +
                    "`COMPLETADO`), y para completarlo no puede quedar ninguna aportación pendiente ni marcada como " +
                    "pagada."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Grupo actualizado",
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = GrupoDTO.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Ruta no permitida o grupo resultante inválido",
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
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Transición de estado no válida, o quedan aportaciones sin resolver",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<GrupoDTO> patchGrupo(@PathVariable("id") Long grupoId,
                                              @RequestBody List<OperacionPatch> operaciones,
                                              @UsuarioActual Long usuarioActual)
        throws GrupoNoEncontradoException, SinPermisoException, PatchInvalidoException,
        TransicionEstadoNoValidaException, AportacionesSinResolverException {
        return ResponseEntity.ok(grupoService.patchGrupo(grupoId, operaciones, usuarioActual));
    }
}
