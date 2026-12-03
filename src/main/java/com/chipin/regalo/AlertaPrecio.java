package com.chipin.regalo;

import com.chipin.usuario.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "alerta_precio",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_alerta_precio_regalo_usuario",
                        columnNames = {"regalo_id", "usuario_id"}))
@Getter
@Setter
public class AlertaPrecio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "regalo_id", nullable = false)
    private Regalo regalo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "precio_umbral", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioUmbral;

    @Column(nullable = false)
    private boolean activa = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant fechaCreacion;

    private Instant fechaDisparo;
}
