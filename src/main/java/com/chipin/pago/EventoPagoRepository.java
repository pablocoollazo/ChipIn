package com.chipin.pago;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoPagoRepository extends JpaRepository<EventoPago, Long> {
    // Comprueba el id de Stripe para saber si está duplicada o no
    boolean existsByIdEventoExterno(String idEventoExterno);
}
