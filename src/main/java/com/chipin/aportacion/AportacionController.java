package com.chipin.aportacion;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.grupo.GrupoNoAbiertoException;
import com.chipin.grupo.GrupoNoEncontradoException;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import com.chipin.usuario.UsuarioNoEncontradoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import java.util.List;

@NullMarked
@RestController
@RequestMapping("grupos/{id}/aportaciones")
public class AportacionController {
    private final AportacionService aportacionService;

    @Autowired
    public AportacionController(AportacionService aportacionService) {
        this.aportacionService = aportacionService;
    }

    // Crear una aportación. 201 + Location si es nueva; 200 si es un reintento con la misma Idempotency-Key
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AportacionDTO> create(@PathVariable("id") Long grupoId,
                                                @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64)
                                                String claveIdempotencia,
                                                @RequestBody @Valid AportacionDTO aportacion,
                                                @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, MetodoPagoNoSoportadoException,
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
    public ResponseEntity<Page<AportacionDTO>> getAportaciones(
            @PathVariable("id") Long grupoId,
            @UsuarioActual Long usuarioActual,
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size,
            @RequestParam(value = "sort", required = false, defaultValue = "-fechaCreacion") List<String> sort)
            throws GrupoNoEncontradoException, SinPermisoException {

        // Mismo sort que en GrupoUsuarioController: "-campo" es descendente y "campo", ascendente
        return ResponseEntity.ok(aportacionService.getAportaciones(
                grupoId,
                usuarioActual,
                PageRequest.of(page, size, Sort.by(sort.stream()
                        .map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key))
                        .toList()))));
    }

    // Get de una aportación concreta
    @GetMapping(path = "{aportacionId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AportacionDTO> get(@PathVariable("id") Long grupoId,
                                             @PathVariable("aportacionId") Long aportacionId,
                                             @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, AportacionNoEncontradaException {
        return ResponseEntity.ok(aportacionService.get(grupoId, aportacionId, usuarioActual));
    }

    // Cambiar el estado de una aportación con JSON Patch sobre /estado
    @PatchMapping(path = "{aportacionId}", consumes = "application/json-patch+json",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AportacionDTO> patch(@PathVariable("id") Long grupoId,
                                               @PathVariable("aportacionId") Long aportacionId,
                                               @RequestBody List<OperacionPatch> operaciones,
                                               @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, AportacionNoEncontradaException,
            PatchInvalidoException, GrupoCompletadoException, TransicionAportacionNoValidaException {
        return ResponseEntity.ok(aportacionService.patch(grupoId, aportacionId, operaciones, usuarioActual));
    }
}