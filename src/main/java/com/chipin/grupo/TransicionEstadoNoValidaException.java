package com.chipin.grupo;

public class TransicionEstadoNoValidaException extends Exception {
    // Info de la transición no válida en el grupo concreto
    private final Long grupoId;
    private final EstadoGrupo estadoActual;
    private final EstadoGrupo estadoNuevo;

    public TransicionEstadoNoValidaException(Long grupoId, EstadoGrupo estadoActual, EstadoGrupo estadoNuevo) {
        super("El grupo " + grupoId + " no puede pasar de " + estadoActual + " a " + estadoNuevo + ".");
        this.grupoId = grupoId;
        this.estadoActual = estadoActual;
        this.estadoNuevo = estadoNuevo;
    }

    public Long getGrupoId() {
        return grupoId;
    }

    public EstadoGrupo getEstadoActual() {
        return estadoActual;
    }

    public EstadoGrupo getEstadoNuevo() {
        return estadoNuevo;
    }
}
