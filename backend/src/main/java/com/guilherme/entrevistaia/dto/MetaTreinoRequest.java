package com.guilherme.entrevistaia.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// PUT /interviews/meta. A data é conferida no MetaTreinoService (hoje ou
// depois, no fuso de Brasília, e até 1 ano à frente). `lembretes` ausente
// vale true (lembretes por email ligados).
public record MetaTreinoRequest(
    @NotBlank @Size(max = 120) String titulo,
    @NotNull LocalDate dataAlvo,
    @NotNull @Min(1) @Max(50) Integer treinosAlvo,
    Boolean lembretes
) {
    public boolean lembretesLigados() {
        return lembretes == null || lembretes;
    }
}
