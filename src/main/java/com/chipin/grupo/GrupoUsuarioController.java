package com.chipin.grupo;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.usuario.UsuarioNoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@NullMarked
@RestController
@RequestMapping("usuarios/{id}/grupos")
@Tag(name = "Grupos", description = "Grupos creados para la recaudación de un bote.")
public class GrupoUsuarioController {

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
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "sort", required = false, defaultValue = "") List<String> sort)
                throws UsuarioNoEncontradoException, SinPermisoException {

        /*
         * Supongamos que el parametro sort de la query es [-fecha, nombre]
         * Primero se ejecuta sort.stream() que recorre la lista de strings
         * El .map hace que cada string se convierta en una Sort.Order:
         *   - Si empieza por - ( key.startsWith("-") ) nos quedamos con la palabra con key.substring(1)
         *     y se crea un orden desc. -fecha pasa a ser Sort.Order.desc("fecha")
         *   - Si no, hace lo mismo pero con Sort.Order.asc("nombre")
         * Con el .toList obtenemos [desc("fecha"), asc("nombre")] y Sort.by(lista) ordena por orden de aparicion
         * de los ordenes especificados en el query. El segundo se usa para desempatar
         * */
        return ResponseEntity.ok(grupoService.getGruposDeUsuario(
                usuarioId,
                usuarioActual,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(sort.stream()
                                .map(key -> key.startsWith("-") ?
                                Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key))
                                .toList())
                )
        ));
    }
}
