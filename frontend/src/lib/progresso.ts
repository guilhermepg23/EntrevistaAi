import type { Interview, MetaTreino } from '../types/interview';

// Sequência de dias e progresso da meta (v1.4, item 8), calculados com a lista
// de treinos que a página inicial já carrega. Conta só treino concluído
// (FINALIZADA), e o "dia" é o do navegador do candidato.

const MS_DIA = 24 * 60 * 60 * 1000;

// 'AAAA-MM-DD' no fuso do navegador.
export function diaLocal(data: Date): string {
  const m = String(data.getMonth() + 1).padStart(2, '0');
  const d = String(data.getDate()).padStart(2, '0');
  return `${data.getFullYear()}-${m}-${d}`;
}

// Meio-dia local de um 'AAAA-MM-DD': somar ou subtrair dias não erra na troca
// de horário de verão.
function dataDoDia(dia: string): Date {
  const [a, m, d] = dia.split('-').map(Number);
  return new Date(a, m - 1, d, 12);
}

function somarDias(dia: string, n: number): string {
  const data = dataDoDia(dia);
  data.setDate(data.getDate() + n);
  return diaLocal(data);
}

export function diasEntre(de: string, ate: string): number {
  return Math.round((dataDoDia(ate).getTime() - dataDoDia(de).getTime()) / MS_DIA);
}

function treinosConcluidos(treinos: Interview[]): Interview[] {
  return treinos.filter(t => t.origem !== 'CONVITE' && t.status === 'FINALIZADA' && !!t.finalizadoEm);
}

export interface Sequencia {
  // Dias seguidos com treino concluído até hoje, ou até ontem se ainda não
  // treinou hoje (a sequência só quebra quando o dia acaba sem treino).
  atual: number;
  recorde: number;
  treinouHoje: boolean;
  // Os últimos 7 dias, do mais antigo a hoje.
  semana: { dia: string; treinou: boolean }[];
}

export function calcularSequencia(treinos: Interview[], agora: Date = new Date()): Sequencia {
  const dias = new Set(treinosConcluidos(treinos).map(t => diaLocal(new Date(t.finalizadoEm as string))));
  const hoje = diaLocal(agora);
  const treinouHoje = dias.has(hoje);

  let atual = 0;
  let cursor = treinouHoje ? hoje : somarDias(hoje, -1);
  while (dias.has(cursor)) {
    atual += 1;
    cursor = somarDias(cursor, -1);
  }

  let recorde = 0;
  let corrida = 0;
  let anterior: string | null = null;
  for (const dia of [...dias].sort()) {
    corrida = anterior !== null && diasEntre(anterior, dia) === 1 ? corrida + 1 : 1;
    recorde = Math.max(recorde, corrida);
    anterior = dia;
  }

  const semana = Array.from({ length: 7 }, (_, i) => {
    const dia = somarDias(hoje, i - 6);
    return { dia, treinou: dias.has(dia) };
  });

  return { atual, recorde, treinouHoje, semana };
}

export interface ProgressoMeta {
  feitos: number;
  // Negativo quando a data já passou; 0 no próprio dia.
  diasRestantes: number;
  cumprida: boolean;
}

// Conta os treinos concluídos desde que a meta foi criada.
export function progressoDaMeta(meta: MetaTreino, treinos: Interview[], agora: Date = new Date()): ProgressoMeta {
  const desde = new Date(meta.criadoEm).getTime();
  const feitos = treinosConcluidos(treinos).filter(t => new Date(t.finalizadoEm as string).getTime() >= desde).length;
  return {
    feitos,
    diasRestantes: diasEntre(diaLocal(agora), meta.dataAlvo),
    cumprida: feitos >= meta.treinosAlvo,
  };
}

export function hojeLocal(): string {
  return diaLocal(new Date());
}

export function daquiAUmAno(): string {
  const d = new Date();
  d.setFullYear(d.getFullYear() + 1);
  return diaLocal(d);
}
