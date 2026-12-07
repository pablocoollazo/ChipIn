package com.chipin.grupo;

public class AportacionesSinResolverException extends Exception {
    private final Long grupoId;

    public AportacionesSinResolverException(Long grupoId) {
        super("El grupo " + grupoId + " tiene aportaciones sin resolver y no se puede completar.");
        this.grupoId = grupoId;
    }

    public Long getGrupoId() {
        return grupoId;
    }
}
