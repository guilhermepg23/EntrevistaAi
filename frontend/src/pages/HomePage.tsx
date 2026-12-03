import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { interviewApi } from '../api/interviewApi';
import { ErroCarga } from '../components/ErroCarga';
import { EvolucaoNotas } from '../components/EvolucaoNotas';
import { PontosFracosRecorrentes } from '../components/PontosFracosRecorrentes';
import { MetaESequencia } from '../components/MetaESequencia';
import { Carregando, HintServidor } from '../components/HintServidor';
import { conviteEmAberto } from './CandidateInvitesPage';
import type { Interview, TipoEntrevista } from '../types/interview';

const statusLabel: Record<Interview['status'], string> = {
  EM_ANDAMENTO: 'Em andamento',
  FINALIZADA: 'Finalizada',
  ABANDONADA: 'Abandonada',
};

const TIPOS: { valor: TipoEntrevista; titulo: string; descricao: string }[] = [
  { valor: 'TECNICA', titulo: 'Técnica', descricao: 'Perguntas sobre a tecnologia que você usa.' },
  {
    valor: 'COMPORTAMENTAL',
    titulo: 'Comportamental',
    descricao: '"Conte uma situação em que..." com feedback pelo método STAR.',
  },
];

// Estado vazio de "Treinos anteriores": os 3 passos de um treino.
function ComoFunciona() {
  return (
    <div className="como-funciona-treino">
      <p className="como-funciona-treino-titulo">Como funciona</p>
      <ol>
        <li><span><strong>Escolha o tipo e a stack</strong> em Nova entrevista.</span></li>
        <li><span><strong>Responda as perguntas</strong> por texto ou por voz.</span></li>
        <li><span><strong>Receba feedback</strong> e acompanhe sua evolução aqui.</span></li>
      </ol>
    </div>
  );
}

export function HomePage() {
  const [tipo, setTipo] = useState<TipoEntrevista>('TECNICA');
  const [stack, setStack] = useState('');
  const [nivel, setNivel] = useState('junior');
  const [totalPerguntas, setTotalPerguntas] = useState(8);
  const [descricaoVaga, setDescricaoVaga] = useState('');
  const [curriculo, setCurriculo] = useState<File | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [criando, setCriando] = useState(false);
  const [etapaCriacao, setEtapaCriacao] = useState<'entrevista' | 'curriculo' | null>(null);

  const [historico, setHistorico] = useState<Interview[]>([]);
  const [carregandoHistorico, setCarregandoHistorico] = useState(true);
  const [erroHistorico, setErroHistorico] = useState<string | null>(null);
  const [tentativaHistorico, setTentativaHistorico] = useState(0);
  const [convitesEmAberto, setConvitesEmAberto] = useState(0);

  const navigate = useNavigate();

  useEffect(() => {
    setErroHistorico(null);
    setCarregandoHistorico(true);
    interviewApi.history()
      // Testes de empresa ficam na aba Convites; aqui só os treinos.
      .then(lista => setHistorico(lista.filter(i => i.origem !== 'CONVITE')))
      // Falha aqui não bloqueia o formulário, mas não pode parecer lista vazia.
      .catch(err => setErroHistorico(err instanceof Error ? err.message : 'Erro ao carregar os treinos'))
      .finally(() => setCarregandoHistorico(false));
  }, [tentativaHistorico]);

  useEffect(() => {
    interviewApi.assessmentInvites()
      .then(lista => setConvitesEmAberto(lista.filter(conviteEmAberto).length))
      .catch(() => { /* sem a lista, o aviso só não aparece */ });
  }, []);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setErro(null);
    setCriando(true);
    setEtapaCriacao('entrevista');
    try {
      const interview = await interviewApi.start(
        stack.trim(), nivel, totalPerguntas, descricaoVaga.trim() || null, null, tipo);

      if (curriculo) {
        setEtapaCriacao('curriculo');
        // Falha no upload do currículo não deve travar a entrevista — é um
        // extra opcional, o candidato pode simplesmente seguir sem ele.
        await interviewApi.uploadResume(interview.id, curriculo).catch(() => {});
      }

      navigate(`/interview/${interview.id}`);
    } catch (err) {
      setErro(err instanceof Error ? err.message : 'Erro ao iniciar entrevista');
      setCriando(false);
      setEtapaCriacao(null);
    }
  }

  return (
    <div className="home-page">
      {convitesEmAberto > 0 && (
        <Link to="/convites" className="aviso-convites">
          <span>
            <strong>{convitesEmAberto === 1 ? 'Você tem 1 convite' : `Você tem ${convitesEmAberto} convites`}</strong>
            {' '}de empresa para fazer.
          </span>
          <span className="aviso-convites-acao">Ver convites →</span>
        </Link>
      )}

      {!carregandoHistorico && !erroHistorico && <MetaESequencia treinos={historico} />}

      <section className="start-interview">
        <h1>Nova entrevista</h1>
        <form onSubmit={handleSubmit}>
          {erro && <p className="erro" role="alert">{erro}</p>}
          <fieldset className="tipo-treino">
            <legend>Tipo de entrevista</legend>
            {TIPOS.map(opcao => (
              <label key={opcao.valor} className="tipo-treino-opcao">
                <input
                  type="radio"
                  name="tipo"
                  value={opcao.valor}
                  checked={tipo === opcao.valor}
                  onChange={() => setTipo(opcao.valor)}
                />
                <span className="tipo-treino-titulo">{opcao.titulo}</span>
                <span className="tipo-treino-descricao">{opcao.descricao}</span>
              </label>
            ))}
          </fieldset>
          <div className="form-linha form-linha-stack">
            <label>
              {tipo === 'COMPORTAMENTAL' ? 'Cargo ou área' : 'Stack'}
              {tipo === 'COMPORTAMENTAL' && (
                <span className="curriculo-hint">
                  Conte situações reais em Situação, Tarefa, Ação e Resultado. A IA diz qual parte ficou clara, fraca ou faltou.
                </span>
              )}
              <input
                type="text"
                value={stack}
                onChange={e => setStack(e.target.value)}
                placeholder={tipo === 'COMPORTAMENTAL'
                  ? 'Ex: Desenvolvedor back-end, Analista de dados...'
                  : 'Ex: Java, React, Python...'}
                required
              />
            </label>
            <label>
              Nível
              <select value={nivel} onChange={e => setNivel(e.target.value)}>
                <option value="junior">Júnior</option>
                <option value="pleno">Pleno</option>
                <option value="senior">Sênior</option>
              </select>
            </label>
          </div>
          <label>
            Quantidade de perguntas ({totalPerguntas})
            <input
              type="range"
              min={5}
              max={15}
              value={totalPerguntas}
              onChange={e => setTotalPerguntas(Number(e.target.value))}
            />
          </label>
          <div className="form-linha form-linha-extras">
            <label>
              Descrição da vaga (opcional)
              <span className="curriculo-hint">
                Cole a vaga pra guiar as perguntas — e, se enviar currículo, comparar sua aderência a ela
              </span>
              <textarea
                value={descricaoVaga}
                onChange={e => setDescricaoVaga(e.target.value)}
                placeholder="Cole aqui os requisitos da vaga..."
                rows={4}
              />
            </label>
            <label>
              Currículo (PDF, opcional)
              <span className="curriculo-hint">
                A IA lê seu currículo e ajusta as perguntas pra confirmar o que foi declarado
              </span>
              <input
                type="file"
                accept="application/pdf"
                onChange={e => setCurriculo(e.target.files?.[0] ?? null)}
              />
            </label>
          </div>
          <button type="submit" disabled={criando}>
            {etapaCriacao === 'curriculo' ? 'Analisando currículo...' : criando ? 'Iniciando...' : 'Começar entrevista'}
          </button>
          <HintServidor ativo={etapaCriacao === 'entrevista'} />
        </form>
        <p className="start-interview-alt">
          Só quer um retorno sobre o currículo? <Link to="/curriculo">Analisar currículo sem entrevista</Link>
        </p>
      </section>

      <section className="historico home-lateral">
        <h2>Treinos anteriores</h2>
        {carregandoHistorico && <Carregando texto="Carregando..." />}
        {erroHistorico && (
          <ErroCarga mensagem={erroHistorico} onTentar={() => setTentativaHistorico(t => t + 1)} />
        )}
        {!carregandoHistorico && !erroHistorico && historico.length === 0 && <ComoFunciona />}
        {!carregandoHistorico && !erroHistorico && (
          <>
            <EvolucaoNotas treinos={historico} onAbrir={id => navigate(`/interview/${id}/report`)} />
            <PontosFracosRecorrentes treinos={historico} onComecar={id => navigate(`/interview/${id}`)} />
          </>
        )}
        <ul className="historico-lista">
          {historico.map(interview => (
            <li key={interview.id}>
              <button
                className="historico-item"
                disabled={interview.status === 'ABANDONADA'}
                onClick={() =>
                  navigate(
                    interview.status === 'FINALIZADA'
                      ? `/interview/${interview.id}/report`
                      : `/interview/${interview.id}`
                  )
                }
              >
                <span className="historico-item-row">
                  <span className="historico-stack">
                    {interview.stack} · {interview.nivel}
                    {interview.tipo === 'COMPORTAMENTAL' && <span className="historico-tipo">Comportamental</span>}
                  </span>
                  <span className={`historico-status status-${interview.status.toLowerCase()}`}>
                    {statusLabel[interview.status]}
                  </span>
                </span>
                <span className="historico-progress-track">
                  <span
                    className="historico-progress-fill"
                    style={{ width: `${(interview.perguntasRespondidas / interview.totalPerguntas) * 100}%` }}
                  />
                </span>
                <span className="historico-item-row">
                  <span className="historico-progresso">
                    {interview.perguntasRespondidas}/{interview.totalPerguntas} perguntas
                  </span>
                  {interview.notaGeral != null ? (
                    <span className="historico-nota">Nota {interview.notaGeral}/10</span>
                  ) : interview.status === 'FINALIZADA' && (
                    <span className="historico-progresso">Abra o relatório para ver a nota</span>
                  )}
                </span>
              </button>
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}
