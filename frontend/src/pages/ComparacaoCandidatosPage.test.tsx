import { screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ComparacaoCandidatosPage } from './ComparacaoCandidatosPage';
import { renderWithProviders } from '../test-utils';
import { assessmentApi } from '../api/assessmentApi';
import type { CandidateResult, TranscriptItem } from '../types/interview';

vi.mock('../api/assessmentApi', () => ({
  assessmentApi: { result: vi.fn() },
}));

function item(topico: string, nota: number, o: Partial<TranscriptItem> = {}): TranscriptItem {
  return {
    id: topico, interviewId: 'i', ordem: 1, pergunta: 'P', topico, dificuldade: 'BASICO', respostaTexto: 'R',
    nota, resumo: null, pontosFortes: [], gaps: [], nivelDominio: 'INTERMEDIARIO', respostaModelo: null, ...o,
  };
}

function candidato(interviewId: string, nome: string, nota: number, transcricao: TranscriptItem[]): CandidateResult {
  return {
    resumo: {
      interviewId, inviteId: 'ci', nome, email: `${nome.toLowerCase()}@x.com`, status: 'FINALIZADA',
      iniciadoEm: '2026-10-05T10:00:00Z', finalizadoEm: '2026-10-05T10:30:00Z', perguntasRespondidas: 2,
      totalPerguntas: 2, notaGeral: nota, recomendacao: 'APROVADO', nivelPercebido: 'PLENO',
    },
    tituloTeste: 'Back-end Java', stack: 'Java', nivel: 'pleno',
    relatorio: {
      notaGeral: nota, resumoExecutivo: `Resumo de ${nome}.`, pontosFortes: [`Forte de ${nome}`], pontosFracos: [],
      sugestoesEstudo: [], nivelPercebido: 'PLENO', recomendacao: 'APROVADO',
    },
    transcricao, curriculo: null,
  };
}

function render(query: string) {
  return renderWithProviders(<ComparacaoCandidatosPage />, {
    route: `/empresa/testes/as-1/comparar${query}`,
    path: '/empresa/testes/:id/comparar',
  });
}

describe('ComparacaoCandidatosPage', () => {
  beforeEach(() => {
    vi.mocked(assessmentApi.result).mockReset();
  });
  afterEach(() => localStorage.clear());

  it('mostra os candidatos lado a lado, com a nota por tópico', async () => {
    vi.mocked(assessmentApi.result).mockImplementation(async (_id, interviewId) => interviewId === 'int-1'
      ? candidato('int-1', 'Ana', 8, [item('Java', 8), item('SQL', 6, {
          integridade: { colagensBloqueadas: 1, saidasAba: 0, segundosFora: 0, segundosResposta: 60 },
        })])
      : candidato('int-2', 'Bia', 6, [item('Java', 5, {
          integridade: { colagensBloqueadas: 0, saidasAba: 0, segundosFora: 0, segundosResposta: 60 },
        })]));
    render('?c=int-1,int-2');

    expect(await screen.findByRole('link', { name: 'Ana' })).toHaveAttribute('href', '/empresa/testes/as-1/candidatos/int-1');
    expect(assessmentApi.result).toHaveBeenCalledWith('as-1', 'int-2');
    expect(screen.getByText('8/10')).toBeInTheDocument();
    expect(screen.getByText('Forte de Bia')).toBeInTheDocument();

    const linhaSql = screen.getByRole('row', { name: /SQL/ });
    expect(within(linhaSql).getAllByRole('cell').map(c => c.textContent)).toEqual(['6', '—']);
    const linhaIntegridade = screen.getByRole('row', { name: /Integridade/ });
    expect(within(linhaIntegridade).getAllByRole('cell').map(c => c.textContent))
      .toEqual(['⚠ 1 tentativa de colar', 'Sem alertas']);
    expect(screen.getByRole('button', { name: 'Imprimir / salvar PDF' })).toBeInTheDocument();
  });

  it('com menos de 2 candidatos, pede para escolher', () => {
    render('?c=int-1');
    expect(screen.getByText(/Escolha de 2 a 4 candidatos/)).toBeInTheDocument();
    expect(assessmentApi.result).not.toHaveBeenCalled();
  });
});
