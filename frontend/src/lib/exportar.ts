import { andamentoTesteLabel, nivelPercebidoLabel, recomendacaoLabel } from '../labels';
import { formatarDataHora } from './datas';
import type { AssessmentResult, CandidateResult } from '../types/interview';

// Exportação dos resultados de um teste (v1.4, item 10).

// CSV no formato que o Excel em português abre direto: separador ";" (a
// vírgula é o separador decimal) e BOM UTF-8 (senão os acentos quebram).
const SEPARADOR = ';';

function celula(valor: string | number | null | undefined): string {
  if (valor === null || valor === undefined) return '';
  const texto = String(valor);
  // Fórmula no começo vira texto (proteção contra injeção de fórmula no Excel).
  const seguro = /^[=+\-@\t\r]/.test(texto) ? `'${texto}` : texto;
  return /[";\n\r]/.test(seguro) ? `"${seguro.replace(/"/g, '""')}"` : seguro;
}

export function resultadosCsv(resultados: AssessmentResult[]): string {
  const cabecalho = [
    'Nome', 'Email', 'Situação', 'Começou em', 'Concluiu em', 'Perguntas respondidas', 'Total de perguntas',
    'Nota', 'Recomendação', 'Nível percebido', 'Respostas com alerta de integridade',
  ];
  const linhas = resultados.map(r => [
    r.nome, r.email, andamentoTesteLabel[r.status], formatarDataHora(r.iniciadoEm),
    r.finalizadoEm ? formatarDataHora(r.finalizadoEm) : '', r.perguntasRespondidas, r.totalPerguntas,
    r.notaGeral, r.recomendacao ? recomendacaoLabel[r.recomendacao] : '',
    r.nivelPercebido ? nivelPercebidoLabel[r.nivelPercebido] : '', r.respostasComAlerta ?? 0,
  ]);
  return '﻿' + [cabecalho, ...linhas].map(l => l.map(celula).join(SEPARADOR)).join('\r\n') + '\r\n';
}

// "Back-end Java" -> "resultados-back-end-java.csv"
export function nomeArquivoCsv(tituloTeste: string): string {
  const base = tituloTeste
    .normalize('NFD').replace(/[̀-ͯ]/g, '')
    .toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '');
  return `resultados-${base || 'teste'}.csv`;
}

export function baixarArquivo(conteudo: string, nome: string, tipo = 'text/csv;charset=utf-8') {
  const url = URL.createObjectURL(new Blob([conteudo], { type: tipo }));
  const link = document.createElement('a');
  link.href = url;
  link.download = nome;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

// Média das notas por tópico de um candidato, para a comparação. As perguntas
// são geradas pela IA para cada um, então os tópicos nem sempre coincidem.
export function mediaPorTopico(resultado: CandidateResult): Map<string, number> {
  const somas = new Map<string, { soma: number; n: number }>();
  for (const t of resultado.transcricao) {
    if (t.nota === null) continue;
    const chave = t.topico.trim();
    const atual = somas.get(chave) ?? { soma: 0, n: 0 };
    somas.set(chave, { soma: atual.soma + t.nota, n: atual.n + 1 });
  }
  return new Map([...somas].map(([topico, { soma, n }]) => [topico, soma / n]));
}

// Todos os tópicos dos candidatos comparados, dos mais comuns para os menos.
export function topicosEmComum(resultados: CandidateResult[]): string[] {
  const contagem = new Map<string, number>();
  for (const r of resultados) {
    for (const topico of mediaPorTopico(r).keys()) contagem.set(topico, (contagem.get(topico) ?? 0) + 1);
  }
  return [...contagem].sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0])).map(([t]) => t);
}
