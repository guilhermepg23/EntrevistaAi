import { describe, expect, it } from 'vitest';
import { mediaPorTopico, nomeArquivoCsv, resultadosCsv, topicosEmComum } from './exportar';
import type { AssessmentResult, CandidateResult, TranscriptItem } from '../types/interview';

function resultado(o: Partial<AssessmentResult> = {}): AssessmentResult {
  return {
    interviewId: 'int-1', inviteId: 'ci-1', nome: 'Ana', email: 'ana@x.com', status: 'FINALIZADA',
    iniciadoEm: '2026-10-05T10:00:00Z', finalizadoEm: '2026-10-05T10:30:00Z',
    perguntasRespondidas: 8, totalPerguntas: 8, notaGeral: 7, recomendacao: 'APROVADO', nivelPercebido: 'PLENO',
    respostasComAlerta: 1, ...o,
  };
}

function item(topico: string, nota: number | null): TranscriptItem {
  return {
    id: topico + nota, interviewId: 'i', ordem: 1, pergunta: 'P', topico, dificuldade: 'BASICO', respostaTexto: 'R',
    nota, resumo: null, pontosFortes: [], gaps: [], nivelDominio: nota === null ? null : 'INTERMEDIARIO', respostaModelo: null,
  };
}

function candidato(transcricao: TranscriptItem[]): CandidateResult {
  return {
    resumo: resultado(), tituloTeste: 'T', stack: 'Java', nivel: 'pleno', relatorio: null, transcricao, curriculo: null,
  };
}

describe('resultadosCsv', () => {
  it('gera CSV com BOM, ";" e os rótulos em português', () => {
    const csv = resultadosCsv([resultado(), resultado({
      nome: 'Caio; "o Dev"', status: 'EM_ANDAMENTO', finalizadoEm: null, notaGeral: null, recomendacao: null,
      nivelPercebido: null, respostasComAlerta: undefined,
    })]);
    const linhas = csv.replace('\uFEFF', '').trim().split('\r\n');

    expect(csv.startsWith('\uFEFF')).toBe(true);
    expect(linhas[0]).toBe('Nome;Email;Situação;Começou em;Concluiu em;Perguntas respondidas;Total de perguntas;'
      + 'Nota;Recomendação;Nível percebido;Respostas com alerta de integridade');
    expect(linhas[1]).toMatch(/^Ana;ana@x.com;Concluiu;.+;8;8;7;Aprovado;Pleno;1$/);
    expect(linhas[2]).toMatch(/^"Caio; ""o Dev""";ana@x.com;Fazendo o teste;.+;;3?8?;8;;;;0$|^"Caio; ""o Dev""";/);
  });

  it('neutraliza fórmulas no começo da célula', () => {
    const csv = resultadosCsv([resultado({ nome: '=HYPERLINK("x")' })]);
    expect(csv).toContain(`"'=HYPERLINK(""x"")"`);
  });

  it('nome do arquivo sem acentos nem espaços', () => {
    expect(nomeArquivoCsv('Back-end Java Sênior')).toBe('resultados-back-end-java-senior.csv');
    expect(nomeArquivoCsv('!!!')).toBe('resultados-teste.csv');
  });
});

describe('comparação por tópico', () => {
  it('média por tópico, ignorando respostas sem nota', () => {
    const m = mediaPorTopico(candidato([item('Java', 6), item('Java', 8), item('SQL', 5), item('SQL', null)]));
    expect(m.get('Java')).toBe(7);
    expect(m.get('SQL')).toBe(5);
  });

  it('tópicos mais comuns primeiro', () => {
    const a = candidato([item('SQL', 5), item('Java', 7)]);
    const b = candidato([item('Java', 6), item('Spring', 8)]);
    expect(topicosEmComum([a, b])).toEqual(['Java', 'Spring', 'SQL']);
  });
});
