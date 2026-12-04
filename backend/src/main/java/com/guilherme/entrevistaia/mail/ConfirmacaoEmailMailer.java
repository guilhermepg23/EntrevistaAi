package com.guilherme.entrevistaia.mail;

// Envia o link de confirmação de email do cadastro. Interface para os testes
// do EmailConfirmacaoService não mandarem email de verdade.
public interface ConfirmacaoEmailMailer {
    void enviar(String destinatario, String nome, String linkConfirmacao);
}
