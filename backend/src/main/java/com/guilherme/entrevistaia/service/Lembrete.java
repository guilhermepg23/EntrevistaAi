package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.entity.MetaTreino;

// Um lembrete por email decidido pelo LembreteService para um candidato com
// meta. `sequencia` só vale no tipo SEQUENCIA (dias seguidos até ontem).
public record Lembrete(Tipo tipo, MetaTreino meta, int feitos, int diasRestantes, int sequencia) {

    public enum Tipo {
        // A data da meta é amanhã.
        VESPERA,
        // Treinou 2 ou mais dias seguidos até ontem e ainda não treinou hoje.
        SEQUENCIA,
        // Fez menos treinos do que o ritmo pede para chegar no alvo até a data.
        RITMO
    }
}
