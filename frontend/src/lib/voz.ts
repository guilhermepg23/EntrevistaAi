// Leitura das perguntas em voz alta (item 6 da v1.4). Hoje a voz é a do
// navegador (speechSynthesis): grátis e sem backend, mas varia de aparelho para
// aparelho. Para trocar pela voz da OpenAI, basta mudar `falar` e `pararFala`
// (tocar um áudio vindo do backend); quem usa só conhece esta interface.
//
// Guarda qual texto está sendo lido (uma chave, ex. o id da pergunta) para os
// botões de alto-falante mostrarem "parar" no lugar certo (ver BotaoOuvir).

type Ouvinte = () => void;

let falandoAgora: string | null = null;
const ouvintes = new Set<Ouvinte>();

function avisar(chave: string | null) {
  falandoAgora = chave;
  ouvintes.forEach(o => o());
}

export function vozSuportada(): boolean {
  return typeof window !== 'undefined' && 'speechSynthesis' in window && typeof SpeechSynthesisUtterance !== 'undefined';
}

export function assinarVoz(ouvinte: Ouvinte): () => void {
  ouvintes.add(ouvinte);
  return () => { ouvintes.delete(ouvinte); };
}

export function chaveFalando(): string | null {
  return falandoAgora;
}

// Prefere uma voz pt-BR "natural"/online (Edge e Chrome têm), depois qualquer pt-BR.
function escolherVoz(): SpeechSynthesisVoice | undefined {
  const vozes = window.speechSynthesis.getVoices().filter(v => v.lang.replace('_', '-').toLowerCase().startsWith('pt-br'));
  return vozes.find(v => /natural|online/i.test(v.name))
    ?? vozes.find(v => /google/i.test(v.name))
    ?? vozes[0];
}

// O Chrome corta falas longas (~15 s) com as vozes online: lê frase por frase.
export function dividirEmFrases(texto: string): string[] {
  return texto.split(/(?<=[.!?:;])\s+|\n+/).map(f => f.trim()).filter(Boolean);
}

export function falar(chave: string, texto: string) {
  if (!vozSuportada()) return;
  const synth = window.speechSynthesis;
  synth.cancel();
  const frases = dividirEmFrases(texto);
  if (frases.length === 0) return;
  const voz = escolherVoz();
  avisar(chave);
  frases.forEach((frase, i) => {
    const fala = new SpeechSynthesisUtterance(frase);
    fala.lang = 'pt-BR';
    if (voz) fala.voice = voz;
    const ultima = i === frases.length - 1;
    // `cancel()` também dispara onend/onerror: só limpa se ainda é esta leitura.
    const terminar = () => { if (falandoAgora === chave) avisar(null); };
    if (ultima) fala.onend = terminar;
    fala.onerror = terminar;
    synth.speak(fala);
  });
}

export function pararFala() {
  if (vozSuportada()) window.speechSynthesis.cancel();
  if (falandoAgora !== null) avisar(null);
}

// Preferência "ler as perguntas automaticamente", guardada no navegador.
const CHAVE_AUTO = 'voz:lerAutomaticamente';

export function lerAutomaticamente(): boolean {
  try {
    return localStorage.getItem(CHAVE_AUTO) === '1';
  } catch {
    return false;
  }
}

export function definirLerAutomaticamente(ligado: boolean) {
  try {
    if (ligado) localStorage.setItem(CHAVE_AUTO, '1');
    else localStorage.removeItem(CHAVE_AUTO);
  } catch {
    // Sem storage: vale só até recarregar.
  }
}
