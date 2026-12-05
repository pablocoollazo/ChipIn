package com.chipin.aportacion;

import com.chipin.grupo.Grupo;
import com.chipin.usuario.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
// Se añaden índices debido a que ni el grupo_id ni el estado son pk o unique, de forma que sin sus index
// la consulta de totalRecaudado recorre toda la tabla
@Table(name = "aportacion", indexes = @Index(name = "idx_aportacion_grupo_estado", columnList = "grupo_id, estado"))
@Getter
@Setter
public class Aportacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Muchas aportaciones tienen un grupo
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private Grupo grupo;

    // Quién paga. Muchas aportaciones tienen un solo usuario
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal importe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MetodoPago metodo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoAportacion estado = EstadoAportacion.PENDIENTE;

    @Column(length = 255)
    private String comentario;

    // Header Idempotency-Key del POST: si el cliente reintenta con la misma clave, no se crea otra aportación
    @Column(unique = true, length = 64)
    private String claveIdempotencia;

    // Id del pago en la pasarela (solo AUTOMATICO)
    @Column(unique = true)
    private String referenciaExterna;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant fechaCreacion;

    private Instant fechaMarcadoPagado;

    private Instant fechaConfirmacion;
}
