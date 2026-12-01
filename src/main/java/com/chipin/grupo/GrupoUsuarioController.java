package com.chipin.grupo;

import com.chipin.auth.SinPermisoException;
import com.chipin.auth.UsuarioActual;
import com.chipin.usuario.UsuarioNoEncontradoException;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@NullMarked
@RestController
@RequestMapping("usuarios/{id}/grupos")
public class GrupoUsuarioController {

    private final GrupoService grupoService;

    @Autowired
    public GrupoUsuarioController(GrupoService grupoService) {
        this.grupoService = grupoService;
    }

    // Endpoint para recuperar los grupos de un usuario, es decir, el usuario con {id} es miembro de ellos
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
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
