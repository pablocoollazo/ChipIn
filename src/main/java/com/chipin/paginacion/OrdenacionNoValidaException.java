package com.chipin.paginacion;

import java.util.Set;
import java.util.stream.Collectors;

public class OrdenacionNoValidaException extends Exception {
    private final String campo;

    public OrdenacionNoValidaException(String campo, Set<String> permitidos) {
        // Ordenamos los permitidos para que el mensaje salga siempre igual (Set.of no tiene orden)
        super("No se puede ordenar por '" + campo + "'. Campos permitidos: "
                + permitidos.stream().sorted().collect(Collectors.joining(", ")));
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
