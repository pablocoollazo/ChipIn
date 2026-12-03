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

import java.net.URI;
import java.util.List;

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
    public ResponseEntity<List<AlertaPrecioDTO>> listar(
            @PathVariable("grupoId") Long grupoId, @UsuarioActual Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        return ResponseEntity.ok(alertaPrecioService.listar(grupoId, usuarioActual));
    }

    @GetMapping(path = "{alertaId}", produces = MediaType.APPLICATION_JSON_VALUE)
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
