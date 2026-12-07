package com.chipin.grupo;

public class MiembroConAportacionesException extends Exception {
    private final Long grupoId;
    private final Long usuarioId;

    public MiembroConAportacionesException(Long grupoId, Long usuarioId) {
        super("El usuario " + usuarioId + " tiene aportaciones en el grupo " + grupoId + " y no puede salir.");
        this.grupoId = grupoId;
        this.usuarioId = usuarioId;
    }

    public Long getGrupoId() {
        return grupoId;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}