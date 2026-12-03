package com.guilherme.entrevistaia.dto;

import com.guilherme.entrevistaia.entity.MetaTreino;

import java.time.LocalDate;
import java.time.OffsetDateTime;

// A meta do candidato. O front conta o progresso com os treinos concluídos
// depois de criadoEm (ele já tem a lista de treinos).
public record MetaTreinoResponse(
    String titulo,
    LocalDate dataAlvo,
    int treinosAlvo,
    OffsetDateTime criadoEm,
    boolean lembretes
) {
    public static MetaTreinoResponse from(MetaTreino meta) {
        return new MetaTreinoResponse(meta.getTitulo(), meta.getDataAlvo(), meta.getTreinosAlvo(), meta.getCriadoEm(),
            meta.isLembretes());
    }
}
