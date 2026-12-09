package com.chipin.pago;

// La pasarela no está configurada (falta la clave) o no ha respondido: no se puede pagar con tarjeta ahora mismo
public class PagoNoDisponibleException extends Exception {
    public PagoNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
