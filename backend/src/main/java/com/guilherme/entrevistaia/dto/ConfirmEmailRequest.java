package com.guilherme.entrevistaia.dto;

import jakarta.validation.constraints.NotBlank;

// POST /auth/confirm-email: o token que veio no link do email de confirmação.
public record ConfirmEmailRequest(@NotBlank String token) {}
