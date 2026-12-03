package com.guilherme.entrevistaia.service;

import java.util.UUID;

// Publicado pelo InterviewService quando o candidato desiste de um teste de
// empresa ("Sair do teste"). Quem escuta é o AssessmentReportListener, que
// avisa quem criou o teste.
public record InterviewAbandonedEvent(UUID interviewId) {
}
