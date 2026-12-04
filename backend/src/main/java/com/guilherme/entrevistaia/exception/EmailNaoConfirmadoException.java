package com.guilherme.entrevistaia.exception;

// Ação que exige o email confirmado (começar treino, revisar currículo, criar
// teste, convidar). Vira 403 EMAIL_NOT_CONFIRMED: o front mostra a mensagem e
// o aviso com "Reenviar email".
public class EmailNaoConfirmadoException extends AppException {

    public EmailNaoConfirmadoException() {
        super("EMAIL_NOT_CONFIRMED",
            "Confirme seu email para continuar. Enviamos um link para a sua caixa de entrada; "
                + "se não chegou, use \"Reenviar email\" no aviso do topo.", null);
    }
}
