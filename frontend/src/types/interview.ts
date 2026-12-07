// Union types espelham exatamente os enums Java serializados via .name()
// (ver QuestionResponse/AnswerResponse/FeedbackReportResponse no backend) —
// sempre maiúsculas, nunca traduzidas aqui. Rótulos amigáveis ficam nos
// componentes de apresentação (ver labels.ts), não nos tipos.
export type Dificuldade = 'BASICO' | 'INTERMEDIARIO' | 'AVANCADO';
export type NivelDominio = 'SEM_CONHECIMENTO' | 'BASICO' | 'INTERMEDIARIO' | 'AVANCADO';
export type NivelPercebido = 'JUNIOR' | 'PLENO' | 'SENIOR';
export type Recomendacao = 'APROVADO' | 'APROVADO_COM_RESSALVAS' | 'NAO_APROVADO';
export type InterviewStatus = 'EM_ANDAMENTO' | 'FINALIZADA' | 'ABANDONADA';
export type VeredictoCurriculo = 'RUIM' | 'REGULAR' | 'BOM' | 'EXCELENTE';
// Tipo da conta, escolhido no cadastro (ver TipoConta no backend). Decide o
// conjunto de telas: candidato treina/faz testes, recrutador cria testes.
export type TipoConta = 'CANDIDATO' | 'RECRUTADOR';
// Tipo do treino (v1.4): técnico (sobre a stack) ou comportamental (método
// STAR; aí `stack` guarda o cargo ou a área).
export type TipoEntrevista = 'TECNICA' | 'COMPORTAMENTAL';
export type EtapaStar = 'SITUACAO' | 'TAREFA' | 'ACAO' | 'RESULTADO';
export type StatusEtapaStar = 'CLARA' | 'FRACA' | 'AUSENTE';

// Avaliação de uma etapa STAR numa resposta de treino comportamental.
export interface StarEtapa {
  etapa: EtapaStar;
  status: StatusEtapaStar;
  comentario: string | null;
}

export interface Question {
  id: string;
  interviewId: string;
  ordem: number;
  pergunta: string;
  topico: string;
  dificuldade: Dificuldade;
}

export interface AnswerFeedback {
  id: string;
  questionId: string;
  nota: number;
  resumo: string;
  pontosFortes: string[];
  gaps: string[];
  nivelDominio: NivelDominio;
  respostaModelo: string | null;
  // As 4 etapas STAR, em ordem, num treino comportamental; vazia no técnico.
  // Respostas antigas não trazem o campo.
  star?: StarEtapa[];
  interviewFinalizada: boolean;
}

// O que POST /interviews/questions/{id}/answer devolve. Num teste de empresa
// (feedbackOculto) a avaliação fica só com a empresa: nota e o resto vêm null,
// e o chat mostra só "Resposta enviada" (ver useInterview/ChatBubble).
export type AnswerSubmission =
  | (AnswerFeedback & { feedbackOculto?: false })
  | {
      id: string;
      questionId: string;
      nota: null;
      interviewFinalizada: boolean;
      feedbackOculto: true;
    };

export interface FeedbackReport {
  notaGeral: number;
  resumoExecutivo: string;
  pontosFortes: string[];
  pontosFracos: string[];
  sugestoesEstudo: string[];
  nivelPercebido: NivelPercebido;
  recomendacao: Recomendacao;
}

export interface Interview {
  id: string;
  stack: string;
  nivel: string;
  status: InterviewStatus;
  totalPerguntas: number;
  perguntasRespondidas: number;
  criadoEm: string;
  // TREINO = o candidato criou; CONVITE = teste de empresa (feedback oculto).
  // Respostas antigas (antes da v1.1) não trazem o campo: são treino.
  origem?: OrigemEntrevista;
  // Só num CONVITE.
  nomeEmpresa?: string | null;
  tituloTeste?: string | null;
  logoEmpresaId?: string | null;
  corMarcaEmpresa?: string | null;
  finalizadoEm?: string | null;
  // Nota geral do relatório (0 a 10). Só num treino que já tem relatório:
  // ele é gerado quando o candidato o abre. Num CONVITE é sempre null.
  notaGeral?: number | null;
  // Respostas antigas não trazem o campo: são técnicas.
  tipo?: TipoEntrevista;
}

export type OrigemEntrevista = 'TREINO' | 'CONVITE';

// GET /interviews/pontos-fracos (v1.3, ideia 2): temas que se repetem nos
// pontos fracos dos últimos treinos (até 10), agrupados pela IA.
export interface TemaRecorrente {
  tema: string;
  descricao: string;
  ocorrencias: number;
  interviewIds: string[];
}

export interface PontosFracosRecorrentes {
  treinosAnalisados: number;
  temas: TemaRecorrente[];
  // null quando nenhum tema se repete.
  proximoTreino: { stack: string; nivel: string; totalPerguntas: number; focoPratica: string } | null;
}

// Item de GET /interviews/{id}/transcript — pergunta + resposta (se já
// respondida) num só objeto, usado pra revisar a entrevista inteira na tela
// de relatório (ver InterviewReportPage).
export interface TranscriptItem {
  id: string;
  interviewId: string;
  ordem: number;
  pergunta: string;
  topico: string;
  dificuldade: Dificuldade;
  respostaTexto: string | null;
  nota: number | null;
  resumo: string | null;
  pontosFortes: string[];
  gaps: string[];
  nivelDominio: NivelDominio | null;
  respostaModelo: string | null;
  star?: StarEtapa[];
  // Só no resultado de teste de empresa, para o recrutador; null quando não medido.
  integridade?: SinaisIntegridade | null;
}

// Devolvido por POST e GET /interviews/{id}/resume — leitura do currículo
// enviado pelo candidato ao iniciar a entrevista (upload é opcional).
// nivelPercebidoCurriculo usa o MESMO enum de FeedbackReport.nivelPercebido de
// propósito: dá pra comparar os dois lado a lado no relatório final.
export interface ResumeAnalysis {
  id: string;
  interviewId: string;
  nivelPercebidoCurriculo: NivelPercebido;
  resumo: string;
  pontosFortes: string[];
  gaps: string[];
  // null/vazios quando a entrevista não tinha descrição de vaga.
  aderenciaVagaPercentual: number | null;
  pontosAderenciaVaga: string[];
  gapsVaga: string[];
}

// Devolvido por POST /resume-reviews (análise recém-feita) e por cada item de
// GET /resume-reviews (histórico). Análise de currículo AVULSA — sem entrevista
// nem vaga de contexto: só nota, veredito e melhorias acionáveis.
export interface ResumeReview {
  id: string;
  nota: number;
  veredito: VeredictoCurriculo;
  resumo: string;
  pontosFortes: string[];
  melhorias: string[];
  criadoEm: string;
}

// Devolvido por GET /interviews/public/{shareToken}/report — versão enxuta
// do relatório, sem autenticação, pra quem recebe o link compartilhado.
export interface PublicReport {
  stack: string;
  nivel: string;
  notaGeral: number;
  resumoExecutivo: string;
  pontosFortes: string[];
  pontosFracos: string[];
  sugestoesEstudo: string[];
  nivelPercebido: NivelPercebido;
  recomendacao: Recomendacao;
  tipo?: TipoEntrevista;
}

export interface AuthResponse {
  token: string;
  nome: string;
  tipo: TipoConta;
  // false logo depois do cadastro comum, até a pessoa abrir o link do email.
  emailConfirmado: boolean;
}

// Devolvido por GET/PATCH /account — dados da conta do usuário logado.
// cpfMascarado vem como 123.***.***-09 (ou null pra contas antigas sem CPF);
// criadoEm é null pra contas anteriores à coluna.
export interface AccountDetails {
  nome: string;
  email: string;
  cpfMascarado: string | null;
  criadoEm: string | null;
  tipo: TipoConta;
  // Só recrutador: a empresa e o papel nela (null se candidato ou sem empresa).
  // Os dados da empresa (CNPJ etc.) vêm de GET /company.
  nomeEmpresa: string | null;
  papelEmpresa: PapelEmpresa | null;
  // Foto do recrutador (GET /images/{id}); null sem foto ou se candidato.
  fotoId?: string | null;
  // false até abrir o link do email de confirmação (v1.4, item 3).
  emailConfirmado?: boolean;
  // true enquanto a conta não aceitou a versão atual dos Termos e da Política
  // de privacidade (LGPD). Ausente (backend antigo) = em dia.
  termosPendentes?: boolean;
}

// ---------------------------------------------------------- modo empresa

// Papel do recrutador na empresa (ver PapelEmpresa no backend). ADMIN gerencia
// a equipe e os dados da empresa; pode haver vários.
export type PapelEmpresa = 'ADMIN' | 'RECRUTADOR';

// GET /company
export interface Company {
  id: string;
  nome: string;
  cnpj: string | null;
  // Texto sobre a empresa que o candidato vê no convite do teste.
  descricao: string | null;
  criadoEm: string | null;
  meuPapel: PapelEmpresa;
  totalMembros: number;
  // Logo (GET /images/{id}); null sem logo. Respostas antigas não trazem o campo.
  logoId?: string | null;
  perfil?: PerfilEmpresa;
  // Cor da marca ("#rrggbb"), usada nas telas do candidato; null sem cor.
  corMarca?: string | null;
}

export type TamanhoEmpresa = 'ATE_10' | 'DE_11_A_50' | 'DE_51_A_200' | 'DE_201_A_1000' | 'MAIS_DE_1000';

// Perfil público da empresa (v1.2): o candidato vê no convite. Tudo opcional.
export interface PerfilEmpresa {
  site: string | null;
  setor: string | null;
  tamanho: TamanhoEmpresa | null;
  cidade: string | null;
}

// GET /company/members — `voce` marca a linha do próprio usuário logado.
export interface TeamMember {
  id: string;
  nome: string;
  email: string;
  papel: PapelEmpresa;
  criadoEm: string | null;
  voce: boolean;
  fotoId?: string | null;
}

// Convite pendente (GET /company/invites). Sem o link: só existe na criação.
export interface TeamInvite {
  id: string;
  email: string;
  criadoEm: string;
  expiraEm: string;
  convidadoPor: string | null;
}

// POST /company/invites — o link aparece só aqui. emailEnviado=false quando o
// servidor não tem SMTP: aí o link precisa ser copiado e mandado à mão.
export interface CreatedTeamInvite {
  convite: TeamInvite;
  link: string;
  emailEnviado: boolean;
}

// GET /auth/team-invites/{token} — público, pra tela de aceitar o convite.
export interface PublicTeamInvite {
  email: string;
  nomeEmpresa: string;
  convidadoPor: string | null;
  expiraEm: string;
  logoId?: string | null;
}

// ------------------------------------------- testes de empresa (etapa 3)

export type AssessmentStatus = 'ATIVO' | 'ARQUIVADO';
// EXPIRADO = o teste venceu ou foi arquivado antes do aceite.
export type AssessmentInviteStatus = 'PENDENTE' | 'ACEITO' | 'CANCELADO' | 'EXPIRADO';

// GET /assessments e GET /assessments/{id}. aberto = ativo e dentro da
// validade; editavel = aberto e nenhum candidato começou (senão 409
// ASSESSMENT_LOCKED). Os contadores vêm dos convites.
export interface Assessment {
  id: string;
  titulo: string;
  stack: string;
  nivel: string;
  totalPerguntas: number;
  descricaoVaga: string | null;
  perguntasFixas: string[];
  status: AssessmentStatus;
  aberto: boolean;
  editavel: boolean;
  criadoEm: string;
  expiraEm: string;
  criadoPor: string | null;
  convitesPendentes: number;
  iniciados: number;
  finalizados: number;
  // Quem está vendo criou o teste: só essa pessoa liga ou desliga o aviso.
  criadoPorMim?: boolean;
  // Email a quem criou o teste quando um candidato termina.
  avisarConclusao?: boolean;
}

// Corpo de POST /assessments e PUT /assessments/{id}.
export interface AssessmentInput {
  titulo: string;
  stack: string;
  nivel: string;
  totalPerguntas: number;
  descricaoVaga: string | null;
  perguntasFixas: string[];
}

// Convite de candidato, como o recrutador vê (GET /assessments/{id}/invites).
// interviewId/interviewStatus aparecem depois do aceite.
export interface AssessmentInvite {
  id: string;
  email: string;
  status: AssessmentInviteStatus;
  criadoEm: string;
  aceitoEm: string | null;
  convidadoPor: string | null;
  interviewId: string | null;
  interviewStatus: InterviewStatus | null;
}

// Linha do painel de resultados (GET /assessments/{id}/results): um candidato
// que aceitou o convite. Nota, recomendação e nível vêm do relatório e ficam
// null enquanto ele não existe (em andamento, desistiu, ou ainda gerando).
export interface AssessmentResult {
  interviewId: string;
  inviteId: string;
  nome: string;
  email: string;
  status: InterviewStatus;
  iniciadoEm: string;
  finalizadoEm: string | null;
  perguntasRespondidas: number;
  totalPerguntas: number;
  notaGeral: number | null;
  recomendacao: Recomendacao | null;
  nivelPercebido: NivelPercebido | null;
  // Respostas com tentativa de colar ou saída da aba (ver SinaisIntegridade).
  respostasComAlerta?: number;
}

// GET /assessments/{id}/results/{interviewId} — o resultado completo de um
// candidato, com a avaliação de cada resposta (o candidato não vê nada disso).
export interface CandidateResult {
  resumo: AssessmentResult;
  tituloTeste: string;
  stack: string;
  nivel: string;
  relatorio: FeedbackReport | null;
  transcricao: TranscriptItem[];
  curriculo: ResumeAnalysis | null;
}

// POST /assessments/{id}/invites — o link só existe nesta resposta.
export interface CreatedAssessmentInvite {
  convite: AssessmentInvite;
  link: string;
  emailEnviado: boolean;
}

// Convite do lado do candidato: a página pública do link
// (GET /auth/assessment-invites/{token}) e a lista da home (GET /interviews/invites).
export interface CandidateAssessmentInvite {
  inviteId: string;
  email: string;
  nomeEmpresa: string;
  descricaoEmpresa: string | null;
  titulo: string;
  stack: string;
  nivel: string;
  totalPerguntas: number;
  descricaoVaga: string | null;
  expiraEm: string;
  status: AssessmentInviteStatus;
  interviewId: string | null;
  interviewStatus: InterviewStatus | null;
  logoEmpresaId?: string | null;
  perfilEmpresa?: PerfilEmpresa | null;
  // Andamento, só depois do aceite (null antes).
  iniciadoEm?: string | null;
  perguntasRespondidas?: number | null;
  enviadoEm?: string | null;
  // A empresa cancelou o convite antes do aceite (status CANCELADO).
  canceladoEm?: string | null;
  corMarcaEmpresa?: string | null;
}

// Item do histórico exibido no chat (view model, não vem direto da API).
// `enviada` sem feedback = resposta de teste de empresa (avaliação oculta).
export type ChatItem =
  | { tipo: 'pergunta'; question: Question }
  | { tipo: 'resposta'; texto: string; feedback?: AnswerFeedback; enviada?: boolean; integridade?: SinaisIntegridade | null };

// Sinais de integridade de uma resposta de teste de empresa, medidos no
// navegador do candidato (ver hooks/useSinaisIntegridade). São indícios, não prova.
export interface SinaisIntegridade {
  colagensBloqueadas: number | null;
  saidasAba: number | null;
  segundosFora: number | null;
  segundosResposta: number | null;
}

// Meta de treinos do candidato (GET/PUT /interviews/meta). dataAlvo é
// 'AAAA-MM-DD'; o progresso é contado no front (ver lib/progresso).
export interface MetaTreino {
  titulo: string;
  dataAlvo: string;
  treinosAlvo: number;
  criadoEm: string;
  // Lembretes por email da meta e da sequência (no máximo um por dia).
  lembretes: boolean;
}
