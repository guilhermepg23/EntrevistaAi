package com.guilherme.entrevistaia.dto;

import jakarta.validation.constraints.NotNull;

// PUT /assessments/{id}/aviso-conclusao.
public record AvisoConclusaoRequest(@NotNull Boolean ligado) {}
