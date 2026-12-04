package com.guilherme.entrevistaia.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// Texto do email "confirme seu email", sobre o EmailSender. Sem canal de email
// configurado, o link vai para o log (dev/demo), como na recuperação de senha.
@Component
public class EmailConfirmacaoEmailMailer implements ConfirmacaoEmailMailer {

    private static final Logger log = LoggerFactory.getLogger(EmailConfirmacaoEmailMailer.class);

    private final EmailSender emailSender;

    public EmailConfirmacaoEmailMailer(EmailSender emailSender) {
        this.emailSender = emailSender;
    }

    @Override
    public void enviar(String destinatario, String nome, String linkConfirmacao) {
        if (!emailSender.configurado()) {
            log.warn("[EMAIL_CONFIRMATION_MAIL_DISABLED] Email não configurado (defina BREVO_API_KEY ou MAIL_HOST). "
                + "Link de confirmação para {}: {}", destinatario, linkConfirmacao);
            return;
        }
        emailSender.enviar("EMAIL_CONFIRMATION", destinatario, "Confirme seu email - Entrevix",
            texto(nome, linkConfirmacao));
    }

    static String texto(String nome, String link) {
        return "Olá" + (nome != null && !nome.isBlank() ? " " + nome : "") + ",\n\n"
            + "Falta só confirmar seu email para usar o Entrevix por completo. Abra o link abaixo:\n\n"
            + link + "\n\n"
            + "Se o link vencer, entre na sua conta e use \"Reenviar email\" no aviso do topo.\n\n"
            + "Se você não criou uma conta no Entrevix, é só ignorar este email.\n";
    }
}
