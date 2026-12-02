package com.chipin.regalo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "historial_precio", indexes = @Index(columnList = "regalo_id, fecha"))
@Getter
@Setter
public class HistorialPrecio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "regalo_id", nullable = false)
    private Regalo regalo;

    @Column(name = "fecha", nullable = false)
    private Instant fecha;

    @Column(name = "precio", nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;
}
