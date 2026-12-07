package com.chipin.grupo;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import com.chipin.usuario.UsuarioNoEncontradoException;
import jakarta.validation.Valid;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import java.util.List;

// Controller creado para evitar que, si nos uniésemos por /grupos/{id}/miembros, tuviésemos que buscar el id
@NullMarked
@RestController
@RequestMapping("grupos")
public class GrupoController {
    private final GrupoService grupoService;

    @Autowired
    public GrupoController(GrupoService grupoService) {
        this.grupoService = grupoService;
    }

    // Endpoint para el get de /grupos/{id}. Con el id proporcionado, se pasa al service y con el metodo
    // ok creamos la respuesta con código 200 y con lo pasado por argumentos en el body
    @GetMapping(path = "{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GrupoDTO> get(@PathVariable("id") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        return ResponseEntity.ok(grupoService.get(grupoId, usuarioActual));
    }

    // Endpoint para la creación de un grupo
    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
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
    public ResponseEntity<List<MiembroDTO>> getMiembros(@PathVariable("id") Long id, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        return ResponseEntity.ok(grupoService.getMiembros(id, usuarioActual));
    }

    // Endpoint que nos permite ver un miembro concreto del grupo
    @GetMapping(path = "{id}/miembros/{usuarioId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MiembroDTO> getMiembro(@PathVariable("id") Long grupoId,
                                                 @PathVariable("usuarioId") Long usuarioId,
                                                 @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, MiembroNoEncontradoException, SinPermisoException {
        return ResponseEntity.ok(grupoService.getMiembro(grupoId, usuarioId, usuarioActual));
    }

    // Endpoint que nos permite eliminar a un miembro del grupo o salirnos del
    @DeleteMapping(path = "{id}/miembros/{usuarioId}")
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
    public ResponseEntity<MiembroDTO> patchMiembro(@PathVariable("id") Long grupoId,
                                                   @PathVariable("usuarioId") Long usuarioId,
                                                   @RequestBody List<OperacionPatch> operaciones,
                                                   @UsuarioActual Long usuarioActual)
        throws GrupoNoEncontradoException, MiembroNoEncontradoException, SinPermisoException, PatchInvalidoException {
        return ResponseEntity.ok(grupoService.patchMiembro(grupoId, usuarioId, operaciones, usuarioActual));
    }

    // Endpoint que nos permite modificar mediante un PATCH a un grupo
    @PatchMapping(path = "{id}", consumes = "application/json-patch+json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GrupoDTO> patchGrupo(@PathVariable("id") Long grupoId,
                                              @RequestBody List<OperacionPatch> operaciones,
                                              @UsuarioActual Long usuarioActual)
        throws GrupoNoEncontradoException, SinPermisoException, PatchInvalidoException,
        TransicionEstadoNoValidaException, AportacionesSinResolverException {
        return ResponseEntity.ok(grupoService.patchGrupo(grupoId, operaciones, usuarioActual));
    }
}
