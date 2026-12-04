package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.dto.AssessmentInviteResponse;
import com.guilherme.entrevistaia.dto.AssessmentRequest;
import com.guilherme.entrevistaia.dto.AssessmentResponse;
import com.guilherme.entrevistaia.dto.AssessmentResultResponse;
import com.guilherme.entrevistaia.dto.CandidateAssessmentInviteResponse;
import com.guilherme.entrevistaia.dto.CandidateResultResponse;
import com.guilherme.entrevistaia.dto.CreatedAssessmentInviteResponse;
import com.guilherme.entrevistaia.dto.FeedbackReportResponse;
import com.guilherme.entrevistaia.dto.QuestionWithAnswerResponse;
import com.guilherme.entrevistaia.dto.ResumeAnalysisResponse;
import com.guilherme.entrevistaia.entity.Assessment;
import com.guilherme.entrevistaia.entity.AssessmentInvite;
import com.guilherme.entrevistaia.entity.AssessmentQuestion;
import com.guilherme.entrevistaia.entity.AssessmentStatus;
import com.guilherme.entrevistaia.entity.FeedbackReport;
import com.guilherme.entrevistaia.entity.Interview;
import com.guilherme.entrevistaia.entity.InterviewStatus;
import com.guilherme.entrevistaia.entity.OrigemEntrevista;
import com.guilherme.entrevistaia.entity.TipoConta;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.AssessmentRuleException;
import com.guilherme.entrevistaia.mail.AssessmentInviteMailer;
import com.guilherme.entrevistaia.repository.AssessmentInviteRepository;
import com.guilherme.entrevistaia.repository.AssessmentRepository;
import com.guilherme.entrevistaia.repository.InterviewRepository;
import com.guilherme.entrevistaia.repository.UserRepository;
import com.guilherme.entrevistaia.exception.EmailNaoConfirmadoException;
import com.guilherme.entrevistaia.security.SecureTokens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Testes de entrevista da empresa e convites de candidatos (v1.1, etapa 3).
//
// Lado empresa (/assessments/**): qualquer membro da equipe cria, edita,
// arquiva e convida — o teste é da empresa, não de quem criou.
// Lado candidato: ler o convite pelo link (público), listar os próprios
// convites e aceitar, o que cria a Interview com origem CONVITE.
//
// Regras que este service garante:
// - o teste vale por um prazo fixo a partir da criação (app.assessments.validade-meses);
//   vencido ou arquivado, não aceita convites nem aceites;
// - o convite é pessoal: só a conta de candidato com o email convidado aceita;
// - o candidato faz cada teste uma vez só (não há refazer);
// - depois que alguém começou, o teste não muda mais (resultados comparáveis).
@Service
public class AssessmentService {

    private static final Logger log = LoggerFactory.getLogger(AssessmentService.class);

    private final AssessmentRepository assessmentRepository;
    private final AssessmentInviteRepository inviteRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final CompanyService companyService;
    private final AssessmentInviteMailer mailer;
    private final InterviewService interviewService;
    private final String frontendBaseUrl;
    private final int validadeMeses;

    public AssessmentService(AssessmentRepository assessmentRepository,
                             AssessmentInviteRepository inviteRepository,
                             InterviewRepository interviewRepository,
                             UserRepository userRepository,
                             CompanyService companyService,
                             AssessmentInviteMailer mailer,
                             InterviewService interviewService,
                             @Value("${app.frontend-base-url}") String frontendBaseUrl,
                             @Value("${app.assessments.validade-meses:3}") int validadeMeses) {
        this.assessmentRepository = assessmentRepository;
        this.inviteRepository = inviteRepository;
        this.interviewRepository = interviewRepository;
        this.userRepository = userRepository;
        this.companyService = companyService;
        this.mailer = mailer;
        this.interviewService = interviewService;
        this.frontendBaseUrl = frontendBaseUrl;
        this.validadeMeses = validadeMeses;
    }

    // ------------------------------------------------------- lado empresa

    // POST /assessments
    @Transactional
    public AssessmentResponse criar(User principal, AssessmentRequest request) {
        EmailConfirmacaoService.exigir(principal);
        User membro = companyService.comEmpresa(principal);
        validarPerguntasFixas(request);

        OffsetDateTime agora = OffsetDateTime.now();
        Assessment assessment = new Assessment();
        assessment.setCompany(membro.getCompany());
        assessment.setCriadoPor(membro);
        assessment.setStatus(AssessmentStatus.ATIVO);
        assessment.setCriadoEm(agora);
        assessment.setExpiraEm(agora.plusMonths(validadeMeses));
        preencher(assessment, request);
        assessmentRepository.save(assessment);

        log.info("[ASSESSMENT_CREATED] assessmentId={} companyId={} por={} perguntasFixas={}",
            assessment.getId(), membro.getCompany().getId(), membro.getId(), assessment.getPerguntasFixas().size());
        return AssessmentResponse.from(assessment, List.of(), membro);
    }

    // GET /assessments — os testes da empresa, mais recentes primeiro.
    @Transactional(readOnly = true)
    public List<AssessmentResponse> listar(User principal) {
        User membro = companyService.comEmpresa(principal);
        return assessmentRepository.findByCompanyOrderByCriadoEmDesc(membro.getCompany()).stream()
            .map(a -> AssessmentResponse.from(a, inviteRepository.findByAssessmentOrderByCriadoEmDesc(a), membro))
            .toList();
    }

    // GET /assessments/{id}
    @Transactional(readOnly = true)
    public AssessmentResponse detalhe(User principal, UUID assessmentId) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        return AssessmentResponse.from(assessment, inviteRepository.findByAssessmentOrderByCriadoEmDesc(assessment), principal);
    }

    // PUT /assessments/{id} — só enquanto o teste está aberto e ninguém começou.
    // A validade não muda com a edição: continua contando da criação.
    @Transactional
    public AssessmentResponse atualizar(User principal, UUID assessmentId, AssessmentRequest request) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        if (!assessment.aberto()) {
            throw AssessmentRuleException.encerrado();
        }
        List<AssessmentInvite> convites = inviteRepository.findByAssessmentOrderByCriadoEmDesc(assessment);
        if (convites.stream().anyMatch(c -> c.getAceitoEm() != null)) {
            throw AssessmentRuleException.bloqueadoParaEdicao();
        }
        validarPerguntasFixas(request);

        preencher(assessment, request);
        assessmentRepository.save(assessment);
        log.info("[ASSESSMENT_UPDATED] assessmentId={} por={}", assessment.getId(), principal.getId());
        return AssessmentResponse.from(assessment, convites, principal);
    }

    // POST /assessments/{id}/archive — encerra o teste. Os convites pendentes
    // param de valer (AssessmentInvite.pendente olha o status do teste); quem já
    // começou pode terminar, e os resultados continuam visíveis. Idempotente.
    @Transactional
    public AssessmentResponse arquivar(User principal, UUID assessmentId) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        if (assessment.getStatus() != AssessmentStatus.ARQUIVADO) {
            assessment.setStatus(AssessmentStatus.ARQUIVADO);
            assessmentRepository.save(assessment);
            log.info("[ASSESSMENT_ARCHIVED] assessmentId={} por={}", assessment.getId(), principal.getId());
        }
        return AssessmentResponse.from(assessment, inviteRepository.findByAssessmentOrderByCriadoEmDesc(assessment), principal);
    }

    // PUT /assessments/{id}/aviso-conclusao — liga ou desliga o email de
    // "candidato terminou". Só quem criou o teste: cada um cuida dos seus.
    @Transactional
    public AssessmentResponse definirAvisoConclusao(User principal, UUID assessmentId, boolean ligado) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        if (!assessment.criadoPor(principal)) {
            throw AssessmentRuleException.soQuemCriou();
        }
        assessment.setAvisarConclusao(ligado);
        assessmentRepository.save(assessment);
        log.info("[ASSESSMENT_AVISO_CONCLUSAO] assessmentId={} ligado={} por={}", assessment.getId(), ligado, principal.getId());
        return AssessmentResponse.from(assessment, inviteRepository.findByAssessmentOrderByCriadoEmDesc(assessment), principal);
    }

    // GET /assessments/{id}/invites — todos os convites do teste (pendentes,
    // aceitos, cancelados e vencidos), mais recentes primeiro.
    @Transactional(readOnly = true)
    public List<AssessmentInviteResponse> convites(User principal, UUID assessmentId) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        return inviteRepository.findByAssessmentOrderByCriadoEmDesc(assessment).stream()
            .map(AssessmentInviteResponse::from)
            .toList();
    }

    // POST /assessments/{id}/invites — gera o link, tenta mandar por email e
    // devolve o link de qualquer jeito. Convidar de novo o mesmo email cancela
    // o convite pendente anterior (vale o mais recente), mas quem já aceitou um
    // convite deste teste não pode ser convidado de novo: não há refazer.
    @Transactional
    public CreatedAssessmentInviteResponse convidar(User principal, UUID assessmentId, String email) {
        EmailConfirmacaoService.exigir(principal);
        User membro = companyService.comEmpresa(principal);
        Assessment assessment = daEmpresaDoMembro(membro, assessmentId);
        if (!assessment.aberto()) {
            throw AssessmentRuleException.encerrado();
        }
        String emailNormalizado = email.trim();

        // Uma conta = um tipo: recrutador não faz teste. Email sem conta pode
        // ser convidado — a pessoa cria a conta de candidato pelo link.
        userRepository.findByEmail(emailNormalizado)
            .filter(u -> u.getTipo() == TipoConta.RECRUTADOR)
            .ifPresent(u -> { throw AssessmentRuleException.emailDeRecrutador(); });

        List<AssessmentInvite> anteriores = inviteRepository.findByAssessmentAndEmailIgnoreCase(assessment, emailNormalizado);
        if (anteriores.stream().anyMatch(c -> c.getAceitoEm() != null)) {
            throw AssessmentRuleException.jaRealizado();
        }

        OffsetDateTime agora = OffsetDateTime.now();
        anteriores.stream()
            .filter(AssessmentInvite::pendente)
            .forEach(anterior -> {
                anterior.setCanceladoEm(agora);
                inviteRepository.save(anterior);
            });

        String rawToken = SecureTokens.gerar();
        AssessmentInvite invite = new AssessmentInvite();
        invite.setAssessment(assessment);
        invite.setEmail(emailNormalizado);
        invite.setTokenHash(SecureTokens.hash(rawToken));
        invite.setCriadoPor(membro);
        invite.setCriadoEm(agora);
        inviteRepository.save(invite);

        String link = frontendBaseUrl.replaceAll("/+$", "") + "/teste/" + rawToken;
        boolean enviado = mailer.sendAssessmentInvite(emailNormalizado, assessment.getCompany().getNome(),
            assessment.getTitulo(), link, assessment.getExpiraEm());

        log.info("[ASSESSMENT_INVITE_CREATED] assessmentId={} inviteId={} emailEnviado={}",
            assessment.getId(), invite.getId(), enviado);
        return new CreatedAssessmentInviteResponse(AssessmentInviteResponse.from(invite), link, enviado);
    }

    // DELETE /assessments/{id}/invites/{inviteId} — só convite pendente.
    @Transactional
    public void cancelarConvite(User principal, UUID assessmentId, UUID inviteId) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        AssessmentInvite invite = inviteRepository.findById(inviteId)
            .filter(i -> i.getAssessment().getId().equals(assessment.getId()))
            .filter(AssessmentInvite::pendente)
            .orElseThrow(AssessmentRuleException::conviteInvalido);
        invite.setCanceladoEm(OffsetDateTime.now());
        inviteRepository.save(invite);
        log.info("[ASSESSMENT_INVITE_CANCELLED] inviteId={} por={}", invite.getId(), principal.getId());
    }

    // GET /assessments/{id}/results — os candidatos que aceitaram o convite,
    // com o status da entrevista e, quando já existe, a nota do relatório.
    // Qualquer membro da empresa vê. Ordenar e filtrar fica com o front.
    @Transactional(readOnly = true)
    public List<AssessmentResultResponse> resultados(User principal, UUID assessmentId) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        return inviteRepository.findByAssessmentOrderByCriadoEmDesc(assessment).stream()
            .filter(c -> c.getInterview() != null)
            .map(AssessmentResultResponse::from)
            .toList();
    }

    // GET /assessments/{id}/results/{interviewId} — o resultado completo de um
    // candidato. Se a entrevista terminou e o relatório ainda não existe (a
    // geração em segundo plano falhou ou não acabou), gera aqui.
    @Transactional
    public CandidateResultResponse resultado(User principal, UUID assessmentId, UUID interviewId) {
        Assessment assessment = daEmpresa(principal, assessmentId);
        Interview interview = interviewRepository.findById(interviewId)
            .filter(i -> i.getAssessment() != null && i.getAssessment().getId().equals(assessment.getId()))
            .orElseThrow(AssessmentRuleException::resultadoNaoEncontrado);
        AssessmentInvite invite = inviteRepository.findByInterview(interview)
            .orElseThrow(AssessmentRuleException::resultadoNaoEncontrado);

        FeedbackReport report = interview.getStatus() == InterviewStatus.FINALIZADA
            ? interviewService.relatorio(interview)
            : null;

        log.info("[ASSESSMENT_RESULT_VIEWED] assessmentId={} interviewId={} por={}",
            assessment.getId(), interview.getId(), principal.getId());
        return new CandidateResultResponse(
            AssessmentResultResponse.from(invite),
            assessment.getTitulo(), interview.getStack(), interview.getNivel(),
            report != null ? FeedbackReportResponse.from(report) : null,
            interview.getQuestions().stream().map(QuestionWithAnswerResponse::from).toList(),
            interview.getResumeAnalysis() != null ? ResumeAnalysisResponse.from(interview.getResumeAnalysis()) : null
        );
    }

    // ----------------------------------------------------- lado candidato

    // GET /auth/assessment-invites/{token} — público: quem abre o link pode
    // ainda não ter conta. Mostra a empresa, o teste e o email do convite (pra
    // tela de cadastro já vir com ele).
    @Transactional(readOnly = true)
    public CandidateAssessmentInviteResponse conviteParaAceitar(String rawToken) {
        AssessmentInvite invite = inviteRepository.findByTokenHash(SecureTokens.hash(rawToken))
            .filter(AssessmentInvite::pendente)
            .orElseThrow(AssessmentRuleException::conviteInvalido);
        return CandidateAssessmentInviteResponse.from(invite);
    }

    // Convite vencido ou cancelado (sem aceite) fica na lista do candidato por
    // este tempo depois do fim, pra ele entender o que houve; depois some.
    static final Duration VENCIDOS_VISIVEIS_POR = Duration.ofDays(30);

    // GET /interviews/invites — convites endereçados ao email do candidato, um
    // por teste. Reconvidar cancela o convite pendente anterior, então o mesmo
    // teste pode ter vários; vale o mais relevante: o aceito (pra retomar ou ver
    // que terminou), senão o pendente, senão o mais recente dos vencidos ou
    // cancelados, enquanto estiver dentro de VENCIDOS_VISIVEIS_POR. A lista
    // segue do convite mais recente ao mais antigo.
    @Transactional(readOnly = true)
    public List<CandidateAssessmentInviteResponse> convitesDoCandidato(User principal) {
        // Sem email confirmado, a conta ainda não provou que o email é dela: não
        // mostra os testes endereçados a ele (o front mostra o aviso de confirmar).
        if (!principal.emailConfirmado()) return List.of();
        List<AssessmentInvite> todos = inviteRepository.findByEmailIgnoreCaseOrderByCriadoEmDesc(principal.getEmail());
        Map<UUID, AssessmentInvite> porTeste = new LinkedHashMap<>();
        for (AssessmentInvite invite : todos) {
            porTeste.merge(invite.getAssessment().getId(), invite,
                (atual, outro) -> relevancia(outro) > relevancia(atual) ? outro : atual);
        }
        OffsetDateTime corte = OffsetDateTime.now().minus(VENCIDOS_VISIVEIS_POR);
        return todos.stream()
            .filter(i -> porTeste.get(i.getAssessment().getId()) == i)
            .filter(i -> i.getAceitoEm() != null || i.pendente() || fimDoConvite(i).isAfter(corte))
            .map(CandidateAssessmentInviteResponse::from)
            .toList();
    }

    // Aceito > pendente > vencido/cancelado. No empate fica o primeiro visto,
    // que é o mais recente (a lista vem por criadoEm desc).
    private static int relevancia(AssessmentInvite i) {
        if (i.getAceitoEm() != null) return 2;
        return i.pendente() ? 1 : 0;
    }

    // Quando o convite deixou de valer: o cancelamento, ou a validade do teste.
    // Teste arquivado antes da validade conta até a validade (não guardamos a
    // data do arquivamento).
    private static OffsetDateTime fimDoConvite(AssessmentInvite i) {
        return i.getCanceladoEm() != null ? i.getCanceladoEm() : i.getAssessment().getExpiraEm();
    }

    // Cadastro vindo do link do teste: o token é de um convite para este email?
    // Se for, a conta nasce confirmada (ver AuthController.register).
    @Transactional(readOnly = true)
    public boolean conviteProvaEmail(String rawToken, String email) {
        if (rawToken == null || rawToken.isBlank() || email == null) return false;
        return inviteRepository.findByTokenHash(SecureTokens.hash(rawToken))
            .map(i -> i.getEmail().equalsIgnoreCase(email.trim()))
            .orElse(false);
    }

    // POST /interviews/invites/{inviteId}/accept — cria a entrevista do teste.
    // O id do convite não é segredo (aparece na página pública do link); o que
    // protege o aceite é o email da conta bater com o do convite.
    //
    // Idempotente para o próprio dono: aceitar de novo um convite já aceito
    // (duplo clique, link aberto outra vez) devolve a mesma entrevista.
    @Transactional
    public Interview aceitar(User principal, UUID inviteId) {
        return aceitar(principal, inviteId, null);
    }

    // Com o token do link (/teste/:token): ter o link prova o email, então o
    // aceite já confirma a conta. Sem o token (aba Convites), o email precisa
    // estar confirmado.
    @Transactional
    public Interview aceitar(User principal, UUID inviteId, String rawToken) {
        User candidato = userRepository.findById(principal.getId())
            .orElseThrow(AssessmentRuleException::conviteInvalido);
        AssessmentInvite invite = inviteRepository.findById(inviteId)
            .orElseThrow(AssessmentRuleException::conviteInvalido);

        if (!invite.getEmail().equalsIgnoreCase(candidato.getEmail())) {
            log.warn("[ASSESSMENT_INVITE_WRONG_ACCOUNT] inviteId={} userId={}", invite.getId(), candidato.getId());
            throw AssessmentRuleException.conviteDeOutraConta();
        }
        if (!candidato.emailConfirmado()) {
            if (rawToken == null || !SecureTokens.hash(rawToken).equals(invite.getTokenHash())) {
                throw new EmailNaoConfirmadoException();
            }
            candidato.setEmailConfirmadoEm(OffsetDateTime.now());
            candidato.setConfirmacaoTokenHash(null);
            candidato.setConfirmacaoExpiraEm(null);
            userRepository.save(candidato);
            log.info("[EMAIL_CONFIRMED_BY_INVITE] userId={} inviteId={}", candidato.getId(), invite.getId());
        }

        if (invite.getAceitoEm() != null) {
            if (invite.getInterview() != null && invite.getInterview().getUser().getId().equals(candidato.getId())) {
                return invite.getInterview();
            }
            throw AssessmentRuleException.conviteInvalido();
        }
        if (!invite.pendente()) {
            throw AssessmentRuleException.conviteInvalido();
        }

        Assessment assessment = invite.getAssessment();
        // Defesa extra contra refazer: o convite é único por email e teste, mas
        // a conta pode ter feito o teste por um convite anterior.
        if (interviewRepository.existsByUserAndAssessment(candidato, assessment)) {
            throw AssessmentRuleException.jaRealizado();
        }

        OffsetDateTime agora = OffsetDateTime.now();
        Interview interview = new Interview();
        interview.setUser(candidato);
        interview.setOrigem(OrigemEntrevista.CONVITE);
        interview.setAssessment(assessment);
        interview.setStack(assessment.getStack());
        interview.setNivel(assessment.getNivel());
        interview.setTotalPerguntas(assessment.getTotalPerguntas());
        interview.setDescricaoVaga(assessment.getDescricaoVaga());
        interview.setStatus(InterviewStatus.EM_ANDAMENTO);
        interview.setCriadoEm(agora);
        interviewRepository.save(interview);

        invite.setAceitoEm(agora);
        invite.setInterview(interview);
        inviteRepository.save(invite);

        log.info("[ASSESSMENT_INVITE_ACCEPTED] assessmentId={} inviteId={} interviewId={} userId={}",
            assessment.getId(), invite.getId(), interview.getId(), candidato.getId());
        return interview;
    }

    // ----------------------------------------------------------- auxiliares

    private Assessment daEmpresa(User principal, UUID assessmentId) {
        return daEmpresaDoMembro(companyService.comEmpresa(principal), assessmentId);
    }

    // membro: já carregado por companyService.comEmpresa (tem empresa).
    private Assessment daEmpresaDoMembro(User membro, UUID assessmentId) {
        return assessmentRepository.findById(assessmentId)
            .filter(a -> a.getCompany().getId().equals(membro.getCompany().getId()))
            .orElseThrow(AssessmentRuleException::naoEncontrado);
    }

    private static void validarPerguntasFixas(AssessmentRequest request) {
        if (request.perguntasFixas() != null && request.perguntasFixas().size() > request.totalPerguntas()) {
            throw AssessmentRuleException.perguntasFixasDemais(request.totalPerguntas());
        }
    }

    // Copia os campos editáveis. As perguntas fixas são substituídas por inteiro
    // (orphanRemoval apaga as antigas).
    private static void preencher(Assessment assessment, AssessmentRequest request) {
        assessment.setTitulo(request.titulo().trim());
        assessment.setStack(request.stack().trim());
        assessment.setNivel(request.nivel().trim());
        assessment.setTotalPerguntas(request.totalPerguntas());
        assessment.setDescricaoVaga(request.descricaoVaga() == null || request.descricaoVaga().isBlank()
            ? null : request.descricaoVaga().trim());

        assessment.getPerguntasFixas().clear();
        List<String> perguntas = request.perguntasFixas() == null ? List.of() : request.perguntasFixas();
        for (int i = 0; i < perguntas.size(); i++) {
            AssessmentQuestion q = new AssessmentQuestion();
            q.setAssessment(assessment);
            q.setOrdem(i + 1);
            q.setPergunta(perguntas.get(i).trim());
            assessment.getPerguntasFixas().add(q);
        }
    }
}
