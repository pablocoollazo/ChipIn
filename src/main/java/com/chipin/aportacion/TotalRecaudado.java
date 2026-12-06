package com.chipin.aportacion;

import java.math.BigDecimal;

// Resultado de sumarConfirmadasPorGrupo. Lo recaudado (aportaciones CONFIRMADA) en cada grupo
public record TotalRecaudado(Long grupoId, BigDecimal total) {}