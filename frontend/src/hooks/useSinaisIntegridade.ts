import { useCallback, useEffect, useRef } from 'react';
import type { SinaisIntegridade } from '../types/interview';
import { lerRascunho, salvarRascunho } from '../lib/rascunho';

// Saídas mais curtas que isso não contam: o foco pisca ao abrir o pedido de
// permissão do microfone, por exemplo, e ninguém consulta nada em meio segundo.
const SAIDA_MINIMA_MS = 500;

// Perguntas já abertas desde que a página carregou. Some num F5, e é assim que
// um rascunho salvo vira "recarregou a página" e não um simples remount (o
// StrictMode monta duas vezes, e o campo é travado e destravado entre envios).
const abertasNestaPagina = new Set<string>();

interface Estado {
  colagens: number;
  saidas: number;
  msFora: number;
  // Tempo com a pergunta na tela, acumulado entre recarregamentos da página.
  msResposta: number;
}

// Sinais de integridade de uma resposta de teste de empresa: tentativas de
// colar (bloqueadas pelo AnswerInput), saídas da aba ou da janela, tempo fora e
// tempo até o envio. Vão junto da resposta para o recrutador ver; o candidato é
// avisado antes do teste. São indícios, não prova: quem controla o navegador é
// o candidato.
//
// Ficam no rascunho da pergunta (sessionStorage), para um F5 não zerar a
// contagem. Recarregar a página com a pergunta aberta conta como uma saída.
export function useSinaisIntegridade(questionId: string | undefined, ativo: boolean) {
  const chave = `integridade:${questionId}`;
  const estado = useRef<Estado>({ colagens: 0, saidas: 0, msFora: 0, msResposta: 0 });
  const contandoDesde = useRef<number | null>(null);
  const foraDesde = useRef<number | null>(null);

  const msRespostaAgora = useCallback(
    () => estado.current.msResposta + (contandoDesde.current === null ? 0 : Date.now() - contandoDesde.current),
    [],
  );

  const salvar = useCallback(() => {
    if (!questionId) return;
    salvarRascunho(chave, { ...estado.current, msResposta: msRespostaAgora() });
  }, [questionId, chave, msRespostaAgora]);

  useEffect(() => {
    if (!ativo || !questionId) return;

    const salvo = lerRascunho<Estado>(chave);
    if (salvo) {
      const recarregou = !abertasNestaPagina.has(questionId);
      estado.current = { ...salvo, saidas: salvo.saidas + (recarregou ? 1 : 0) };
    }
    abertasNestaPagina.add(questionId);
    contandoDesde.current = Date.now();
    salvar();

    function sair() {
      if (foraDesde.current === null) foraDesde.current = Date.now();
    }
    function voltar() {
      if (foraDesde.current === null) return;
      const duracao = Date.now() - foraDesde.current;
      foraDesde.current = null;
      if (duracao < SAIDA_MINIMA_MS) return;
      estado.current.saidas += 1;
      estado.current.msFora += duracao;
      salvar();
    }
    function aoMudarVisibilidade() {
      if (document.visibilityState === 'hidden') sair();
      else if (document.hasFocus()) voltar();
    }

    window.addEventListener('blur', sair);
    window.addEventListener('focus', voltar);
    document.addEventListener('visibilitychange', aoMudarVisibilidade);
    window.addEventListener('pagehide', salvar);
    return () => {
      window.removeEventListener('blur', sair);
      window.removeEventListener('focus', voltar);
      document.removeEventListener('visibilitychange', aoMudarVisibilidade);
      window.removeEventListener('pagehide', salvar);
      salvar();
      estado.current.msResposta = msRespostaAgora();
      contandoDesde.current = null;
    };
  }, [ativo, questionId, chave, salvar, msRespostaAgora]);

  const registrarColagem = useCallback(() => {
    estado.current.colagens += 1;
    salvar();
  }, [salvar]);

  // Os sinais para enviar com a resposta. Uma saída ainda em curso (enviou com
  // a janela sem foco) entra com o tempo até agora.
  const coletar = useCallback((): SinaisIntegridade => {
    const foraAgora = foraDesde.current === null ? 0 : Date.now() - foraDesde.current;
    const saidaEmCurso = foraAgora >= SAIDA_MINIMA_MS;
    return {
      colagensBloqueadas: estado.current.colagens,
      saidasAba: estado.current.saidas + (saidaEmCurso ? 1 : 0),
      segundosFora: Math.round((estado.current.msFora + (saidaEmCurso ? foraAgora : 0)) / 1000),
      segundosResposta: Math.round(msRespostaAgora() / 1000),
    };
  }, [msRespostaAgora]);

  return { registrarColagem, coletar };
}
