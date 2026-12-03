package com.chipin.regalo;

public class AlertaPrecioNoEncontradaException extends Exception {
    private final Long alertaId;

    public AlertaPrecioNoEncontradaException(Long alertaId) {
        super("No existe la alerta de precio con id " + alertaId);
        this.alertaId = alertaId;
    }

    public Long getAlertaId() {
        return alertaId;
    }
}
