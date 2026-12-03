package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.entity.Assessment;
import com.guilherme.entrevistaia.entity.Company;
import com.guilherme.entrevistaia.entity.FeedbackReport;
import com.guilherme.entrevistaia.entity.Interview;
import com.guilherme.entrevistaia.entity.InterviewStatus;
import com.guilherme.entrevistaia.entity.OrigemEntrevista;
import com.guilherme.entrevistaia.entity.Recomendacao;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.mail.ConclusaoTesteMailer;
import com.guilherme.entrevistaia.repository.InterviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AvisoConclusaoServiceTest {

    private InterviewRepository interviews;
    private ConclusaoTesteMailer mailer;
    private AvisoConclusaoService service;
    private Company acme;
    private User criador;
    private Assessment teste;
    private Interview interview;

    @BeforeEach
    void setUp() {
        interviews = mock(InterviewRepository.class);
        mailer = mock(ConclusaoTesteMailer.class);
        service = new AvisoConclusaoService(interviews, mailer, "https://entrevix.com.br/");

        acme = new Company();
        acme.setId(UUID.randomUUID());
        criador = new User();
        criador.setId(UUID.randomUUID());
        criador.setNome("Rita");
        criador.setEmail("rita@acme.com");
        criador.setCompany(acme);

        teste = new Assessment();
        teste.setId(UUID.randomUUID());
        teste.setCompany(acme);
        teste.setCriadoPor(criador);
        teste.setTitulo("Back-end Java");

        User candidato = new User();
        candidato.setNome("Ana");
        interview = new Interview();
        interview.setId(UUID.randomUUID());
        interview.setUser(candidato);
        interview.setOrigem(OrigemEntrevista.CONVITE);
        interview.setAssessment(teste);
        interview.setStatus(InterviewStatus.FINALIZADA);
        when(interviews.findById(interview.getId())).thenReturn(Optional.of(interview));
        when(mailer.enviar(anyString(), any(), anyString(), anyString(), any(), any(), anyString())).thenReturn(true);
        when(mailer.enviarDesistencia(anyString(), any(), anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyInt(), anyString())).thenReturn(true);
    }

    @Test
    void desistencia_avisaComQuantasRespondeu() {
        interview.setStatus(InterviewStatus.ABANDONADA);
        interview.setTotalPerguntas(8);
        for (int i = 0; i < 3; i++) {
            com.guilherme.entrevistaia.entity.Question q = new com.guilherme.entrevistaia.entity.Question();
            q.setAnswer(new com.guilherme.entrevistaia.entity.Answer());
            interview.getQuestions().add(q);
        }
        interview.getQuestions().add(new com.guilherme.entrevistaia.entity.Question()); // pendente

        assertThat(service.avisarDesistencia(interview.getId())).isTrue();

        verify(mailer).enviarDesistencia("rita@acme.com", "Rita", "Ana", "Back-end Java", 3, 8,
            "https://entrevix.com.br/empresa/testes/" + teste.getId() + "/candidatos/" + interview.getId());
    }

    @Test
    void desistencia_respeitaOAvisoDesligado() {
        interview.setStatus(InterviewStatus.ABANDONADA);
        interview.setTotalPerguntas(8);
        teste.setAvisarConclusao(false);

        assertThat(service.avisarDesistencia(interview.getId())).isFalse();
        // E a conclusão não dispara aviso de desistência (e vice-versa).
        teste.setAvisarConclusao(true);
        interview.setStatus(InterviewStatus.FINALIZADA);
        assertThat(service.avisarDesistencia(interview.getId())).isFalse();
    }

    @Test
    void avisaQuemCriouComNotaELink() {
        FeedbackReport report = new FeedbackReport();
        report.setNotaGeral(8);
        report.setRecomendacao(Recomendacao.APROVADO_COM_RESSALVAS);
        interview.setReport(report);

        assertThat(service.avisar(interview.getId())).isTrue();

        verify(mailer).enviar("rita@acme.com", "Rita", "Ana", "Back-end Java", 8, "Aprovado com ressalvas",
            "https://entrevix.com.br/empresa/testes/" + teste.getId() + "/candidatos/" + interview.getId());
    }

    @Test
    void semRelatorioAindaAvisaSemNota() {
        service.avisar(interview.getId());
        verify(mailer).enviar(anyString(), any(), anyString(), anyString(),
            org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(), anyString());
    }

    @Test
    void naoAvisaComAvisoDesligado_criadorFora_ouTreino() {
        teste.setAvisarConclusao(false);
        assertThat(service.avisar(interview.getId())).isFalse();

        teste.setAvisarConclusao(true);
        Company outra = new Company();
        outra.setId(UUID.randomUUID());
        criador.setCompany(outra);
        assertThat(service.avisar(interview.getId())).isFalse();

        criador.setCompany(acme);
        teste.setCriadoPor(null);
        assertThat(service.avisar(interview.getId())).isFalse();

        teste.setCriadoPor(criador);
        interview.setOrigem(OrigemEntrevista.TREINO);
        assertThat(service.avisar(interview.getId())).isFalse();

        verify(mailer, never()).enviar(anyString(), any(), anyString(), anyString(), any(), any(), anyString());
    }
}
