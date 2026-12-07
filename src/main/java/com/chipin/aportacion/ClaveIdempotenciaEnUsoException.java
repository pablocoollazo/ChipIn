package com.chipin.aportacion;

public class ClaveIdempotenciaEnUsoException extends Exception {
    private final String claveIdempotencia;

    public ClaveIdempotenciaEnUsoException(String claveIdempotencia) {
        super("La clave de idempotencia " + claveIdempotencia + " ya se usó en otra aportación.");
        this.claveIdempotencia = claveIdempotencia;
    }

    public String getClaveIdempotencia() {
        return claveIdempotencia;
    }
}