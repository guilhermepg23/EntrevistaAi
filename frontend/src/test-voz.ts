import { vi } from 'vitest';

// speechSynthesis falso para os testes (o jsdom não tem síntese de voz).
// Guarda as falas em `faladas` para conferir texto, idioma e voz.
export interface VozFalsa {
  faladas: SpeechSynthesisUtterance[];
  cancel: ReturnType<typeof vi.fn>;
}

class FalaFalsa {
  text: string;
  lang = '';
  voice: SpeechSynthesisVoice | null = null;
  onend: ((e: Event) => void) | null = null;
  onerror: ((e: Event) => void) | null = null;
  constructor(text: string) { this.text = text; }
}

export function instalarVozFalsa(): VozFalsa {
  const voz: VozFalsa = { faladas: [], cancel: vi.fn() };
  const vozes = [
    { name: 'Microsoft Maria', lang: 'pt-BR' },
    { name: 'Microsoft Francisca Online (Natural)', lang: 'pt-BR' },
    { name: 'Google US English', lang: 'en-US' },
  ];
  Object.defineProperty(window, 'speechSynthesis', {
    configurable: true,
    value: {
      speak: (fala: SpeechSynthesisUtterance) => { voz.faladas.push(fala); },
      cancel: voz.cancel,
      getVoices: () => vozes,
    },
  });
  vi.stubGlobal('SpeechSynthesisUtterance', FalaFalsa);
  return voz;
}

export function removerVozFalsa() {
  delete (window as { speechSynthesis?: unknown }).speechSynthesis;
  vi.unstubAllGlobals();
}
