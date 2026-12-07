package com.chipin.grupo;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.paginacion.OrdenacionNoValidaException;
import com.chipin.paginacion.Paginacion;
import com.chipin.usuario.UsuarioNoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@NullMarked
@RestController
@RequestMapping("usuarios/{id}/grupos")
@Tag(name = "Grupos", description = "Grupos creados para la recaudación de un bote.")
public class GrupoUsuarioController {
    // Campos por los que se pueden ordenar los grupos (nombres de la clase/entidad Grupo; totalRecaudado no lo es)
    private static final Set<String> CAMPOS_ORDENABLES = Set.of("id", "nombre", "importeObjetivo", "estado",
            "fechaLimite", "fechaCreacion");

    private final GrupoService grupoService;

    @Autowired
    public GrupoUsuarioController(GrupoService grupoService) {
        this.grupoService = grupoService;
    }

    // Endpoint para recuperar los grupos de un usuario, es decir, el usuario con {id} es miembro de ellos
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Listar mis grupos",
            description = "Grupos de los que eres miembro, paginados. Solo puedes ver los tuyos. `sort` admite " +
                    "varios campos; con `-` delante, el orden es descendente (por ejemplo, `-fechaCreacion`)."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(responseCode = "200", description = "Página de grupos"),
                    @ApiResponse(
                            responseCode = "400",
                            description = "page, size o sort no válidos",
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
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<Page<GrupoDTO>> getGrupos(
            @PathVariable("id") Long usuarioId,
            @UsuarioActual Long usuarioActual,
            @RequestParam(value = "page", required = false, defaultValue = "0") @Min(0) int page,
            @RequestParam(value = "size", required = false, defaultValue = "10")
            @Min(1) @Max(Paginacion.TAMANO_MAXIMO) int size,
            @Parameter(description = "Campos: id, nombre, importeObjetivo, estado, fechaLimite y fechaCreacion. " +
                    "Con `-` delante, descendente.")
            @RequestParam(value = "sort", required = false, defaultValue = "") List<String> sort)
                throws UsuarioNoEncontradoException, SinPermisoException, OrdenacionNoValidaException {
        return ResponseEntity.ok(grupoService.getGruposDeUsuario(usuarioId, usuarioActual,
                PageRequest.of(page, size, Paginacion.ordenar(sort, CAMPOS_ORDENABLES))));
    }
}
