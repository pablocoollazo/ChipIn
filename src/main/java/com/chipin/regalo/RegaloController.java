package com.chipin.regalo;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.grupo.GrupoNoEncontradoException;
import jakarta.validation.Valid;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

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
    public ResponseEntity<RegaloDTO> get(@PathVariable("grupoId") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        return ResponseEntity.ok(regaloService.get(grupoId, usuarioActual));
    }

    @GetMapping(path = "historial-precios", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<HistorialPrecioDTO>> getHistorialPrecios(
            @PathVariable("grupoId") Long grupoId,
            @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        return ResponseEntity.ok(regaloService.getHistorialPrecios(grupoId, usuarioActual));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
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
    public ResponseEntity<Void> delete(@PathVariable("grupoId") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        regaloService.delete(grupoId, usuarioActual);
        return ResponseEntity.noContent().build();
    }
}
