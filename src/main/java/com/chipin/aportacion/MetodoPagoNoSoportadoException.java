package com.chipin.aportacion;

public class MetodoPagoNoSoportadoException extends Exception {
    private final MetodoPago metodo;

    public MetodoPagoNoSoportadoException(MetodoPago metodo) {
        super("El método de pago " + metodo + " no está disponible. Usa MANUAL.");
        this.metodo = metodo;
    }

    public MetodoPago getMetodo() {
        return metodo;
    }
}