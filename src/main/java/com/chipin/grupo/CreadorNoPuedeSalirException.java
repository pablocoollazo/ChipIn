package com.chipin.grupo;

public class CreadorNoPuedeSalirException extends Exception {
    private final Long grupoId;

    public CreadorNoPuedeSalirException(Long grupoId) {
        super("El creador no puede ser expulsado ni salir del grupo " + grupoId);
        this.grupoId = grupoId;
    }

    public Long getGrupoId() {
        return this.grupoId;
    }
}
