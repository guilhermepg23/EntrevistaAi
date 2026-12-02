package com.guilherme.entrevistaia.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

// Corpo esperado em POST /interviews/questions/{id}/answer: o texto da
// resposta do candidato e, num teste de empresa, os sinais de integridade
// medidos no navegador (opcional; ignorado no treino). A avaliação (nota, gaps
// etc.) é preenchida pela IA, não pelo cliente.
public record SubmitAnswerRequest(
    @NotBlank String resposta,
    @Valid IntegridadeDto integridade
) {}
