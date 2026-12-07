package com.chipin.aportacion;

public class GrupoCompletadoException extends Exception {
    private final Long grupoId;

    public GrupoCompletadoException(Long grupoId) {
        super("El grupo " + grupoId + " está completado: sus aportaciones ya no se pueden modificar.");
        this.grupoId = grupoId;
    }

    public Long getGrupoId() {
        return grupoId;
    }
}