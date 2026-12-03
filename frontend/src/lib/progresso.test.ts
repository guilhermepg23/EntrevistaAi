import { describe, expect, it } from 'vitest';
import { calcularSequencia, diasEntre, progressoDaMeta } from './progresso';
import type { Interview, MetaTreino } from '../types/interview';

// Datas locais (sem "Z"): o "dia" é o do navegador.
function treino(finalizadoEm: string, o: Partial<Interview> = {}): Interview {
  return {
    id: finalizadoEm, stack: 'Java', nivel: 'pleno', status: 'FINALIZADA', totalPerguntas: 5,
    perguntasRespondidas: 5, criadoEm: finalizadoEm, origem: 'TREINO', finalizadoEm, ...o,
  };
}

const AGORA = new Date(2026, 11, 10, 15); // 10/12/2026, 15h

describe('calcularSequencia', () => {
  it('conta os dias seguidos até hoje e o recorde', () => {
    const s = calcularSequencia([
      treino('2026-12-10T09:00:00'), treino('2026-12-09T22:00:00'), treino('2026-12-09T08:00:00'),
      treino('2026-12-08T10:00:00'),
      treino('2026-12-01T10:00:00'), treino('2026-12-02T10:00:00'), treino('2026-12-03T10:00:00'), treino('2026-12-04T10:00:00'),
    ], AGORA);

    expect(s.atual).toBe(3);
    expect(s.recorde).toBe(4);
    expect(s.treinouHoje).toBe(true);
    expect(s.semana.map(d => d.treinou)).toEqual([true, false, false, false, true, true, true]);
    expect(s.semana[6].dia).toBe('2026-12-10');
  });

  it('sem treino hoje, a sequência que vai até ontem continua valendo', () => {
    const s = calcularSequencia([treino('2026-12-09T10:00:00'), treino('2026-12-08T10:00:00')], AGORA);
    expect(s.atual).toBe(2);
    expect(s.treinouHoje).toBe(false);
  });

  it('um dia sem treino quebra a sequência', () => {
    expect(calcularSequencia([treino('2026-12-08T10:00:00')], AGORA).atual).toBe(0);
  });

  it('ignora treinos não concluídos e testes de empresa', () => {
    const s = calcularSequencia([
      treino('2026-12-10T10:00:00', { status: 'ABANDONADA' }),
      treino('2026-12-10T11:00:00', { origem: 'CONVITE' }),
      treino('2026-12-10T12:00:00', { status: 'EM_ANDAMENTO', finalizadoEm: null }),
    ], AGORA);
    expect(s.atual).toBe(0);
    expect(s.recorde).toBe(0);
  });
});

describe('progressoDaMeta', () => {
  const meta: MetaTreino = {
    titulo: 'Acme', dataAlvo: '2026-12-12', treinosAlvo: 2, criadoEm: new Date(2026, 11, 8, 12).toISOString(), lembretes: true,
  };

  it('conta só os treinos concluídos depois de criar a meta', () => {
    const p = progressoDaMeta(meta, [treino('2026-12-07T10:00:00'), treino('2026-12-09T10:00:00')], AGORA);
    expect(p).toEqual({ feitos: 1, diasRestantes: 2, cumprida: false });
  });

  it('cumprida quando chega no alvo; dias negativos depois da data', () => {
    const treinos = [treino('2026-12-09T10:00:00'), treino('2026-12-10T10:00:00')];
    expect(progressoDaMeta(meta, treinos, AGORA).cumprida).toBe(true);
    expect(progressoDaMeta(meta, treinos, new Date(2026, 11, 13, 9)).diasRestantes).toBe(-1);
  });

  it('diasEntre atravessa o mês', () => {
    expect(diasEntre('2026-11-30', '2026-12-02')).toBe(2);
  });
});
