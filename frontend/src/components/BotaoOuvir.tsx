import { useSyncExternalStore } from 'react';
import { assinarVoz, chaveFalando, falar, pararFala, vozSuportada } from '../lib/voz';

export function useFalandoAgora(): string | null {
  return useSyncExternalStore(assinarVoz, chaveFalando, () => null);
}

function AltoFalante() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M4 9.5h3.5L12 5.5v13l-4.5-4H4z" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" />
      <path d="M15.5 9a4 4 0 0 1 0 6M18 6.5a7.5 7.5 0 0 1 0 11" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
    </svg>
  );
}

function Parar() {
  return (
    <svg width="13" height="13" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <rect x="5" y="5" width="14" height="14" rx="3" />
    </svg>
  );
}

// Alto-falante ao lado de uma pergunta: lê em voz alta ou para a leitura.
// Some quando o navegador não tem síntese de voz.
export function BotaoOuvir({ chave, texto }: { chave: string; texto: string }) {
  const falando = useFalandoAgora() === chave;
  if (!vozSuportada()) return null;
  return (
    <button
      type="button"
      className={`botao-ouvir${falando ? ' botao-ouvir-ativo' : ''}`}
      onClick={() => (falando ? pararFala() : falar(chave, texto))}
      aria-label={falando ? 'Parar leitura' : 'Ouvir a pergunta'}
      title={falando ? 'Parar leitura' : 'Ouvir a pergunta'}
    >
      {falando ? <Parar /> : <AltoFalante />}
    </button>
  );
}
