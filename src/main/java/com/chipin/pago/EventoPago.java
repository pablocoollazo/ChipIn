package com.chipin.pago;

import com.chipin.aportacion.Aportacion;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

// Webhook de Stripe ya procesado. Si Stripe reenvía el mismo evento, se reconoce por su id y no se procesa dos veces
@Entity
@Table(
        name = "evento_pago",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_evento_pago_id_evento_externo", columnNames = "id_evento_externo"))
@Getter
@Setter
public class EventoPago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Id del evento en Stripe (evt_...)
    @Column(name = "id_evento_externo", nullable = false)
    private String idEventoExterno;

    // checkout.session.completed o checkout.session.expired
    @Column(nullable = false, length = 100)
    private String tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "aportacion_id", nullable = false)
    private Aportacion aportacion;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant fechaRecepcion;
}
