package com.chipin.auth;

import com.chipin.usuario.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "refresh_token", indexes = @Index(name = "idx_refresh_token_usuario", columnList = "usuario_id"))
@Getter
@Setter
@NoArgsConstructor
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant fechaCreacion;

    @Column(nullable = false)
    private Instant fechaExpiracion;

    private Instant fechaRevocacion;

    public boolean estaRevocado() {
        return fechaRevocacion != null;
    }

    public boolean estaExpirado() {
        return fechaExpiracion.isBefore(Instant.now());
    }

    public void revocar() {
        if (fechaRevocacion == null) {
            fechaRevocacion = Instant.now();
        }
    }
}
