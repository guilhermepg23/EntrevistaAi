package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.entity.Assessment;
import com.guilherme.entrevistaia.entity.FeedbackReport;
import com.guilherme.entrevistaia.entity.Interview;
import com.guilherme.entrevistaia.entity.InterviewStatus;
import com.guilherme.entrevistaia.entity.Recomendacao;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.mail.ConclusaoTesteMailer;
import com.guilherme.entrevistaia.repository.InterviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

// v1.4, item 11: quando um candidato termina (ou desiste de) um teste de
// empresa, avisa por email quem criou o teste (cada recrutador cuida dos seus). Chamado pelo
// AssessmentReportListener depois de tentar gerar o relatório, para o email já
// sair com a nota. Não avisa se o aviso do teste estiver desligado, se a conta
// de quem criou foi excluída ou se essa pessoa saiu da empresa.
@Service
public class AvisoConclusaoService {

    private static final Logger log = LoggerFactory.getLogger(AvisoConclusaoService.class);

    private final InterviewRepository interviewRepository;
    private final ConclusaoTesteMailer mailer;
    private final String frontendBaseUrl;

    public AvisoConclusaoService(InterviewRepository interviewRepository, ConclusaoTesteMailer mailer,
                                 @Value("${app.frontend-base-url}") String frontendBaseUrl) {
        this.interviewRepository = interviewRepository;
        this.mailer = mailer;
        this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public boolean avisar(UUID interviewId) {
        Interview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null || !interview.deConvite() || interview.getStatus() != InterviewStatus.FINALIZADA) {
            return false;
        }
        User criador = destinatario(interview);
        if (criador == null) return false;
        Assessment teste = interview.getAssessment();
        FeedbackReport report = interview.getReport();
        boolean enviado = mailer.enviar(criador.getEmail(), criador.getNome(), interview.getUser().getNome(),
            teste.getTitulo(),
            report != null ? report.getNotaGeral() : null,
            report != null ? recomendacao(report.getRecomendacao()) : null,
            link(interview));
        log.info("[CONCLUSAO_TESTE_AVISO] interviewId={} assessmentId={} para={} enviado={}",
            interviewId, teste.getId(), criador.getId(), enviado);
        return enviado;
    }

    // O candidato desistiu ("Sair do teste"): avisa com quantas perguntas respondeu.
    @Transactional(readOnly = true)
    public boolean avisarDesistencia(UUID interviewId) {
        Interview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null || !interview.deConvite() || interview.getStatus() != InterviewStatus.ABANDONADA) {
            return false;
        }
        User criador = destinatario(interview);
        if (criador == null) return false;
        int respondidas = (int) interview.getQuestions().stream().filter(q -> q.getAnswer() != null).count();
        boolean enviado = mailer.enviarDesistencia(criador.getEmail(), criador.getNome(), interview.getUser().getNome(),
            interview.getAssessment().getTitulo(), respondidas, interview.getTotalPerguntas(), link(interview));
        log.info("[DESISTENCIA_TESTE_AVISO] interviewId={} para={} respondidas={} enviado={}",
            interviewId, criador.getId(), respondidas, enviado);
        return enviado;
    }

    // Quem criou o teste, se o aviso estiver ligado e a pessoa ainda for da
    // empresa; senão null (ninguém é avisado).
    private User destinatario(Interview interview) {
        Assessment teste = interview.getAssessment();
        User criador = teste == null ? null : teste.getCriadoPor();
        if (teste == null || !teste.isAvisarConclusao() || criador == null || criador.getCompany() == null
            || !criador.getCompany().getId().equals(teste.getCompany().getId())) {
            log.info("[TESTE_SEM_AVISO] interviewId={}", interview.getId());
            return null;
        }
        return criador;
    }

    private String link(Interview interview) {
        return frontendBaseUrl + "/empresa/testes/" + interview.getAssessment().getId() + "/candidatos/" + interview.getId();
    }

    static String recomendacao(Recomendacao r) {
        if (r == null) return null;
        return switch (r) {
            case APROVADO -> "Aprovado";
            case APROVADO_COM_RESSALVAS -> "Aprovado com ressalvas";
            case NAO_APROVADO -> "Não aprovado";
        };
    }
}
