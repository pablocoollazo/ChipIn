package com.chipin.aportacion;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.grupo.GrupoNoAbiertoException;
import com.chipin.grupo.GrupoNoEncontradoException;
import com.chipin.pago.PagoNoDisponibleException;
import com.chipin.paginacion.OrdenacionNoValidaException;
import com.chipin.paginacion.Paginacion;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import com.chipin.usuario.UsuarioNoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import java.util.List;
import java.util.Set;

@NullMarked
@RestController
@RequestMapping("grupos/{id}/aportaciones")
@Tag(name = "Aportaciones", description = "Aportaciones de los miembros al bote de un grupo.")
public class AportacionController {
    // Campos por los que se puede ordenar el listado (nombres de la clase/entidad Aportacion)
    private static final Set<String> CAMPOS_ORDENABLES = Set.of("id", "importe", "metodo", "estado",
            "fechaCreacion", "fechaMarcadoPagado", "fechaConfirmacion");

    private final AportacionService aportacionService;

    @Autowired
    public AportacionController(AportacionService aportacionService) {
        this.aportacionService = aportacionService;
    }

    // Crear una aportación. 201 + Location si es nueva; 200 si es un reintento con la misma Idempotency-Key
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Crear una aportación",
            description = "Quien hace la petición aporta al grupo, que tiene que estar `ABIERTO`. La aportación " +
                    "empieza `PENDIENTE`. Con `AUTOMATICO` (tarjeta) se crea además un pago en Stripe y la " +
                    "respuesta trae `urlPago`, a la que hay que redirigir; al pagar pasa sola a `CONFIRMADA`, y " +
                    "si caduca sin pagar (30 minutos), a `RECHAZADA`. Si se repite la misma `Idempotency-Key`, " +
                    "devuelve la aportación que ya existía en vez de crear otra (con su `urlPago` si aún no se ha " +
                    "pagado)."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "Aportación creada",
                            headers = @Header(name = "Location", description = "URL de la aportación creada"),
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = AportacionDTO.class))),
                    @ApiResponse(
                            responseCode = "200",
                            description = "Reintento con la misma clave: la aportación ya existía",
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = AportacionDTO.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Datos inválidos o falta la Idempotency-Key",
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
                            description = "Grupo no encontrado",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Clave usada por otro usuario o en otro grupo, o grupo no abierto",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "503",
                            description = "Pago con tarjeta no disponible: Stripe no está configurado o no responde",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<AportacionDTO> create(@PathVariable("id") Long grupoId,
                                                @Parameter(description = "Clave única para cada aportación " +
                                                        "(máx. 64). Si se reintenta la petición con la misma " +
                                                        "clave, no se crea otra aportación.",
                                                        example = "3f1c9a2e-7b4d-4e8a-9c1f-2a5b6d7e8f90")
                                                @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64)
                                                String claveIdempotencia,
                                                @RequestBody @Valid AportacionDTO aportacion,
                                                @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, PagoNoDisponibleException,
            ClaveIdempotenciaEnUsoException, GrupoNoAbiertoException, UsuarioNoEncontradoException {

        // Creamos el record de la aportación o, si es un reintento con la misma clave, recuperamos la existente
        AportacionService.ResultadoCrear resultado =
                aportacionService.create(grupoId, aportacion, claveIdempotencia, usuarioActual);

        // Si no se crea nada, devolvemos la aportación que ya hay
        if(!resultado.creada()) {
            return ResponseEntity.ok(resultado.aportacionDTO());
        }
        // El null es el @UsuarioActual, que no forma parte de la URL
        return ResponseEntity.created(MvcUriComponentsBuilder
                        .fromMethodName(AportacionController.class, "get", grupoId, resultado.aportacionDTO().id(), null)
                        .build()
                        .toUri())
                .body(resultado.aportacionDTO());
    }

    // Aportaciones del grupo, paginadas. Por defecto, las más recientes primero
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Listar las aportaciones de un grupo",
            description = "Cualquier miembro ve todas las aportaciones del grupo, paginadas. `sort` admite " +
                    "varios campos; con `-` delante, el orden es descendente. Por defecto, las más recientes " +
                    "primero (`-fechaCreacion`)."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(responseCode = "200", description = "Página de aportaciones"),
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
    public ResponseEntity<Page<AportacionDTO>> getAportaciones(
            @PathVariable("id") Long grupoId,
            @UsuarioActual Long usuarioActual,
            @RequestParam(value = "page", required = false, defaultValue = "0") @Min(0) int page,
            @RequestParam(value = "size", required = false, defaultValue = "10")
            @Min(1) @Max(Paginacion.TAMANO_MAXIMO) int size,
            @Parameter(description = "Campos: id, importe, metodo, estado, fechaCreacion, fechaMarcadoPagado y " +
                    "fechaConfirmacion. Con `-` delante, descendente.")
            @RequestParam(value = "sort", required = false, defaultValue = "-fechaCreacion") List<String> sort)
            throws GrupoNoEncontradoException, SinPermisoException, OrdenacionNoValidaException {
        return ResponseEntity.ok(aportacionService.getAportaciones(grupoId, usuarioActual,
                PageRequest.of(page, size, Paginacion.ordenar(sort, CAMPOS_ORDENABLES))));
    }

    // Get de una aportación concreta
    @GetMapping(path = "{aportacionId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Obtener una aportación",
            description = "Solo pueden consultarla los miembros del grupo."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Aportación encontrada",
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = AportacionDTO.class))),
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
                            description = "Grupo no encontrado, o la aportación no existe en ese grupo",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<AportacionDTO> get(@PathVariable("id") Long grupoId,
                                             @PathVariable("aportacionId") Long aportacionId,
                                             @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, AportacionNoEncontradaException {
        return ResponseEntity.ok(aportacionService.get(grupoId, aportacionId, usuarioActual));
    }

    // Cambiar el estado de una aportación con JSON Patch sobre /estado
    @PatchMapping(path = "{aportacionId}", consumes = "application/json-patch+json",
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Cambiar el estado de una aportación",
            description = "Operaciones JSON Patch sobre `/estado`. `PENDIENTE` → `MARCADA_PAGADA` lo hace " +
                    "quien aporta; después, el creador del grupo la pasa a `CONFIRMADA` o `RECHAZADA`, que son " +
                    "finales. Si el grupo está `COMPLETADO`, no se puede cambiar. Las de tarjeta (`AUTOMATICO`) " +
                    "no se cambian a mano: las confirma o rechaza Stripe."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Estado actualizado",
                            content =
                            @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = AportacionDTO.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Ruta no permitida, o estado nulo o inexistente",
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
                            description = "No eres miembro, o ese cambio de estado no te corresponde",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Grupo no encontrado, o la aportación no existe en ese grupo",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Transición de estado no válida, grupo completado o aportación con tarjeta",
                            content =
                            @Content(
                                    mediaType = "application/problem+json",
                                    schema = @Schema(implementation = ProblemDetail.class)))
            }
    )
    public ResponseEntity<AportacionDTO> patch(@PathVariable("id") Long grupoId,
                                               @PathVariable("aportacionId") Long aportacionId,
                                               @RequestBody List<OperacionPatch> operaciones,
                                               @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, AportacionNoEncontradaException,
            PatchInvalidoException, GrupoCompletadoException, TransicionAportacionNoValidaException,
            AportacionConTarjetaException {
        return ResponseEntity.ok(aportacionService.patch(grupoId, aportacionId, operaciones, usuarioActual));
    }
}