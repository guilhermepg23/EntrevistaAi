package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.dto.AssessmentRequest;
import com.guilherme.entrevistaia.dto.AssessmentResponse;
import com.guilherme.entrevistaia.dto.AssessmentResultResponse;
import com.guilherme.entrevistaia.dto.CandidateAssessmentInviteResponse;
import com.guilherme.entrevistaia.dto.CandidateResultResponse;
import com.guilherme.entrevistaia.dto.CreatedAssessmentInviteResponse;
import com.guilherme.entrevistaia.entity.SinaisIntegridade;
import com.guilherme.entrevistaia.entity.Answer;
import com.guilherme.entrevistaia.entity.Assessment;
import com.guilherme.entrevistaia.entity.AssessmentInvite;
import com.guilherme.entrevistaia.entity.AssessmentStatus;
import com.guilherme.entrevistaia.entity.Company;
import com.guilherme.entrevistaia.entity.Dificuldade;
import com.guilherme.entrevistaia.entity.FeedbackReport;
import com.guilherme.entrevistaia.entity.Interview;
import com.guilherme.entrevistaia.entity.InterviewStatus;
import com.guilherme.entrevistaia.entity.NivelDominio;
import com.guilherme.entrevistaia.entity.NivelPercebido;
import com.guilherme.entrevistaia.entity.OrigemEntrevista;
import com.guilherme.entrevistaia.entity.PapelEmpresa;
import com.guilherme.entrevistaia.entity.Question;
import com.guilherme.entrevistaia.entity.Recomendacao;
import com.guilherme.entrevistaia.entity.TipoConta;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.AssessmentRuleException;
import com.guilherme.entrevistaia.mail.AssessmentInviteMailer;
import com.guilherme.entrevistaia.repository.AssessmentInviteRepository;
import com.guilherme.entrevistaia.repository.AssessmentRepository;
import com.guilherme.entrevistaia.repository.InterviewRepository;
import com.guilherme.entrevistaia.repository.UserRepository;
import com.guilherme.entrevistaia.security.SecureTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static java.time.temporal.ChronoUnit.MINUTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Regras de testes de empresa e convites de candidatos, sem Spring: os
// repositórios, o CompanyService e o mailer são mocks.
@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

    @Mock private AssessmentRepository assessmentRepository;
    @Mock private AssessmentInviteRepository inviteRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyService companyService;
    @Mock private AssessmentInviteMailer mailer;
    @Mock private InterviewService interviewService;

    private AssessmentService service;
    private Company acme;
    private User recrutador;
    private User candidato;

    @BeforeEach
    void setUp() {
        service = new AssessmentService(assessmentRepository, inviteRepository, interviewRepository,
            userRepository, companyService, mailer, interviewService, "https://app.exemplo.com/", 3);

        acme = new Company();
        acme.setId(UUID.randomUUID());
        acme.setNome("Acme");

        recrutador = new User();
        recrutador.setId(UUID.randomUUID());
        recrutador.setNome("Rita");
        recrutador.setEmailConfirmadoEm(java.time.OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        recrutador.setTipo(TipoConta.RECRUTADOR);
        recrutador.setCompany(acme);
        recrutador.setPapelEmpresa(PapelEmpresa.RECRUTADOR);
        lenient().when(companyService.comEmpresa(recrutador)).thenReturn(recrutador);

        candidato = new User();
        candidato.setId(UUID.randomUUID());
        candidato.setEmail("cand@exemplo.com");
        candidato.setEmailConfirmadoEm(java.time.OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        candidato.setTipo(TipoConta.CANDIDATO);
        lenient().when(userRepository.findById(candidato.getId())).thenReturn(Optional.of(candidato));
    }

    private Assessment testeDaAcme() {
        Assessment a = new Assessment();
        a.setId(UUID.randomUUID());
        a.setCompany(acme);
        a.setTitulo("Backend Java");
        a.setStack("Java");
        a.setNivel("pleno");
        a.setTotalPerguntas(5);
        a.setStatus(AssessmentStatus.ATIVO);
        a.setCriadoEm(OffsetDateTime.now());
        a.setExpiraEm(OffsetDateTime.now().plusMonths(3));
        lenient().when(assessmentRepository.findById(a.getId())).thenReturn(Optional.of(a));
        return a;
    }

    private AssessmentInvite convite(Assessment a, String email) {
        AssessmentInvite i = new AssessmentInvite();
        i.setId(UUID.randomUUID());
        i.setAssessment(a);
        i.setEmail(email);
        i.setTokenHash(SecureTokens.hash("tok-" + i.getId()));
        i.setCriadoEm(OffsetDateTime.now());
        lenient().when(inviteRepository.findById(i.getId())).thenReturn(Optional.of(i));
        return i;
    }

    private static AssessmentRequest request(int total, List<String> fixas) {
        return new AssessmentRequest(" Backend Java ", "Java", "pleno", total, "  ", fixas);
    }

    // ---- criar / editar / arquivar ----

    @Test
    void criar_deveSalvarTesteDaEmpresaComValidadeDe3MesesEPerguntasFixasEmOrdem() {
        AssessmentResponse resp = service.criar(recrutador, request(5, List.of("P1", " P2 ")));

        ArgumentCaptor<Assessment> captor = ArgumentCaptor.forClass(Assessment.class);
        verify(assessmentRepository).save(captor.capture());
        Assessment salvo = captor.getValue();
        assertThat(salvo.getCompany()).isEqualTo(acme);
        assertThat(salvo.getCriadoPor()).isEqualTo(recrutador);
        assertThat(salvo.getTitulo()).isEqualTo("Backend Java");
        assertThat(salvo.getDescricaoVaga()).isNull();
        assertThat(salvo.getStatus()).isEqualTo(AssessmentStatus.ATIVO);
        assertThat(salvo.getExpiraEm()).isCloseTo(salvo.getCriadoEm().plusMonths(3), within(1, MINUTES));
        assertThat(salvo.getPerguntasFixas()).extracting("ordem").containsExactly(1, 2);
        assertThat(salvo.getPerguntasFixas()).extracting("pergunta").containsExactly("P1", "P2");
        assertThat(resp.perguntasFixas()).containsExactly("P1", "P2");
        assertThat(resp.editavel()).isTrue();
    }

    @Test
    void criar_deveRecusarMaisPerguntasFixasQueOTotal() {
        assertThatThrownBy(() -> service.criar(recrutador, request(5, List.of("1", "2", "3", "4", "5", "6"))))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("VALIDATION_ERROR");
        verify(assessmentRepository, never()).save(any());
    }

    @Test
    void detalhe_deveDar404ParaTesteDeOutraEmpresa() {
        Assessment deOutra = testeDaAcme();
        Company outra = new Company();
        outra.setId(UUID.randomUUID());
        deOutra.setCompany(outra);

        assertThatThrownBy(() -> service.detalhe(recrutador, deOutra.getId()))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_NOT_FOUND");
    }

    @Test
    void atualizar_deveBloquearDepoisQueAlguemComecou() {
        Assessment a = testeDaAcme();
        AssessmentInvite aceito = convite(a, "x@exemplo.com");
        aceito.setAceitoEm(OffsetDateTime.now());
        when(inviteRepository.findByAssessmentOrderByCriadoEmDesc(a)).thenReturn(List.of(aceito));

        assertThatThrownBy(() -> service.atualizar(recrutador, a.getId(), request(5, List.of())))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_LOCKED");
    }

    @Test
    void atualizar_deveSubstituirPerguntasFixas() {
        Assessment a = testeDaAcme();
        service.atualizar(recrutador, a.getId(), request(5, List.of("Antiga")));

        service.atualizar(recrutador, a.getId(), request(6, List.of("Nova 1", "Nova 2")));

        assertThat(a.getTotalPerguntas()).isEqualTo(6);
        assertThat(a.getPerguntasFixas()).extracting("pergunta").containsExactly("Nova 1", "Nova 2");
    }

    @Test
    void arquivar_deveEncerrarOTesteEInvalidarConvitesPendentes() {
        Assessment a = testeDaAcme();
        AssessmentInvite pendente = convite(a, "x@exemplo.com");
        assertThat(pendente.pendente()).isTrue();

        AssessmentResponse resp = service.arquivar(recrutador, a.getId());

        assertThat(a.getStatus()).isEqualTo(AssessmentStatus.ARQUIVADO);
        assertThat(resp.aberto()).isFalse();
        assertThat(pendente.pendente()).isFalse();
    }

    // ---- convidar ----

    @Test
    void convidar_deveCriarConviteDevolverLinkETentarEmail() {
        Assessment a = testeDaAcme();
        when(mailer.sendAssessmentInvite(eq("cand@exemplo.com"), eq("Acme"), eq("Backend Java"), anyString(), any()))
            .thenReturn(false);

        CreatedAssessmentInviteResponse resp = service.convidar(recrutador, a.getId(), " cand@exemplo.com ");

        assertThat(resp.link()).startsWith("https://app.exemplo.com/teste/");
        assertThat(resp.emailEnviado()).isFalse();
        assertThat(resp.convite().status()).isEqualTo("PENDENTE");
        ArgumentCaptor<AssessmentInvite> captor = ArgumentCaptor.forClass(AssessmentInvite.class);
        verify(inviteRepository).save(captor.capture());
        String token = resp.link().substring(resp.link().lastIndexOf('/') + 1);
        assertThat(captor.getValue().getTokenHash()).isEqualTo(SecureTokens.hash(token));
        assertThat(captor.getValue().getCriadoPor()).isEqualTo(recrutador);
    }

    @Test
    void convidar_deveCancelarConvitePendenteAnteriorDoMesmoEmail() {
        Assessment a = testeDaAcme();
        AssessmentInvite anterior = convite(a, "cand@exemplo.com");
        when(inviteRepository.findByAssessmentAndEmailIgnoreCase(a, "cand@exemplo.com")).thenReturn(List.of(anterior));

        service.convidar(recrutador, a.getId(), "cand@exemplo.com");

        assertThat(anterior.getCanceladoEm()).isNotNull();
    }

    @Test
    void convidar_deveRecusarQuemJaFezOTeste() {
        Assessment a = testeDaAcme();
        AssessmentInvite aceito = convite(a, "cand@exemplo.com");
        aceito.setAceitoEm(OffsetDateTime.now());
        when(inviteRepository.findByAssessmentAndEmailIgnoreCase(a, "cand@exemplo.com")).thenReturn(List.of(aceito));

        assertThatThrownBy(() -> service.convidar(recrutador, a.getId(), "cand@exemplo.com"))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_ALREADY_TAKEN");
    }

    @Test
    void convidar_deveRecusarEmailDeRecrutador() {
        Assessment a = testeDaAcme();
        User outroRecrutador = new User();
        outroRecrutador.setTipo(TipoConta.RECRUTADOR);
        when(userRepository.findByEmail("rh@exemplo.com")).thenReturn(Optional.of(outroRecrutador));

        assertThatThrownBy(() -> service.convidar(recrutador, a.getId(), "rh@exemplo.com"))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_INVITE_RECRUITER_EMAIL");
    }

    @Test
    void convidar_deveRecusarTesteVencido() {
        Assessment a = testeDaAcme();
        a.setExpiraEm(OffsetDateTime.now().minusDays(1));

        assertThatThrownBy(() -> service.convidar(recrutador, a.getId(), "cand@exemplo.com"))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_CLOSED");
    }

    // ---- lado candidato ----

    @Test
    void conviteParaAceitar_deveDevolverDadosDoTestePeloToken() {
        Assessment a = testeDaAcme();
        AssessmentInvite i = convite(a, "cand@exemplo.com");
        when(inviteRepository.findByTokenHash(SecureTokens.hash("tok-" + i.getId()))).thenReturn(Optional.of(i));

        CandidateAssessmentInviteResponse resp = service.conviteParaAceitar("tok-" + i.getId());

        assertThat(resp.inviteId()).isEqualTo(i.getId());
        assertThat(resp.nomeEmpresa()).isEqualTo("Acme");
        assertThat(resp.totalPerguntas()).isEqualTo(5);
        assertThat(resp.status()).isEqualTo("PENDENTE");
    }

    @Test
    void aceitar_deveCriarEntrevistaDeConviteComOsDadosDoTeste() {
        Assessment a = testeDaAcme();
        a.setDescricaoVaga("Vaga X");
        AssessmentInvite i = convite(a, "CAND@exemplo.com");

        Interview interview = service.aceitar(candidato, i.getId());

        assertThat(interview.getOrigem()).isEqualTo(OrigemEntrevista.CONVITE);
        assertThat(interview.getAssessment()).isEqualTo(a);
        assertThat(interview.getUser()).isEqualTo(candidato);
        assertThat(interview.getStack()).isEqualTo("Java");
        assertThat(interview.getTotalPerguntas()).isEqualTo(5);
        assertThat(interview.getDescricaoVaga()).isEqualTo("Vaga X");
        assertThat(interview.getStatus()).isEqualTo(InterviewStatus.EM_ANDAMENTO);
        verify(interviewRepository).save(interview);
        assertThat(i.getAceitoEm()).isNotNull();
        assertThat(i.getInterview()).isEqualTo(interview);
    }

    @Test
    void aceitar_semEmailConfirmadoESemOTokenDoLinkEhBarrado() {
        candidato.setEmailConfirmadoEm(null);
        AssessmentInvite i = convite(testeDaAcme(), "cand@exemplo.com");

        assertThatThrownBy(() -> service.aceitar(candidato, i.getId()))
            .isInstanceOf(com.guilherme.entrevistaia.exception.EmailNaoConfirmadoException.class);
        assertThatThrownBy(() -> service.aceitar(candidato, i.getId(), "token-errado"))
            .isInstanceOf(com.guilherme.entrevistaia.exception.EmailNaoConfirmadoException.class);
        assertThat(i.getAceitoEm()).isNull();
    }

    @Test
    void aceitar_comOTokenDoLinkConfirmaOEmailEComeca() {
        candidato.setEmailConfirmadoEm(null);
        AssessmentInvite i = convite(testeDaAcme(), "cand@exemplo.com");

        Interview interview = service.aceitar(candidato, i.getId(), "tok-" + i.getId());

        assertThat(candidato.emailConfirmado()).isTrue();
        assertThat(interview.getUser()).isEqualTo(candidato);
        verify(userRepository).save(candidato);
    }

    @Test
    void convitesDoCandidato_semEmailConfirmadoNaoMostraNada() {
        candidato.setEmailConfirmadoEm(null);
        convite(testeDaAcme(), "cand@exemplo.com");

        assertThat(service.convitesDoCandidato(candidato)).isEmpty();
        verify(inviteRepository, never()).findByEmailIgnoreCaseOrderByCriadoEmDesc(any());
    }

    @Test
    void conviteProvaEmail_soComOTokenDeUmConviteParaOMesmoEmail() {
        AssessmentInvite i = convite(testeDaAcme(), "Cand@Exemplo.com");
        when(inviteRepository.findByTokenHash(SecureTokens.hash("tok-" + i.getId()))).thenReturn(Optional.of(i));

        assertThat(service.conviteProvaEmail("tok-" + i.getId(), " cand@exemplo.com")).isTrue();
        assertThat(service.conviteProvaEmail("tok-" + i.getId(), "outra@exemplo.com")).isFalse();
        assertThat(service.conviteProvaEmail("tok-desconhecido", "cand@exemplo.com")).isFalse();
        assertThat(service.conviteProvaEmail(null, "cand@exemplo.com")).isFalse();
    }

    @Test
    void criar_semEmailConfirmadoEhBarrado() {
        recrutador.setEmailConfirmadoEm(null);

        assertThatThrownBy(() -> service.criar(recrutador, request(5, List.of())))
            .isInstanceOf(com.guilherme.entrevistaia.exception.EmailNaoConfirmadoException.class);
        verify(assessmentRepository, never()).save(any());
    }

    @Test
    void aceitar_deveRecusarContaComOutroEmail() {
        Assessment a = testeDaAcme();
        AssessmentInvite i = convite(a, "outra.pessoa@exemplo.com");

        assertThatThrownBy(() -> service.aceitar(candidato, i.getId()))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_INVITE_WRONG_ACCOUNT");
        verify(interviewRepository, never()).save(any());
    }

    @Test
    void aceitar_deNovoDevolveAMesmaEntrevista() {
        Assessment a = testeDaAcme();
        AssessmentInvite i = convite(a, "cand@exemplo.com");
        Interview primeira = service.aceitar(candidato, i.getId());

        Interview segunda = service.aceitar(candidato, i.getId());

        assertThat(segunda).isSameAs(primeira);
        verify(interviewRepository).save(any());
    }

    @Test
    void aceitar_deveRecusarConviteCanceladoOuDeTesteArquivado() {
        Assessment a = testeDaAcme();
        AssessmentInvite cancelado = convite(a, "cand@exemplo.com");
        cancelado.setCanceladoEm(OffsetDateTime.now());

        assertThatThrownBy(() -> service.aceitar(candidato, cancelado.getId()))
            .extracting("errorCode").isEqualTo("ASSESSMENT_INVITE_INVALID");

        AssessmentInvite outro = convite(a, "cand@exemplo.com");
        a.setStatus(AssessmentStatus.ARQUIVADO);
        assertThatThrownBy(() -> service.aceitar(candidato, outro.getId()))
            .extracting("errorCode").isEqualTo("ASSESSMENT_INVITE_INVALID");
    }

    @Test
    void aceitar_deveRecusarQuemJaFezOTestePorOutroConvite() {
        Assessment a = testeDaAcme();
        AssessmentInvite i = convite(a, "cand@exemplo.com");
        when(interviewRepository.existsByUserAndAssessment(candidato, a)).thenReturn(true);

        assertThatThrownBy(() -> service.aceitar(candidato, i.getId()))
            .extracting("errorCode").isEqualTo("ASSESSMENT_ALREADY_TAKEN");
    }

    @Test
    void convitesDoCandidato_deveMostrarSoOPendenteQuandoUmReconviteCancelouOAnterior() {
        Assessment a = testeDaAcme();
        AssessmentInvite pendente = convite(a, "cand@exemplo.com");
        AssessmentInvite cancelado = convite(a, "cand@exemplo.com");
        cancelado.setCanceladoEm(OffsetDateTime.now());
        when(inviteRepository.findByEmailIgnoreCaseOrderByCriadoEmDesc("cand@exemplo.com"))
            .thenReturn(List.of(pendente, cancelado));

        List<CandidateAssessmentInviteResponse> lista = service.convitesDoCandidato(candidato);

        assertThat(lista).extracting(CandidateAssessmentInviteResponse::inviteId).containsExactly(pendente.getId());
    }

    @Test
    void convitesDoCandidato_deveMostrarOAceitoMesmoComConviteMaisNovoDoMesmoTeste() {
        Assessment a = testeDaAcme();
        AssessmentInvite cancelado = convite(a, candidato.getEmail());
        cancelado.setCanceladoEm(OffsetDateTime.now());
        AssessmentInvite aceito = aceito(a, InterviewStatus.EM_ANDAMENTO, 2);
        when(inviteRepository.findByEmailIgnoreCaseOrderByCriadoEmDesc(candidato.getEmail()))
            .thenReturn(List.of(cancelado, aceito));

        List<CandidateAssessmentInviteResponse> lista = service.convitesDoCandidato(candidato);

        assertThat(lista).singleElement().satisfies(c -> {
            assertThat(c.inviteId()).isEqualTo(aceito.getId());
            assertThat(c.perguntasRespondidas()).isEqualTo(2);
            assertThat(c.iniciadoEm()).isEqualTo(aceito.getAceitoEm());
            assertThat(c.enviadoEm()).isNull();
        });
    }

    @Test
    void convitesDoCandidato_deveMostrarVencidosECanceladosRecentesEEsconderOsAntigos() {
        Assessment venceuOntem = testeDaAcme();
        venceuOntem.setExpiraEm(OffsetDateTime.now().minusDays(1));
        Assessment venceuHaTempo = testeDaAcme();
        venceuHaTempo.setExpiraEm(OffsetDateTime.now().minusDays(31));
        Assessment cancelouRecente = testeDaAcme();
        Assessment cancelouHaTempo = testeDaAcme();

        AssessmentInvite vencido = convite(venceuOntem, "cand@exemplo.com");
        AssessmentInvite vencidoAntigo = convite(venceuHaTempo, "cand@exemplo.com");
        AssessmentInvite cancelado = convite(cancelouRecente, "cand@exemplo.com");
        cancelado.setCanceladoEm(OffsetDateTime.now().minusDays(2));
        AssessmentInvite canceladoAntigo = convite(cancelouHaTempo, "cand@exemplo.com");
        canceladoAntigo.setCanceladoEm(OffsetDateTime.now().minusDays(40));
        when(inviteRepository.findByEmailIgnoreCaseOrderByCriadoEmDesc("cand@exemplo.com"))
            .thenReturn(List.of(vencido, vencidoAntigo, cancelado, canceladoAntigo));

        List<CandidateAssessmentInviteResponse> lista = service.convitesDoCandidato(candidato);

        assertThat(lista).extracting(CandidateAssessmentInviteResponse::inviteId)
            .containsExactly(vencido.getId(), cancelado.getId());
        assertThat(lista).extracting(CandidateAssessmentInviteResponse::status)
            .containsExactly("EXPIRADO", "CANCELADO");
        assertThat(lista.get(1).canceladoEm()).isEqualTo(cancelado.getCanceladoEm());
    }

    @Test
    void convitesDoCandidato_deveTrazerQuandoOTesteFoiEnviado() {
        Assessment a = testeDaAcme();
        AssessmentInvite feito = aceito(a, InterviewStatus.FINALIZADA, 5);
        OffsetDateTime fim = OffsetDateTime.now().minusHours(3);
        feito.getInterview().setFinalizadoEm(fim);
        when(inviteRepository.findByEmailIgnoreCaseOrderByCriadoEmDesc(candidato.getEmail()))
            .thenReturn(List.of(feito));

        CandidateAssessmentInviteResponse c = service.convitesDoCandidato(candidato).get(0);

        assertThat(c.enviadoEm()).isEqualTo(fim);
        assertThat(c.perguntasRespondidas()).isEqualTo(5);
        assertThat(c.interviewStatus()).isEqualTo("FINALIZADA");
    }

    // ---- painel de resultados ----

    // Convite aceito, com a entrevista do candidato e `respondidas` perguntas já respondidas.
    private AssessmentInvite aceito(Assessment a, InterviewStatus status, int respondidas) {
        AssessmentInvite i = convite(a, candidato.getEmail());
        Interview interview = new Interview();
        interview.setId(UUID.randomUUID());
        interview.setUser(candidato);
        interview.setOrigem(OrigemEntrevista.CONVITE);
        interview.setAssessment(a);
        interview.setStack(a.getStack());
        interview.setNivel(a.getNivel());
        interview.setTotalPerguntas(a.getTotalPerguntas());
        interview.setStatus(status);
        for (int n = 1; n <= respondidas; n++) {
            Question q = new Question();
            q.setId(UUID.randomUUID());
            q.setInterview(interview);
            q.setOrdem(n);
            q.setPergunta("P" + n);
            q.setTopico("Java");
            q.setDificuldade(Dificuldade.INTERMEDIARIO);
            Answer ans = new Answer();
            ans.setQuestion(q);
            ans.setRespostaTexto("R" + n);
            ans.setNota(7);
            ans.setNivelDominio(NivelDominio.INTERMEDIARIO);
            ans.setRespostaModelo("Modelo " + n);
            q.setAnswer(ans);
            interview.getQuestions().add(q);
        }
        i.setAceitoEm(OffsetDateTime.now());
        i.setInterview(interview);
        lenient().when(interviewRepository.findById(interview.getId())).thenReturn(Optional.of(interview));
        lenient().when(inviteRepository.findByInterview(interview)).thenReturn(Optional.of(i));
        return i;
    }

    private static FeedbackReport relatorio(Interview interview, int nota) {
        FeedbackReport r = new FeedbackReport();
        r.setId(UUID.randomUUID());
        r.setInterview(interview);
        r.setNotaGeral(nota);
        r.setNivelPercebido(NivelPercebido.PLENO);
        r.setRecomendacao(Recomendacao.APROVADO);
        return r;
    }

    @Test
    void resultados_deveListarSoQuemAceitouComStatusENota() {
        candidato.setNome("Ana");
        Assessment a = testeDaAcme();
        AssessmentInvite terminou = aceito(a, InterviewStatus.FINALIZADA, 5);
        terminou.getInterview().setReport(relatorio(terminou.getInterview(), 8));
        AssessmentInvite fazendo = aceito(a, InterviewStatus.EM_ANDAMENTO, 2);
        AssessmentInvite pendente = convite(a, "outro@exemplo.com");
        when(inviteRepository.findByAssessmentOrderByCriadoEmDesc(a)).thenReturn(List.of(terminou, fazendo, pendente));

        List<AssessmentResultResponse> lista = service.resultados(recrutador, a.getId());

        assertThat(lista).hasSize(2);
        assertThat(lista.get(0).nome()).isEqualTo("Ana");
        assertThat(lista.get(0).notaGeral()).isEqualTo(8);
        assertThat(lista.get(0).recomendacao()).isEqualTo("APROVADO");
        assertThat(lista.get(1).status()).isEqualTo("EM_ANDAMENTO");
        assertThat(lista.get(1).perguntasRespondidas()).isEqualTo(2);
        assertThat(lista.get(1).notaGeral()).isNull();
        assertThat(lista.get(0).respostasComAlerta()).isZero();
    }

    @Test
    void resultados_deveContarAsRespostasComAlertaDeIntegridade() {
        Assessment a = testeDaAcme();
        AssessmentInvite inv = aceito(a, InterviewStatus.FINALIZADA, 3);
        List<Question> qs = inv.getInterview().getQuestions();
        qs.get(0).getAnswer().setIntegridade(new SinaisIntegridade(1, 0, 0, 60));  // tentou colar
        qs.get(1).getAnswer().setIntegridade(new SinaisIntegridade(0, 0, 0, 60));  // limpa
        qs.get(2).getAnswer().setIntegridade(new SinaisIntegridade(0, 2, 15, 60)); // saiu da aba
        when(inviteRepository.findByAssessmentOrderByCriadoEmDesc(a)).thenReturn(List.of(inv));

        List<AssessmentResultResponse> lista = service.resultados(recrutador, a.getId());

        assertThat(lista.get(0).respostasComAlerta()).isEqualTo(2);
    }

    @Test
    void resultado_deveMostrarOsSinaisDeIntegridadeNaTranscricao() {
        Assessment a = testeDaAcme();
        AssessmentInvite inv = aceito(a, InterviewStatus.EM_ANDAMENTO, 1);
        inv.getInterview().getQuestions().get(0).getAnswer().setIntegridade(new SinaisIntegridade(2, 3, 40, 120));

        var r = service.resultado(recrutador, a.getId(), inv.getInterview().getId());

        assertThat(r.transcricao().get(0).integridade().colagensBloqueadas()).isEqualTo(2);
        assertThat(r.transcricao().get(0).integridade().segundosFora()).isEqualTo(40);
    }

    @Test
    void resultados_deveDar404ParaTesteDeOutraEmpresa() {
        Assessment a = testeDaAcme();
        Company outra = new Company();
        outra.setId(UUID.randomUUID());
        a.setCompany(outra);

        assertThatThrownBy(() -> service.resultados(recrutador, a.getId()))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_NOT_FOUND");
    }

    @Test
    void resultado_deveTrazerRelatorioETranscricaoComAvaliacaoParaAEmpresa() {
        Assessment a = testeDaAcme();
        Interview interview = aceito(a, InterviewStatus.FINALIZADA, 5).getInterview();
        when(interviewService.relatorio(interview)).thenReturn(relatorio(interview, 6));

        CandidateResultResponse r = service.resultado(recrutador, a.getId(), interview.getId());

        assertThat(r.relatorio().notaGeral()).isEqualTo(6);
        assertThat(r.transcricao()).hasSize(5);
        assertThat(r.transcricao().get(0).nota()).isEqualTo(7);
        assertThat(r.transcricao().get(0).respostaModelo()).isEqualTo("Modelo 1");
        assertThat(r.curriculo()).isNull();
        assertThat(r.tituloTeste()).isEqualTo("Backend Java");
    }

    @Test
    void resultado_naoGeraRelatorioDeEntrevistaQueNaoTerminou() {
        Assessment a = testeDaAcme();
        Interview interview = aceito(a, InterviewStatus.ABANDONADA, 2).getInterview();

        CandidateResultResponse r = service.resultado(recrutador, a.getId(), interview.getId());

        assertThat(r.relatorio()).isNull();
        assertThat(r.transcricao()).hasSize(2);
        verify(interviewService, never()).relatorio(any());
    }

    @Test
    void resultado_deveDar404ParaEntrevistaDeOutroTeste() {
        Assessment a = testeDaAcme();
        Interview deOutroTeste = aceito(testeDaAcme(), InterviewStatus.FINALIZADA, 5).getInterview();

        assertThatThrownBy(() -> service.resultado(recrutador, a.getId(), deOutroTeste.getId()))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_RESULT_NOT_FOUND");
    }

    // ---- aviso de conclusão (item 11) ----

    @Test
    void avisoConclusao_quemCriouDesliga() {
        Assessment a = testeDaAcme();
        a.setCriadoPor(recrutador);

        AssessmentResponse r = service.definirAvisoConclusao(recrutador, a.getId(), false);

        assertThat(a.isAvisarConclusao()).isFalse();
        assertThat(r.avisarConclusao()).isFalse();
        assertThat(r.criadoPorMim()).isTrue();
    }

    @Test
    void avisoConclusao_colegaDaEmpresaNaoPodeMudar() {
        Assessment a = testeDaAcme();
        User criador = new User();
        criador.setId(UUID.randomUUID());
        a.setCriadoPor(criador);

        assertThatThrownBy(() -> service.definirAvisoConclusao(recrutador, a.getId(), false))
            .isInstanceOf(AssessmentRuleException.class)
            .extracting("errorCode").isEqualTo("ASSESSMENT_NOT_CREATOR");
        assertThat(a.isAvisarConclusao()).isTrue();
    }

    @Test
    void detalhe_dizSeQuemVeCriouOTeste() {
        Assessment a = testeDaAcme();
        User criador = new User();
        criador.setId(UUID.randomUUID());
        criador.setNome("Outro");
        a.setCriadoPor(criador);

        AssessmentResponse r = service.detalhe(recrutador, a.getId());

        assertThat(r.criadoPorMim()).isFalse();
        assertThat(r.avisarConclusao()).isTrue();
    }
}
