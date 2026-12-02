package com.guilherme.entrevistaia.entity;

import jakarta.persistence.Embeddable;

// Sinais de integridade de uma resposta de teste de empresa, medidos no
// navegador do candidato (ver AnswerInput no front). São indícios para o
// recrutador, não prova: o candidato controla o navegador. Todos null quando
// não foram medidos (treino, ou resposta anterior à V13).
@Embeddable
public class SinaisIntegridade {

    // Tentativas de colar (ou arrastar) texto no campo; o colar é bloqueado.
    private Integer colagensBloqueadas;

    // Quantas vezes a aba ficou oculta ou a janela perdeu o foco.
    private Integer saidasAba;

    // Soma do tempo fora da aba ou da janela.
    private Integer segundosFora;

    // Da pergunta aparecer até o envio da resposta.
    private Integer segundosResposta;

    public SinaisIntegridade() {}

    public SinaisIntegridade(Integer colagensBloqueadas, Integer saidasAba, Integer segundosFora, Integer segundosResposta) {
        this.colagensBloqueadas = colagensBloqueadas;
        this.saidasAba = saidasAba;
        this.segundosFora = segundosFora;
        this.segundosResposta = segundosResposta;
    }

    public Integer getColagensBloqueadas() { return colagensBloqueadas; }
    public Integer getSaidasAba() { return saidasAba; }
    public Integer getSegundosFora() { return segundosFora; }
    public Integer getSegundosResposta() { return segundosResposta; }
}
