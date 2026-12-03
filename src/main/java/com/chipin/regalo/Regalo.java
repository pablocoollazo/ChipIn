package com.chipin.regalo;

import com.chipin.grupo.Grupo;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

import static jakarta.persistence.FetchType.LAZY;

@Entity
@Table(name = "regalo")
@Getter
@Setter
public class Regalo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = LAZY, optional = false)
    @JoinColumn(name = "grupo_id", nullable = false, unique = true)
    private Grupo grupo;

    @Column(nullable = false, length = 1000)
    private String url;

    @Column(length = 255)
    private String nombre;

    @Column(length = 1000)
    private String imagenUrl;

    @Column(length = 100)
    private String tienda;

    @Column(precision = 10, scale = 2)
    private BigDecimal precioActual;

    @Column(nullable = false, length = 3)
    private String moneda = "EUR";

    private Instant fechaUltimaActualizacion;
}
