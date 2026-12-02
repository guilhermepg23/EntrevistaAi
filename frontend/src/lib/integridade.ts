import type { SinaisIntegridade, TranscriptItem } from '../types/interview';

// Textos dos sinais de integridade (ver hooks/useSinaisIntegridade) para o
// recrutador. São indícios, não prova, e os textos evitam acusar.

export function temAlerta(s: SinaisIntegridade | null | undefined): boolean {
  return !!s && ((s.colagensBloqueadas ?? 0) > 0 || (s.saidasAba ?? 0) > 0);
}

export function formatarSegundos(total: number): string {
  if (total < 60) return `${total} s`;
  const min = Math.floor(total / 60);
  const seg = total % 60;
  return seg === 0 ? `${min} min` : `${min} min ${seg} s`;
}

function vezes(n: number): string {
  return n === 1 ? '1 vez' : `${n} vezes`;
}

// Partes da linha de uma resposta: "Tentou colar 2 vezes", "Saiu da aba 1 vez
// (40 s fora)". Vazia quando não houve alerta.
export function descreverAlertas(s: SinaisIntegridade): string[] {
  const partes: string[] = [];
  const colagens = s.colagensBloqueadas ?? 0;
  const saidas = s.saidasAba ?? 0;
  if (colagens > 0) partes.push(`Tentou colar ${vezes(colagens)}`);
  if (saidas > 0) {
    const fora = s.segundosFora ? ` (${formatarSegundos(s.segundosFora)} fora)` : '';
    partes.push(`Saiu da aba ${vezes(saidas)}${fora}`);
  }
  return partes;
}

export interface ResumoIntegridade {
  medidas: number;
  comAlerta: number;
  colagens: number;
  saidas: number;
  segundosFora: number;
}

// Totais do teste, só das respostas com sinais medidos. null quando nenhuma
// tem (teste anterior a esta versão).
export function resumirIntegridade(transcricao: TranscriptItem[]): ResumoIntegridade | null {
  const sinais = transcricao.map(t => t.integridade).filter((s): s is SinaisIntegridade => !!s);
  if (sinais.length === 0) return null;
  return {
    medidas: sinais.length,
    comAlerta: sinais.filter(temAlerta).length,
    colagens: sinais.reduce((soma, s) => soma + (s.colagensBloqueadas ?? 0), 0),
    saidas: sinais.reduce((soma, s) => soma + (s.saidasAba ?? 0), 0),
    segundosFora: sinais.reduce((soma, s) => soma + (s.segundosFora ?? 0), 0),
  };
}
