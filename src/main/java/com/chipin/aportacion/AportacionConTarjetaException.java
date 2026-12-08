package com.chipin.aportacion;

// Las aportaciones con tarjeta (AUTOMATICO) las confirma o rechaza Stripe, no se cambian con PATCH
public class AportacionConTarjetaException extends Exception {
    public AportacionConTarjetaException(Long aportacionId) {
        super("La aportación " + aportacionId + " es con tarjeta: se confirma sola cuando Stripe avisa del pago "
                + "y se rechaza si caduca sin pagar.");
    }
}
