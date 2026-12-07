package com.chipin.paginacion;

import org.jspecify.annotations.NullMarked;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Convierte el sort de los listados (por ejemplo [-fechaCreacion, nombre]) en un Sort de Spring. "-campo" es
// descendente y "campo", ascendente; el primero manda y los siguientes desempatan. Solo se admiten los campos
// permitidos de cada endpoint, un campo desconocido antes daba 500 y se podía ordenar por
// campos internos como (passwordHash)
@NullMarked
public final class Paginacion {
    public static final int TAMANO_MAXIMO = 100;

    private Paginacion() {
    }

    // Metodo que convierte el sort en el de Spring. A los descendentes les quita el guión
    public static Sort ordenar(List<String> sort, Set<String> permitidos) throws OrdenacionNoValidaException {
        List<Sort.Order> ordenes = new ArrayList<>();
        for (String clave : sort) {
            boolean descendente = clave.startsWith("-");
            String campo = descendente ? clave.substring(1) : clave;
            // A la vez, comprueba que los campos especificados estén permitidos
            if (!permitidos.contains(campo)) {
                throw new OrdenacionNoValidaException(campo, permitidos);
            }
            ordenes.add(descendente ? Sort.Order.desc(campo) : Sort.Order.asc(campo));
        }
        return Sort.by(ordenes);
    }
}
