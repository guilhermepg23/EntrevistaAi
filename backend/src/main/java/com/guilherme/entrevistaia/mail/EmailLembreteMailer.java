package com.guilherme.entrevistaia.mail;

import com.guilherme.entrevistaia.entity.MetaTreino;
import com.guilherme.entrevistaia.service.Lembrete;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

// Textos dos lembretes da meta e da sequência, sobre o EmailSender (Brevo, SMTP
// ou nenhum). Todo email diz como desligar os lembretes.
@Component
public class EmailLembreteMailer implements LembreteMailer {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM");

    private final EmailSender emailSender;
    private final String frontendBaseUrl;

    public EmailLembreteMailer(EmailSender emailSender, @Value("${app.frontend-base-url}") String frontendBaseUrl) {
        this.emailSender = emailSender;
        this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
    }

    @Override
    public boolean disponivel() {
        return emailSender.configurado();
    }

    @Override
    public boolean enviar(String destinatario, String nome, Lembrete l) {
        return emailSender.enviar("LEMBRETE_" + l.tipo(), destinatario, assunto(l), texto(nome, l));
    }

    static String assunto(Lembrete l) {
        MetaTreino meta = l.meta();
        return switch (l.tipo()) {
            case VESPERA -> "Amanhã é o dia: " + meta.getTitulo();
            case SEQUENCIA -> "Sua sequência de " + l.sequencia() + " dias termina hoje";
            case RITMO -> meta.getTitulo() + ": faltam " + faltam(l) + " em " + l.diasRestantes() + " dias";
        };
    }

    String texto(String nome, Lembrete l) {
        MetaTreino meta = l.meta();
        String progresso = l.feitos() + " de " + meta.getTreinosAlvo() + " treinos concluídos";
        String corpo = switch (l.tipo()) {
            case VESPERA -> "Sua meta \"" + meta.getTitulo() + "\" é amanhã (" + DATA.format(meta.getDataAlvo()) + "). "
                + "Você está com " + progresso + ".\n\n"
                + (l.feitos() >= meta.getTreinosAlvo()
                    ? "Meta cumprida. Se quiser aquecer, um treino curto hoje ajuda a chegar mais solto.\n"
                    : "Ainda dá tempo de um treino hoje:\n" + frontendBaseUrl + "\n");
            case SEQUENCIA -> "Você treinou " + l.sequencia() + " dias seguidos e ainda não treinou hoje. "
                + "Conclua um treino até o fim do dia para manter a sequência.\n\n"
                + frontendBaseUrl + "\n";
            case RITMO -> "Para a meta \"" + meta.getTitulo() + "\" (" + DATA.format(meta.getDataAlvo()) + "), "
                + "você está com " + progresso + " e faltam " + l.diasRestantes() + " dias. "
                + "Um treino hoje ajuda a voltar ao ritmo.\n\n"
                + frontendBaseUrl + "\n";
        };
        return "Olá" + (nome != null && !nome.isBlank() ? " " + nome : "") + ",\n\n"
            + corpo + "\n"
            + "Você recebe este email porque os lembretes da sua meta estão ligados. Para parar, "
            + "abra o Entrevix, clique em \"Editar\" na meta e desmarque \"Receber lembretes por email\".\n";
    }

    private static String faltam(Lembrete l) {
        int n = Math.max(0, l.meta().getTreinosAlvo() - l.feitos());
        return n == 1 ? "1 treino" : n + " treinos";
    }
}
