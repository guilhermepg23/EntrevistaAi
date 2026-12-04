package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.ai.*;
import com.guilherme.entrevistaia.entity.*;
import com.guilherme.entrevistaia.exception.*;
import com.guilherme.entrevistaia.repository.AnswerRepository;
import com.guilherme.entrevistaia.repository.FeedbackReportRepository;
import com.guilherme.entrevistaia.repository.InterviewRepository;
import com.guilherme.entrevistaia.repository.QuestionRepository;
import com.guilherme.entrevistaia.repository.ResumeAnalysisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Classe central da aplicação: é aqui que a lógica de negócio de verdade
// acontece. Controllers ficam "burros" de propósito (só traduzem HTTP <-> DTO),
// e este Service é quem: valida regras (dono da entrevista, estado válido),
// coordena chamadas de IA, e persiste no banco através dos repositories.
//
// @Transactional nos métodos garante que, se algo falhar no meio (ex.: banco
// caiu depois de gerar a pergunta com IA mas antes de salvar), TUDO é
// desfeito — não fica um estado inconsistente meio-salvo no banco.
@Service
public class InterviewService {

    private static final Logger log = LoggerFactory.getLogger(InterviewService.class);

    private final InterviewRepository interviewRepository;
    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final FeedbackReportRepository reportRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final AiQuestionGenerator questionGenerator;
    private final AiAnswerEvaluator answerEvaluator;
    private final AiReportGenerator reportGenerator;
    private final ResumeTextExtractor resumeTextExtractor;
    private final AiResumeAnalyzer resumeAnalyzer;
    private final QuestionPromptBuilder questionPromptBuilder;
    private final ApplicationEventPublisher eventPublisher;

    public InterviewService(InterviewRepository interviewRepository,
                             QuestionRepository questionRepository,
                             AnswerRepository answerRepository,
                             FeedbackReportRepository reportRepository,
                             ResumeAnalysisRepository resumeAnalysisRepository,
                             AiQuestionGenerator questionGenerator,
                             AiAnswerEvaluator answerEvaluator,
                             AiReportGenerator reportGenerator,
                             ResumeTextExtractor resumeTextExtractor,
                             AiResumeAnalyzer resumeAnalyzer,
                             QuestionPromptBuilder questionPromptBuilder,
                             ApplicationEventPublisher eventPublisher) {
        this.interviewRepository = interviewRepository;
        this.questionRepository = questionRepository;
        this.answerRepository = answerRepository;
        this.reportRepository = reportRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.questionGenerator = questionGenerator;
        this.answerEvaluator = answerEvaluator;
        this.reportGenerator = reportGenerator;
        this.resumeTextExtractor = resumeTextExtractor;
        this.resumeAnalyzer = resumeAnalyzer;
        this.questionPromptBuilder = questionPromptBuilder;
        this.eventPublisher = eventPublisher;
    }

    // Chamado por POST /interviews. Só cria o "envelope" da entrevista — as
    // perguntas em si são geradas sob demanda, uma por vez, em getNextQuestion().
    @Transactional
    public Interview startInterview(User user, String stack, String nivel, int totalPerguntas,
                                     String descricaoVaga, String focoPratica) {
        return startInterview(user, TipoEntrevista.TECNICA, stack, nivel, totalPerguntas, descricaoVaga, focoPratica);
    }

    // tipo: TECNICA ou COMPORTAMENTAL (v1.4). No comportamental, stack é o
    // cargo ou a área.
    @Transactional
    public Interview startInterview(User user, TipoEntrevista tipo, String stack, String nivel, int totalPerguntas,
                                     String descricaoVaga, String focoPratica) {
        // Treino gasta IA: só com o email confirmado (v1.4, item 3).
        EmailConfirmacaoService.exigir(user);
        Interview interview = new Interview();
        interview.setUser(user);
        interview.setTipo(tipo);
        interview.setStack(stack);
        interview.setNivel(nivel);
        interview.setTotalPerguntas(totalPerguntas);
        interview.setDescricaoVaga(descricaoVaga);
        interview.setFocoPratica(focoPratica);
        interview.setStatus(InterviewStatus.EM_ANDAMENTO);
        interview.setCriadoEm(OffsetDateTime.now());
        interviewRepository.save(interview);

        log.info("[INTERVIEW_STARTED] interviewId={} userId={} tipo={} stack={} nivel={}",
            interview.getId(), user.getId(), tipo, stack, nivel);

        return interview;
    }

    // Chamado por GET /interviews/{id}/next-question. Gera E salva uma nova
    // pergunta a cada chamada — não existe "banco de perguntas" pré-criado,
    // cada uma é gerada na hora, adaptada ao histórico até então.
    @Transactional
    public Question getNextQuestion(UUID interviewId, User user) {
        // loadOwnedInterview já garante duas coisas: a entrevista existe E
        // pertence ao usuário logado (ver validateOwnership mais abaixo).
        Interview interview = loadOwnedInterview(interviewId, user);

        if (interview.getStatus() != InterviewStatus.EM_ANDAMENTO) {
            log.warn("[INTERVIEW_INVALID_STATE] interviewId={} status={} acao=getNextQuestion",
                interviewId, interview.getStatus());
            throw new InvalidInterviewStateException(interviewId, interview.getStatus().name(), "getNextQuestion");
        }

        // "Próxima ordem" = quantas perguntas já existem + 1. Não guardamos um
        // contador separado no banco — a lista de questions já É a fonte da verdade.
        int proximaOrdem = interview.getQuestions().size() + 1;

        // Guarda contra pedir mais perguntas do que o combinado no início
        // (ex.: cliente chamando /next-question repetidamente por engano).
        if (proximaOrdem > interview.getTotalPerguntas()) {
            log.info("[INTERVIEW_ALREADY_COMPLETE] interviewId={} totalPerguntas={}",
                interviewId, interview.getTotalPerguntas());
            throw new InvalidInterviewStateException(interviewId, "PERGUNTAS_ESGOTADAS", "getNextQuestion");
        }

        // Teste de empresa: as perguntas fixas do recrutador vêm primeiro, sem IA.
        String perguntaFixa = perguntaFixa(interview, proximaOrdem);
        if (perguntaFixa != null) {
            return salvarPerguntaFixa(interview, proximaOrdem, perguntaFixa);
        }

        log.info("[AI_QUESTION_REQUEST] interviewId={} ordem={}/{}",
            interviewId, proximaOrdem, interview.getTotalPerguntas());

        // Chamada de rede pra OpenAI acontece aqui (ver ai/impl/OpenAiQuestionGenerator).
        // interview inteira é passada pra IA poder olhar o histórico de perguntas
        // anteriores e ser adaptativa.
        AiQuestionResult result = questionGenerator.generate(interview, proximaOrdem);

        Question question = new Question();
        question.setInterview(interview);
        question.setOrdem(proximaOrdem);
        question.setPergunta(result.pergunta());
        question.setTopico(result.topico());
        question.setDificuldade(result.dificuldade());
        questionRepository.save(question);

        log.info("[AI_QUESTION_GENERATED] interviewId={} questionId={} topico={} dificuldade={}",
            interviewId, question.getId(), result.topico(), result.dificuldade());

        return question;
    }

    // Contexto pronto pra chamar a IA em streaming — ver prepareNextQuestionPrompt.
    // Carrega só dados primitivos (nenhuma referência a entidade JPA), de
    // propósito: é passado pra fora da transação, potencialmente pra uma
    // thread diferente (ver InterviewController.nextQuestionStream), e
    // entidades JPA não sobrevivem a isso (sessão do Hibernate fecha).
    // perguntaFixa: preenchida (e já salva) quando a próxima é uma pergunta fixa
    // de teste de empresa — aí não há IA a chamar e userPrompt vem null.
    public record NextQuestionPromptContext(int numeroAtual, String userPrompt, Question perguntaFixa,
                                            TipoEntrevista tipo) {
        public NextQuestionPromptContext(int numeroAtual, String userPrompt, Question perguntaFixa) {
            this(numeroAtual, userPrompt, perguntaFixa, TipoEntrevista.TECNICA);
        }
    }

    // Chamado por GET /interviews/{id}/next-question/stream — ETAPA 1 de 2.
    // Faz toda a leitura no banco (valida estado, monta o prompt com o
    // histórico) e devolve só texto puro. A chamada de streaming à IA em si
    // acontece DEPOIS, fora de qualquer transação (ver persistStreamedQuestion
    // pra etapa 2) — não faz sentido segurar uma transação/conexão de banco
    // aberta durante os vários segundos que um streaming pode levar.
    @Transactional
    public NextQuestionPromptContext prepareNextQuestionPrompt(UUID interviewId, User user) {
        Interview interview = loadOwnedInterview(interviewId, user);

        if (interview.getStatus() != InterviewStatus.EM_ANDAMENTO) {
            log.warn("[INTERVIEW_INVALID_STATE] interviewId={} status={} acao=prepareNextQuestionPrompt",
                interviewId, interview.getStatus());
            throw new InvalidInterviewStateException(interviewId, interview.getStatus().name(), "getNextQuestion");
        }

        int proximaOrdem = interview.getQuestions().size() + 1;
        if (proximaOrdem > interview.getTotalPerguntas()) {
            log.info("[INTERVIEW_ALREADY_COMPLETE] interviewId={} totalPerguntas={}",
                interviewId, interview.getTotalPerguntas());
            throw new InvalidInterviewStateException(interviewId, "PERGUNTAS_ESGOTADAS", "getNextQuestion");
        }

        String perguntaFixa = perguntaFixa(interview, proximaOrdem);
        if (perguntaFixa != null) {
            return new NextQuestionPromptContext(proximaOrdem, null,
                salvarPerguntaFixa(interview, proximaOrdem, perguntaFixa));
        }

        String userPrompt = questionPromptBuilder.build(interview, proximaOrdem);
        return new NextQuestionPromptContext(proximaOrdem, userPrompt, null, interview.getTipo());
    }

    // Chamado por GET /interviews/{id}/next-question/stream — ETAPA 2 de 2,
    // depois que o streaming terminou e o texto já foi todo pro candidato.
    // Re-busca a entrevista (nova transação, pode ser outra thread) e persiste
    // a pergunta gerada — mesma coisa que getNextQuestion faz no fim, só que
    // com o resultado já pronto em vez de chamar a IA aqui dentro.
    @Transactional
    public Question persistStreamedQuestion(UUID interviewId, int ordem, AiQuestionResult result) {
        Interview interview = interviewRepository.findById(interviewId)
            .orElseThrow(() -> new InterviewNotFoundException(interviewId));

        Question question = new Question();
        question.setInterview(interview);
        question.setOrdem(ordem);
        question.setPergunta(result.pergunta());
        question.setTopico(result.topico());
        question.setDificuldade(result.dificuldade());
        questionRepository.save(question);

        log.info("[AI_QUESTION_GENERATED] interviewId={} questionId={} topico={} dificuldade={} streaming=true",
            interviewId, question.getId(), result.topico(), result.dificuldade());

        return question;
    }

    // Chamado por POST /interviews/questions/{questionId}/answer. Note que
    // recebe questionId (não interviewId) — a entrevista é descoberta a partir
    // da pergunta (question.getInterview()).
    @Transactional
    public Answer submitAnswer(UUID questionId, User user, String respostaTexto) {
        return submitAnswer(questionId, user, respostaTexto, null);
    }

    // `integridade`: sinais medidos no navegador (ver SinaisIntegridade). Só são
    // guardados em teste de empresa; no treino o candidato só engana a si mesmo.
    @Transactional
    public Answer submitAnswer(UUID questionId, User user, String respostaTexto, SinaisIntegridade integridade) {
        Question question = questionRepository.findById(questionId)
            .orElseThrow(() -> new QuestionNotFoundException(questionId));

        Interview interview = question.getInterview();
        validateOwnership(interview, user);

        // Impede responder a mesma pergunta duas vezes (o que geraria duas
        // avaliações da IA pra mesma pergunta e confundiria o histórico).
        if (question.getAnswer() != null) {
            log.warn("[QUESTION_ALREADY_ANSWERED] questionId={} interviewId={}", questionId, interview.getId());
            throw new InvalidInterviewStateException(interview.getId(), "PERGUNTA_JA_RESPONDIDA", "submitAnswer");
        }

        log.info("[AI_EVALUATION_REQUEST] questionId={} interviewId={}", questionId, interview.getId());

        // Chamada de rede pra OpenAI (ver ai/impl/OpenAiAnswerEvaluator).
        AiEvaluationResult result = answerEvaluator.evaluate(question, respostaTexto);

        Answer answer = new Answer();
        answer.setQuestion(question);
        answer.setRespostaTexto(respostaTexto);
        answer.setNota(result.nota());
        answer.setResumoAvaliacao(result.resumo());
        answer.setPontosFortes(result.pontosFortes());
        answer.setGaps(result.gaps());
        answer.setNivelDominio(result.nivelDominio());
        answer.setRespostaModelo(result.respostaModelo());
        answer.setStar(new ArrayList<>(result.star() == null ? List.of() : result.star()));
        if (interview.deConvite()) answer.setIntegridade(integridade);
        answer.setCriadoEm(OffsetDateTime.now());
        answerRepository.save(answer);

        log.info("[AI_EVALUATION_COMPLETE] questionId={} interviewId={} nota={} nivelDominio={}",
            questionId, interview.getId(), result.nota(), result.nivelDominio());

        // Transição de estado da entrevista: se essa era a última pergunta
        // (ordem == totalPerguntas), a entrevista acaba de virar FINALIZADA.
        // É essa mudança de status que libera o endpoint /report (ver abaixo).
        boolean eraUltimaPergunta = question.getOrdem() >= interview.getTotalPerguntas();
        if (eraUltimaPergunta) {
            interview.setStatus(InterviewStatus.FINALIZADA);
            interview.setFinalizadoEm(OffsetDateTime.now());
            interviewRepository.save(interview);
            log.info("[INTERVIEW_FINISHED] interviewId={} totalPerguntas={}",
                interview.getId(), interview.getTotalPerguntas());
            // Teste de empresa: o relatório é gerado em segundo plano, depois do
            // commit, para a empresa já encontrar a nota no painel.
            if (interview.deConvite()) {
                eventPublisher.publishEvent(new InterviewFinishedEvent(interview.getId()));
            }
        }

        return answer;
    }

    // Chamado por POST /interviews/{id}/abandon — o candidato desistiu no meio
    // (botão "Sair da entrevista" no front, com confirmação antes de chamar
    // isso). Só faz sentido em EM_ANDAMENTO: uma entrevista já FINALIZADA ou já
    // ABANDONADA não pode ser abandonada de novo (guarda de estado igual às
    // outras transições).
    @Transactional
    public Interview abandonInterview(UUID interviewId, User user) {
        Interview interview = loadOwnedInterview(interviewId, user);

        if (interview.getStatus() != InterviewStatus.EM_ANDAMENTO) {
            log.warn("[INTERVIEW_INVALID_STATE] interviewId={} status={} acao=abandonInterview",
                interviewId, interview.getStatus());
            throw new InvalidInterviewStateException(interviewId, interview.getStatus().name(), "abandonInterview");
        }

        interview.setStatus(InterviewStatus.ABANDONADA);
        interview.setFinalizadoEm(OffsetDateTime.now());
        interviewRepository.save(interview);

        log.info("[INTERVIEW_ABANDONED] interviewId={} perguntasRespondidas={}/{}",
            interviewId, interview.getQuestions().size(), interview.getTotalPerguntas());
        // Teste de empresa: quem criou o teste é avisado, depois do commit.
        if (interview.deConvite()) {
            eventPublisher.publishEvent(new InterviewAbandonedEvent(interview.getId()));
        }

        return interview;
    }

    // Chamado por GET /interviews/{id}/report. O nome "getOrGenerate" já entrega
    // o comportamento: idempotente — a primeira chamada gera e salva o
    // relatório (chamando a IA, que custa dinheiro e tempo); chamadas seguintes
    // só devolvem o que já foi salvo, sem gastar outra chamada de IA à toa.
    @Transactional
    public FeedbackReport getOrGenerateReport(UUID interviewId, User user) {
        Interview interview = loadOwnedInterview(interviewId, user);
        exigirFeedbackVisivel(interview);
        return relatorio(interview);
    }

    // Relatório de teste de empresa, gerado logo que o candidato termina (ver
    // AssessmentReportListener) — o candidato não abre o relatório, então sem
    // isso ele só existiria quando o recrutador fosse olhar. Sem checagem de
    // dono: quem chama é o próprio sistema. Devolve null se a entrevista não
    // estiver finalizada.
    @Transactional
    public FeedbackReport gerarRelatorioDeConvite(UUID interviewId) {
        Interview interview = interviewRepository.findById(interviewId)
            .orElseThrow(() -> new InterviewNotFoundException(interviewId));
        if (!interview.deConvite() || interview.getStatus() != InterviewStatus.FINALIZADA) {
            return null;
        }
        return relatorio(interview);
    }

    // Idempotente: devolve o relatório salvo ou gera (uma chamada de IA) e salva.
    // Quem chama já conferiu o acesso. Usado também pelo painel de resultados
    // da empresa (AssessmentService.resultado).
    public FeedbackReport relatorio(Interview interview) {
        UUID interviewId = interview.getId();
        if (interview.getReport() != null) {
            return interview.getReport();
        }

        if (interview.getStatus() != InterviewStatus.FINALIZADA) {
            log.warn("[REPORT_REQUESTED_TOO_EARLY] interviewId={} status={}",
                interviewId, interview.getStatus());
            throw new InvalidInterviewStateException(interviewId, interview.getStatus().name(), "getOrGenerateReport");
        }

        log.info("[AI_REPORT_REQUEST] interviewId={} totalPerguntas={}",
            interviewId, interview.getQuestions().size());

        // Chamada de rede pra OpenAI (ver ai/impl/OpenAiReportGenerator),
        // passando a entrevista inteira pra IA ponderar a evolução do candidato.
        AiReportResult result = reportGenerator.generate(interview);

        FeedbackReport report = new FeedbackReport();
        report.setInterview(interview);
        report.setNotaGeral(result.notaGeral());
        report.setResumoExecutivo(result.resumoExecutivo());
        report.setPontosFortes(result.pontosFortes());
        report.setPontosFracos(result.pontosFracos());
        report.setSugestoesEstudo(result.sugestoesEstudo());
        report.setNivelPercebido(result.nivelPercebido());
        report.setRecomendacao(result.recomendacao());
        report.setCriadoEm(OffsetDateTime.now());
        reportRepository.save(report);
        interview.setReport(report);

        log.info("[AI_REPORT_GENERATED] interviewId={} notaGeral={} recomendacao={}",
            interviewId, result.notaGeral(), result.recomendacao());

        return report;
    }

    // Chamado por POST /interviews/{id}/resume. Upload é opcional e só faz
    // sentido antes (ou logo no início) da entrevista, pra poder influenciar
    // as perguntas geradas — mas não travamos por status aqui: o pior caso de
    // enviar tarde é só a leitura não ter chegado a tempo de mudar perguntas
    // já feitas, o que não é motivo pra bloquear o candidato.
    //
    // Idempotente feito nem por acaso, igual getOrGenerateReport: reenviar o
    // mesmo currículo (ex.: duplo clique) não gera duas chamadas de IA nem
    // duas ResumeAnalysis pra mesma entrevista.
    @Transactional
    public ResumeAnalysis analyzeResume(UUID interviewId, User user, byte[] arquivoPdf) {
        Interview interview = loadOwnedInterview(interviewId, user);

        if (interview.getResumeAnalysis() != null) {
            return interview.getResumeAnalysis();
        }

        String textoCurriculo = resumeTextExtractor.extract(arquivoPdf);

        log.info("[AI_RESUME_ANALYSIS_REQUEST] interviewId={}", interviewId);
        AiResumeResult result = resumeAnalyzer.analyze(
            textoCurriculo, interview.getStack(), interview.getNivel(), interview.getDescricaoVaga());

        ResumeAnalysis analysis = new ResumeAnalysis();
        analysis.setInterview(interview);
        analysis.setNivelPercebidoCurriculo(result.nivelPercebido());
        analysis.setResumo(result.resumo());
        analysis.setPontosFortes(result.pontosFortes());
        analysis.setGaps(result.gaps());
        analysis.setAderenciaVagaPercentual(result.aderenciaVagaPercentual());
        analysis.setPontosAderenciaVaga(result.pontosAderenciaVaga());
        analysis.setGapsVaga(result.gapsVaga());
        analysis.setCriadoEm(OffsetDateTime.now());
        resumeAnalysisRepository.save(analysis);
        interview.setResumeAnalysis(analysis);

        log.info("[AI_RESUME_ANALYSIS_COMPLETE] interviewId={} nivelPercebidoCurriculo={}",
            interviewId, result.nivelPercebido());

        return analysis;
    }

    // Chamado por GET /interviews/{id}/resume. Devolve null se o candidato não
    // enviou currículo pra essa entrevista (upload é opcional) — o controller
    // traduz isso pra 404.
    public ResumeAnalysis getResumeAnalysis(UUID interviewId, User user) {
        Interview interview = loadOwnedInterview(interviewId, user);
        exigirFeedbackVisivel(interview);
        return interview.getResumeAnalysis();
    }

    // Chamado por GET /interviews (histórico do usuário logado).
    public List<Interview> listByUser(User user) {
        return interviewRepository.findByUserOrderByCriadoEmDesc(user);
    }

    // Chamado por GET /interviews/{id} — detalhe de uma entrevista específica.
    // Existia só implicitamente via listByUser antes; ficou necessário como
    // endpoint próprio pro botão "Praticar os gaps" (ver InterviewReportPage),
    // que precisa saber stack/nível/totalPerguntas da entrevista original pra
    // montar a nova sem pedir esses dados de novo ao candidato.
    public Interview getInterview(UUID interviewId, User user) {
        return loadOwnedInterview(interviewId, user);
    }

    // Chamado por POST /interviews/{id}/share. Só entrevista FINALIZADA tem
    // relatório pra compartilhar. Idempotente: se já existe um token, devolve
    // o mesmo (reforçar o botão "Compartilhar" não invalida um link já enviado).
    @Transactional
    public String getOrCreateShareToken(UUID interviewId, User user) {
        Interview interview = loadOwnedInterview(interviewId, user);
        exigirFeedbackVisivel(interview);

        if (interview.getStatus() != InterviewStatus.FINALIZADA) {
            throw new InvalidInterviewStateException(interviewId, interview.getStatus().name(), "getOrCreateShareToken");
        }

        if (interview.getShareToken() == null) {
            interview.setShareToken(UUID.randomUUID().toString().replace("-", ""));
            interviewRepository.save(interview);
            log.info("[SHARE_LINK_CREATED] interviewId={}", interviewId);
        }

        return interview.getShareToken();
    }

    // Chamado por DELETE /interviews/{id}/share — revoga um link já enviado
    // (ex.: candidato mandou pro recrutador errado). Links antigos param de
    // funcionar imediatamente, já que a busca pública é por shareToken.
    @Transactional
    public void revokeShareToken(UUID interviewId, User user) {
        Interview interview = loadOwnedInterview(interviewId, user);
        interview.setShareToken(null);
        interviewRepository.save(interview);
        log.info("[SHARE_LINK_REVOKED] interviewId={}", interviewId);
    }

    // Chamado por GET /interviews/public/{shareToken}/report — SEM ownership
    // check de propósito (esse é o único método de todo o service que não
    // exige User; é isso que torna o link acessível sem login).
    public FeedbackReport getReportByShareToken(String shareToken) {
        Interview interview = interviewRepository.findByShareToken(shareToken)
            .orElseThrow(ShareLinkNotFoundException::new);
        if (interview.getReport() == null) {
            throw new ShareLinkNotFoundException();
        }
        return interview.getReport();
    }

    // Chamado por GET /interviews/{id}/transcript. Devolve todas as perguntas
    // da entrevista (já em ordem, ver @OrderBy em Interview.questions), cada
    // uma com sua resposta se já existir — é o que permite ao candidato revisar
    // a entrevista inteira, não só o resumo do relatório final. Funciona tanto
    // pra entrevista FINALIZADA quanto EM_ANDAMENTO (não há motivo pra travar
    // isso só numa finalizada).
    public List<Question> getTranscript(UUID interviewId, User user) {
        Interview interview = loadOwnedInterview(interviewId, user);
        return interview.getQuestions();
    }

    // Pergunta fixa do teste de empresa para esta posição, ou null (treino, ou
    // as fixas já acabaram e a vez é da IA).
    private String perguntaFixa(Interview interview, int ordem) {
        if (interview.getAssessment() == null) {
            return null;
        }
        return interview.getAssessment().getPerguntasFixas().stream()
            .filter(p -> p.getOrdem() == ordem)
            .map(AssessmentQuestion::getPergunta)
            .findFirst()
            .orElse(null);
    }

    // Pergunta fixa não passa pela IA, então não tem tópico nem dificuldade
    // escolhidos por ela: vai como "Pergunta da empresa", intermediária.
    private Question salvarPerguntaFixa(Interview interview, int ordem, String texto) {
        Question question = new Question();
        question.setInterview(interview);
        question.setOrdem(ordem);
        question.setPergunta(texto);
        question.setTopico("Pergunta da empresa");
        question.setDificuldade(Dificuldade.INTERMEDIARIO);
        questionRepository.save(question);
        interview.getQuestions().add(question);

        log.info("[FIXED_QUESTION_ASKED] interviewId={} questionId={} ordem={}",
            interview.getId(), question.getId(), ordem);
        return question;
    }

    // Teste de empresa (origem CONVITE): o candidato faz a entrevista, mas o
    // resultado — relatório, leitura do currículo, link público — é só da empresa.
    private void exigirFeedbackVisivel(Interview interview) {
        if (interview.deConvite()) {
            log.info("[INTERVIEW_FEEDBACK_HIDDEN] interviewId={}", interview.getId());
            throw AssessmentRuleException.feedbackOculto();
        }
    }

    // Helper usado por getNextQuestion/getOrGenerateReport: busca a entrevista
    // por id (404 se não existir) E já confere que pertence ao usuário logado
    // (403 se não for dono) — as duas checagens mais comuns, num lugar só.
    private Interview loadOwnedInterview(UUID interviewId, User user) {
        Interview interview = interviewRepository.findById(interviewId)
            .orElseThrow(() -> new InterviewNotFoundException(interviewId));
        validateOwnership(interview, user);
        return interview;
    }

    // Regra de segurança central do domínio: um usuário só pode ver/interagir
    // com as PRÓPRIAS entrevistas. Isso é checado aqui (na camada de negócio),
    // não no controller nem no banco — mesmo que alguém adivinhe o UUID de uma
    // entrevista de outra pessoa, essa checagem barra o acesso.
    private void validateOwnership(Interview interview, User user) {
        if (!interview.getUser().getId().equals(user.getId())) {
            log.warn("[INTERVIEW_ACCESS_DENIED] interviewId={} ownerId={} requesterId={}",
                interview.getId(), interview.getUser().getId(), user.getId());
            throw new InterviewAccessDeniedException(interview.getId());
        }
    }
}
