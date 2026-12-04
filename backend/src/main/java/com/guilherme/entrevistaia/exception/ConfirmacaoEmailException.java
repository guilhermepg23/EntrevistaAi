package com.guilherme.entrevistaia.exception;

// Problemas no fluxo de confirmação de email: link inválido/vencido (400
// EMAIL_CONFIRM_TOKEN_INVALID) e reenvio pedido cedo demais (429
// EMAIL_CONFIRM_TOO_SOON).
public class ConfirmacaoEmailException extends AppException {

    private final boolean cedoDemais;

    private ConfirmacaoEmailException(String code, String message, boolean cedoDemais) {
        super(code, message, null);
        this.cedoDemais = cedoDemais;
    }

    public static ConfirmacaoEmailException linkInvalido() {
        return new ConfirmacaoEmailException("EMAIL_CONFIRM_TOKEN_INVALID",
            "Este link de confirmação não vale mais. Entre na sua conta e peça um novo em \"Reenviar email\".", false);
    }

    public static ConfirmacaoEmailException cedoDemais(long segundos) {
        return new ConfirmacaoEmailException("EMAIL_CONFIRM_TOO_SOON",
            "Acabamos de enviar um email. Aguarde " + segundos + " segundos para pedir outro.", true);
    }

    public boolean isCedoDemais() { return cedoDemais; }
}
