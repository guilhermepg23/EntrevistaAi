package com.guilherme.entrevistaia.dto;

import com.guilherme.entrevistaia.entity.SinaisIntegridade;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// Sinais de integridade de uma resposta (ver entity/SinaisIntegridade). Vem do
// front no envio da resposta de um teste de empresa e volta só para o
// recrutador, no resultado do candidato. Os limites só barram valores absurdos.
public record IntegridadeDto(
    @Min(0) @Max(10_000) Integer colagensBloqueadas,
    @Min(0) @Max(10_000) Integer saidasAba,
    @Min(0) @Max(604_800) Integer segundosFora,
    @Min(0) @Max(604_800) Integer segundosResposta
) {
    public SinaisIntegridade paraEntidade() {
        return new SinaisIntegridade(colagensBloqueadas, saidasAba, segundosFora, segundosResposta);
    }

    // null quando a resposta não tem sinais medidos.
    public static IntegridadeDto de(SinaisIntegridade s) {
        if (s == null) return null;
        return new IntegridadeDto(s.getColagensBloqueadas(), s.getSaidasAba(), s.getSegundosFora(), s.getSegundosResposta());
    }
}
