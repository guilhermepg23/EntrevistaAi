package com.guilherme.entrevistaia.mail;

import com.guilherme.entrevistaia.service.Lembrete;

// Envia os lembretes da meta e da sequência (ver LembreteService). Interface
// para testar o serviço sem email de verdade.
public interface LembreteMailer {

    // Há canal de email configurado. Sem ele, o serviço nem avalia as metas.
    boolean disponivel();

    // true se o provedor aceitou o email.
    boolean enviar(String destinatario, String nome, Lembrete lembrete);
}
