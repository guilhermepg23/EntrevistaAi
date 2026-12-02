import { describe, expect, it } from 'vitest';
import { descreverAlertas, formatarSegundos, resumirIntegridade, temAlerta } from './integridade';
import type { TranscriptItem } from '../types/interview';

function item(integridade: TranscriptItem['integridade']): TranscriptItem {
  return {
    id: 'q', interviewId: 'i', ordem: 1, pergunta: 'P', topico: 'T', dificuldade: 'BASICO',
    respostaTexto: 'R', nota: 7, resumo: null, pontosFortes: [], gaps: [], nivelDominio: 'INTERMEDIARIO',
    respostaModelo: null, integridade,
  };
}

describe('integridade', () => {
  it('formata segundos', () => {
    expect(formatarSegundos(40)).toBe('40 s');
    expect(formatarSegundos(120)).toBe('2 min');
    expect(formatarSegundos(125)).toBe('2 min 5 s');
  });

  it('descreve os alertas de uma resposta', () => {
    expect(descreverAlertas({ colagensBloqueadas: 2, saidasAba: 1, segundosFora: 40, segundosResposta: 90 }))
      .toEqual(['Tentou colar 2 vezes', 'Saiu da aba 1 vez (40 s fora)']);
    expect(descreverAlertas({ colagensBloqueadas: 0, saidasAba: 0, segundosFora: 0, segundosResposta: 90 })).toEqual([]);
  });

  it('resume o teste só com as respostas medidas', () => {
    const resumo = resumirIntegridade([
      item({ colagensBloqueadas: 1, saidasAba: 0, segundosFora: 0, segundosResposta: 60 }),
      item({ colagensBloqueadas: 0, saidasAba: 2, segundosFora: 30, segundosResposta: 60 }),
      item({ colagensBloqueadas: 0, saidasAba: 0, segundosFora: 0, segundosResposta: 60 }),
      item(null),
    ]);
    expect(resumo).toEqual({ medidas: 3, comAlerta: 2, colagens: 1, saidas: 2, segundosFora: 30 });
    expect(resumirIntegridade([item(null)])).toBeNull();
    expect(temAlerta(null)).toBe(false);
  });
});
