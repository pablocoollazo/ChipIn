package com.chipin.regalo;

public class AlertaPrecioDuplicadaException extends Exception {
    private final Long grupoId;

    public AlertaPrecioDuplicadaException(Long grupoId) {
        super("Ya tienes una alerta de precio en el regalo del grupo " + grupoId);
        this.grupoId = grupoId;
    }

    public Long getGrupoId() {
        return grupoId;
    }
}
