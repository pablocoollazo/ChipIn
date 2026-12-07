package com.chipin.aportacion;

public class TransicionAportacionNoValidaException extends Exception {
    private final Long aportacionId;
    private final EstadoAportacion estadoActual;
    private final EstadoAportacion estadoNuevo;

    public TransicionAportacionNoValidaException(Long aportacionId, EstadoAportacion estadoActual,
                                                 EstadoAportacion estadoNuevo) {
        super("La aportación " + aportacionId + " no puede pasar de " + estadoActual + " a " + estadoNuevo + ".");
        this.aportacionId = aportacionId;
        this.estadoActual = estadoActual;
        this.estadoNuevo = estadoNuevo;
    }

    public Long getAportacionId() {
        return aportacionId;
    }

    public EstadoAportacion getEstadoActual() {
        return estadoActual;
    }

    public EstadoAportacion getEstadoNuevo() {
        return estadoNuevo;
    }
}