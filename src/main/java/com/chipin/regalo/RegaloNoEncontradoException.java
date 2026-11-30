package com.chipin.regalo;

public class RegaloNoEncontradoException extends Exception {
    private final Long grupoId;

    public RegaloNoEncontradoException(Long grupoId) {
        super("El grupo con id " + grupoId + " no tiene regalo");
        this.grupoId = grupoId;
    }

    public Long getGrupoId() {
        return grupoId;
    }
}
