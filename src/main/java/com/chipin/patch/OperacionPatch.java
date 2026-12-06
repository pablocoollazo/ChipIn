package com.chipin.patch;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

public record OperacionPatch(
        @Schema(
                description = "Operación",
                example = "replace",
                allowableValues = {"add", "remove", "replace"})
        TipoOperacionPatch op,

        @Schema(description = "Campo a modificar, en formato JSON Pointer", example = "/nombre")
        String path,

        @Schema(description = "Valor nuevo (no se usa con `remove`)", example = "Ana López")
        JsonNode value) {}
