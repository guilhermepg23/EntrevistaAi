package com.guilherme.entrevistaia.mail;

import org.springframework.stereotype.Component;

// Textos dos avisos "candidato terminou" e "candidato desistiu", sobre o EmailSender.
@Component
public class EmailConclusaoTesteMailer implements ConclusaoTesteMailer {

    private static final String RODAPE = "Você recebe este aviso porque criou este teste. Para parar, abra o teste no "
        + "Entrevix e desmarque \"Avisar por email quando um candidato terminar ou desistir\".\n";

    private final EmailSender emailSender;

    public EmailConclusaoTesteMailer(EmailSender emailSender) {
        this.emailSender = emailSender;
    }

    @Override
    public boolean enviar(String destinatario, String nomeRecrutador, String nomeCandidato, String tituloTeste,
                          Integer notaGeral, String recomendacao, String link) {
        if (!emailSender.configurado()) return false;
        return emailSender.enviar("CONCLUSAO_TESTE", destinatario, assunto(nomeCandidato, tituloTeste),
            texto(nomeRecrutador, nomeCandidato, tituloTeste, notaGeral, recomendacao, link));
    }

    @Override
    public boolean enviarDesistencia(String destinatario, String nomeRecrutador, String nomeCandidato, String tituloTeste,
                                     int respondidas, int total, String link) {
        if (!emailSender.configurado()) return false;
        return emailSender.enviar("DESISTENCIA_TESTE", destinatario, assuntoDesistencia(nomeCandidato, tituloTeste),
            textoDesistencia(nomeRecrutador, nomeCandidato, tituloTeste, respondidas, total, link));
    }

    static String assunto(String nomeCandidato, String tituloTeste) {
        return nomeCandidato + " terminou o teste \"" + tituloTeste + "\"";
    }

    static String texto(String nomeRecrutador, String nomeCandidato, String tituloTeste,
                        Integer notaGeral, String recomendacao, String link) {
        String resultado = notaGeral != null
            ? "Nota geral: " + notaGeral + "/10" + (recomendacao != null ? " · Recomendação da IA: " + recomendacao : "") + ".\n"
            : "O relatório ainda está sendo preparado e aparece quando você abrir o resultado.\n";
        return saudacao(nomeRecrutador)
            + nomeCandidato + " terminou o teste \"" + tituloTeste + "\".\n"
            + resultado + "\n"
            + "Ver o resultado completo:\n" + link + "\n\n"
            + "A recomendação é uma sugestão da IA para apoiar a decisão, não uma decisão automática.\n\n"
            + RODAPE;
    }

    static String assuntoDesistencia(String nomeCandidato, String tituloTeste) {
        return nomeCandidato + " desistiu do teste \"" + tituloTeste + "\"";
    }

    static String textoDesistencia(String nomeRecrutador, String nomeCandidato, String tituloTeste,
                                   int respondidas, int total, String link) {
        return saudacao(nomeRecrutador)
            + nomeCandidato + " saiu do teste \"" + tituloTeste + "\" antes de terminar, com "
            + respondidas + " de " + total + " perguntas respondidas. Testes de empresa não podem ser "
            + "retomados, então não há relatório; as respostas enviadas estão no resultado:\n"
            + link + "\n\n"
            + RODAPE;
    }

    private static String saudacao(String nomeRecrutador) {
        return "Olá" + (nomeRecrutador != null && !nomeRecrutador.isBlank() ? " " + nomeRecrutador : "") + ",\n\n";
    }
}
