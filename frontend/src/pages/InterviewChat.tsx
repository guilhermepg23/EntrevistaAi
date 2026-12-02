import { useEffect, useRef, useState } from 'react';
import { useInterview } from '../hooks/useInterview';
import { interviewApi } from '../api/interviewApi';
import type { Interview, ResumeAnalysis } from '../types/interview';
import { nivelPercebidoLabel } from '../labels';
import { ChatBubble, IaAvatar } from '../components/ChatBubble';
import { AnswerInput } from '../components/AnswerInput';
import { LoadingIndicator } from '../components/LoadingIndicator';
import { propsMarca } from '../lib/cor';
import { LogoEmpresa } from '../components/LogoEmpresa';
import { definirLerAutomaticamente, falar, lerAutomaticamente, pararFala, vozSuportada } from '../lib/voz';

export function InterviewChat({
  interviewId,
  onFinished,
  onExit,
}: {
  interviewId: string;
  onFinished: () => void;
  onExit: () => void;
}) {
  const {
    chatItems, currentQuestion, status, errorMessage, streamingQuestionText, initialize, submitAnswer, retry,
  } = useInterview(interviewId);
  const [interview, setInterview] = useState<Interview | null>(null);
  const [resumeAnalysis, setResumeAnalysis] = useState<ResumeAnalysis | null>(null);
  const [confirmandoSaida, setConfirmandoSaida] = useState(false);
  const [saindo, setSaindo] = useState(false);
  const [lerEmVoz, setLerEmVoz] = useState(lerAutomaticamente);

  // Mantém o fim da conversa visível: quando entra uma bolha nova, muda o
  // status (avaliando / carregando) ou chega mais texto do streaming, rola até
  // a âncora no fim da lista — senão a pergunta nova aparecia escondida atrás
  // do campo de resposta fixo no rodapé.
  const fimDaConversa = useRef<HTMLDivElement>(null);
  useEffect(() => {
    fimDaConversa.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [chatItems.length, status, streamingQuestionText]);

  // Guarda por interviewId (não um simples useRef<boolean>) — initialize() faz
  // uma chamada de rede que gera e persiste uma pergunta nova a cada execução
  // (getNextQuestion não é idempotente, ver InterviewService), e o StrictMode
  // do React roda todo useEffect duas vezes em desenvolvimento. Sem essa trava,
  // a segunda execução chamava initialize() de novo antes da primeira
  // terminar, gerando DUAS perguntas em paralelo logo no início da entrevista.
  const inicializadoParaId = useRef<string | null>(null);
  useEffect(() => {
    if (inicializadoParaId.current === interviewId) return;
    inicializadoParaId.current = interviewId;
    initialize();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [interviewId]);

  // A origem decide o modo do chat: num teste de empresa (CONVITE) não há
  // avaliação nem leitura do currículo pro candidato — o backend responderia
  // 403 INTERVIEW_FEEDBACK_HIDDEN, então nem pede o currículo.
  useEffect(() => {
    let ativo = true;
    interviewApi.get(interviewId)
      .then(dados => {
        if (!ativo) return;
        setInterview(dados);
        if (dados.origem === 'CONVITE') return;
        // null quando o candidato não enviou currículo — não é erro, só não tem o que mostrar.
        interviewApi.getResume(interviewId).then(r => { if (ativo) setResumeAnalysis(r); }).catch(() => {});
      })
      .catch(() => {});
    return () => { ativo = false; };
  }, [interviewId]);

  const testeEmpresa = interview?.origem === 'CONVITE';

  // Leitura automática: cada pergunta nova é lida uma vez, quando fica pronta
  // para resposta. Retomar uma entrevista lê a pergunta pendente.
  const lidaEmVoz = useRef<string | null>(null);
  useEffect(() => {
    if (!lerEmVoz || status !== 'waiting-answer' || !currentQuestion) return;
    if (lidaEmVoz.current === currentQuestion.id) return;
    lidaEmVoz.current = currentQuestion.id;
    falar(currentQuestion.id, currentQuestion.pergunta);
  }, [lerEmVoz, status, currentQuestion]);

  // Sair da tela corta a leitura no meio.
  useEffect(() => () => pararFala(), []);

  function alternarLeitura(ligado: boolean) {
    setLerEmVoz(ligado);
    definirLerAutomaticamente(ligado);
    if (!ligado) pararFala();
  }

  // Não navega pro relatório sozinho quando a última pergunta termina de ser
  // avaliada — o candidato só via o feedback por uma fração de segundo antes
  // do redirect. Em vez disso mostra o feedback normalmente e deixa o
  // candidato decidir quando seguir (botão abaixo).

  async function confirmarSaida() {
    setSaindo(true);
    try {
      await interviewApi.abandon(interviewId);
    } catch {
      // Mesmo se marcar como abandonada falhar (ex.: sessão caiu bem nessa
      // hora), o candidato ainda quer sair — não faz sentido prendê-lo na
      // tela por causa disso.
    }
    onExit();
  }

  return (
    <div className="interview-chat">
      {status !== 'finished' && (
        <div className="interview-toolbar">
          {vozSuportada() && !confirmandoSaida && (
            <label className="ler-em-voz">
              <input type="checkbox" checked={lerEmVoz} onChange={e => alternarLeitura(e.target.checked)} />
              Ler as perguntas em voz alta
            </label>
          )}
          {confirmandoSaida ? (
            <div className="confirmar-saida">
              <span>
                {testeEmpresa
                  ? 'Sair agora encerra o teste: a empresa recebe só o que você já respondeu, e testes de empresa não podem ser retomados nem refeitos.'
                  : 'Sair agora abandona a entrevista: seu progresso não entra em nenhum relatório e não dá pra retomar depois. Se começar de novo, as perguntas serão outras.'}
              </span>
              <div className="confirmar-saida-botoes">
                <button
                  type="button"
                  className="botao-secundario"
                  onClick={() => setConfirmandoSaida(false)}
                  disabled={saindo}
                >
                  Cancelar
                </button>
                <button type="button" className="botao-perigo" onClick={confirmarSaida} disabled={saindo}>
                  {saindo ? 'Saindo...' : testeEmpresa ? 'Sim, encerrar o teste' : 'Sim, sair da entrevista'}
                </button>
              </div>
            </div>
          ) : (
            <button type="button" className="botao-secundario sair-entrevista" onClick={() => setConfirmandoSaida(true)}>
              {testeEmpresa ? 'Sair do teste' : 'Sair da entrevista'}
            </button>
          )}
        </div>
      )}

      {testeEmpresa && (
        <div {...propsMarca(interview?.corMarcaEmpresa, 'teste-empresa-banner')}>
          <span className="teste-empresa-banner-rotulo">
            <LogoEmpresa logoId={interview?.logoEmpresaId} nome={interview?.nomeEmpresa ?? 'empresa'} tamanho="pequena" />
            Teste de {interview?.nomeEmpresa ?? 'empresa'}
          </span>
          {interview?.tituloTeste && <strong>{interview.tituloTeste}</strong>}
          <p>
            Suas respostas vão direto para a empresa. Neste teste você não vê nota nem
            avaliação, e ele não pode ser refeito. Colar texto está desativado, e a empresa
            vê quantas vezes você saiu desta aba durante cada resposta.
          </p>
        </div>
      )}

      {resumeAnalysis && (
        <div className="resume-banner">
          <div className="resume-banner-header">
            <span>Leitura do currículo</span>
            <span className="nivel-percebido-curriculo">
              {nivelPercebidoLabel[resumeAnalysis.nivelPercebidoCurriculo]}
            </span>
          </div>
          <p>{resumeAnalysis.resumo}</p>
          {resumeAnalysis.aderenciaVagaPercentual !== null && (
            <p className="resume-banner-aderencia">
              Aderência à vaga: <strong>{resumeAnalysis.aderenciaVagaPercentual}%</strong>
            </p>
          )}
        </div>
      )}

      <div className="chat-history">
        {chatItems.map((item, idx) => (
          <ChatBubble key={idx} item={item} />
        ))}
        {status === 'evaluating' && <LoadingIndicator phase="evaluating" />}
        {status === 'loading-question' && (
          streamingQuestionText ? (
            <div className="chat-bubble bubble-ia">
              <IaAvatar />
              <div className="bubble-content">
                <p>
                  {streamingQuestionText}
                  <span className="streaming-cursor" aria-hidden="true" />
                </p>
              </div>
            </div>
          ) : (
            <LoadingIndicator phase="loading-question" />
          )
        )}
        {status === 'error' && (
          <div className="error-banner" role="alert">
            {errorMessage} — <button onClick={retry}>Tentar novamente</button>
          </div>
        )}
        <div ref={fimDaConversa} aria-hidden="true" />
      </div>

      {status === 'finished' && testeEmpresa ? (
        <div className="teste-concluido" role="status">
          <p>
            <strong>Teste concluído.</strong> Suas respostas foram enviadas
            para {interview?.nomeEmpresa ?? 'a empresa'}, que vai entrar em contato com o resultado.
          </p>
          <button className="ver-relatorio" onClick={onExit}>Voltar ao início</button>
        </div>
      ) : status === 'finished' ? (
        <button className="ver-relatorio" onClick={onFinished}>
          Ver relatório completo
        </button>
      ) : (
        <AnswerInput
          key={currentQuestion?.id}
          questionId={currentQuestion?.id}
          disabled={status !== 'waiting-answer'}
          protegido={testeEmpresa}
          onSubmit={submitAnswer}
        />
      )}
    </div>
  );
}
