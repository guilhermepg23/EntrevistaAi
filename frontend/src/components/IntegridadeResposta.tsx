import type { SinaisIntegridade } from '../types/interview';
import { descreverAlertas, formatarSegundos } from '../lib/integridade';
import type { ResumoIntegridade } from '../lib/integridade';

// Linha embaixo de cada resposta, no resultado do candidato (só o recrutador vê).
export function IntegridadeResposta({ sinais }: { sinais: SinaisIntegridade }) {
  const alertas = descreverAlertas(sinais);
  const tempo = sinais.segundosResposta != null ? `Respondeu em ${formatarSegundos(sinais.segundosResposta)}` : null;
  const partes = alertas.length > 0 ? alertas : ['Sem colar e sem sair da aba'];
  return (
    <p className={`integridade-resposta${alertas.length > 0 ? ' integridade-alerta' : ''}`}>
      {alertas.length > 0 && <span aria-hidden="true">⚠ </span>}
      {[...partes, ...(tempo ? [tempo] : [])].join(' · ')}
    </p>
  );
}

// Quadro no topo do resultado do candidato, com os totais do teste.
export function IntegridadeResumo({ resumo }: { resumo: ResumoIntegridade }) {
  const alerta = resumo.comAlerta > 0;
  return (
    <section className={`integridade-resumo${alerta ? ' integridade-alerta' : ''}`} aria-label="Integridade">
      <strong>{alerta ? '⚠ Sinais de integridade' : 'Integridade'}</strong>
      <p>
        {alerta
          ? `${resumo.comAlerta} de ${resumo.medidas} respostas com alerta: ` +
            [
              resumo.colagens > 0 ? `${resumo.colagens} tentativa${resumo.colagens === 1 ? '' : 's'} de colar (bloqueadas)` : null,
              resumo.saidas > 0
                ? `${resumo.saidas} saída${resumo.saidas === 1 ? '' : 's'} da aba (${formatarSegundos(resumo.segundosFora)} fora)`
                : null,
            ].filter(Boolean).join(' e ') + '.'
          : 'O candidato não tentou colar nem saiu da aba durante as respostas.'}
      </p>
      <p className="integridade-nota">
        São indícios medidos no navegador do candidato, não prova: trocar de aba pode ter outro motivo. Use
        junto das respostas e da conversa com o candidato.
      </p>
    </section>
  );
}
