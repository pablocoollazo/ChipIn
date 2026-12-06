package com.chipin.aportacion;

public class AportacionNoEncontradaException extends Exception {
    private final Long grupoId;
    private final Long aportacionId;

    public AportacionNoEncontradaException(Long grupoId, Long aportacionId) {
        super("No existe la aportación " + aportacionId + " en el grupo " + grupoId + ".");
        this.grupoId = grupoId;
        this.aportacionId = aportacionId;
    }

    public Long getGrupoId() {
        return grupoId;
    }

    public Long getAportacionId() {
        return aportacionId;
    }
}