package com.chipin.usuario;

public class UsuarioConAportacionesException extends Exception {
    private final Long id;

    public UsuarioConAportacionesException(Long id) {
        this.id = id;
    }

    public Long getId() {
        return id;
    }
}
