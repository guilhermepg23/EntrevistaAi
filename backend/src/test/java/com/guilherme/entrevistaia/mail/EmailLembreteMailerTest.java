package com.guilherme.entrevistaia.mail;

import com.guilherme.entrevistaia.entity.MetaTreino;
import com.guilherme.entrevistaia.service.Lembrete;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailLembreteMailerTest {

    private final EmailSender sender = mock(EmailSender.class);
    private final EmailLembreteMailer mailer = new EmailLembreteMailer(sender, "https://entrevix.com.br/");

    private static MetaTreino meta() {
        MetaTreino m = new MetaTreino();
        m.setTitulo("Entrevista na Acme");
        m.setDataAlvo(LocalDate.of(2026, 12, 12));
        m.setTreinosAlvo(5);
        return m;
    }

    @Test
    void ritmo_assuntoETextoComLinkEComoDesligar() {
        Lembrete l = new Lembrete(Lembrete.Tipo.RITMO, meta(), 2, 4, 0);
        when(sender.enviar(eq("LEMBRETE_RITMO"), eq("ana@x.com"), org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString())).thenReturn(true);

        assertThat(mailer.enviar("ana@x.com", "Ana", l)).isTrue();

        assertThat(EmailLembreteMailer.assunto(l)).isEqualTo("Entrevista na Acme: faltam 3 treinos em 4 dias");
        String texto = mailer.texto("Ana", l);
        assertThat(texto).startsWith("Olá Ana,")
            .contains("2 de 5 treinos concluídos", "faltam 4 dias", "https://entrevix.com.br\n",
                "desmarque \"Receber lembretes por email\"");
        verify(sender).enviar(eq("LEMBRETE_RITMO"), eq("ana@x.com"), eq(EmailLembreteMailer.assunto(l)), eq(texto));
    }

    @Test
    void vesperaESequencia() {
        assertThat(EmailLembreteMailer.assunto(new Lembrete(Lembrete.Tipo.VESPERA, meta(), 5, 1, 0)))
            .isEqualTo("Amanhã é o dia: Entrevista na Acme");
        assertThat(mailer.texto(null, new Lembrete(Lembrete.Tipo.VESPERA, meta(), 5, 1, 0)))
            .startsWith("Olá,").contains("é amanhã (12/12)", "Meta cumprida");
        assertThat(EmailLembreteMailer.assunto(new Lembrete(Lembrete.Tipo.SEQUENCIA, meta(), 1, 2, 3)))
            .isEqualTo("Sua sequência de 3 dias termina hoje");
    }
}
