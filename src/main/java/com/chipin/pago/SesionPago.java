package com.chipin.pago;

// Página de pago creada en la pasarela: su id (se guarda en Aportacion.referenciaExterna) y la url a la que se redirige
public record SesionPago(String id, String url) {}
