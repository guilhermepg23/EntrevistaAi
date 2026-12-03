package com.guilherme.entrevistaia.mail;

// Avisa quem criou um teste que um candidato terminou ou desistiu (ver
// AvisoConclusaoService). Interface para testar o serviço sem email de verdade.
public interface ConclusaoTesteMailer {

    // notaGeral e recomendacao podem vir null (relatório ainda não gerado).
    boolean enviar(String destinatario, String nomeRecrutador, String nomeCandidato, String tituloTeste,
                   Integer notaGeral, String recomendacao, String link);

    // O candidato saiu no meio do teste ("Sair do teste").
    boolean enviarDesistencia(String destinatario, String nomeRecrutador, String nomeCandidato, String tituloTeste,
                              int respondidas, int total, String link);
}
