package com.chipin.pago;

// El webhook no trae una firma válida de Stripe: no se puede saber si lo ha enviado Stripe
public class FirmaWebhookNoValidaException extends Exception {
    public FirmaWebhookNoValidaException() {
        super("La firma Stripe-Signature no es válida.");
    }
}
