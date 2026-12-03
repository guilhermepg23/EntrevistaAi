package com.guilherme.entrevistaia.mail;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailConclusaoTesteMailerTest {

    @Test
    void textoComNotaLinkEComoDesligar() {
        assertThat(EmailConclusaoTesteMailer.assunto("Ana", "Back-end Java"))
            .isEqualTo("Ana terminou o teste \"Back-end Java\"");
        String texto = EmailConclusaoTesteMailer.texto("Rita", "Ana", "Back-end Java", 8, "Aprovado", "https://x/link");
        assertThat(texto).startsWith("Olá Rita,")
            .contains("Nota geral: 8/10 · Recomendação da IA: Aprovado.", "https://x/link",
                "desmarque \"Avisar por email quando um candidato terminar ou desistir\"");
    }

    @Test
    void desistencia_comQuantasRespondeuELink() {
        assertThat(EmailConclusaoTesteMailer.assuntoDesistencia("Ana", "Back-end Java"))
            .isEqualTo("Ana desistiu do teste \"Back-end Java\"");
        assertThat(EmailConclusaoTesteMailer.textoDesistencia("Rita", "Ana", "Back-end Java", 3, 8, "https://x/link"))
            .startsWith("Olá Rita,")
            .contains("saiu do teste \"Back-end Java\" antes de terminar, com 3 de 8 perguntas respondidas",
                "https://x/link", "terminar ou desistir");
    }

    @Test
    void semNotaExplicaQueORelatorioEstaEmPreparo() {
        assertThat(EmailConclusaoTesteMailer.texto(null, "Ana", "T", null, null, "l"))
            .startsWith("Olá,").contains("relatório ainda está sendo preparado");
    }
}
