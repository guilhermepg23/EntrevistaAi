package com.guilherme.entrevistaia.exception;

// Data da meta de treinos fora do permitido (ver MetaTreinoService). Vira 400
// VALIDATION_ERROR, como os outros erros de formulário.
public class MetaRuleException extends AppException {

    public MetaRuleException(String message) {
        super("VALIDATION_ERROR", message, null);
    }
}
