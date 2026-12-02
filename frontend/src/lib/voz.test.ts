import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { chaveFalando, dividirEmFrases, falar, pararFala } from './voz';
import { instalarVozFalsa, removerVozFalsa } from '../test-voz';
import type { VozFalsa } from '../test-voz';

describe('voz', () => {
  let voz: VozFalsa;
  beforeEach(() => { voz = instalarVozFalsa(); });
  afterEach(() => { pararFala(); removerVozFalsa(); });

  it('divide o texto em frases', () => {
    expect(dividirEmFrases('O que é a JVM? Explique o GC.\nDê um exemplo.'))
      .toEqual(['O que é a JVM?', 'Explique o GC.', 'Dê um exemplo.']);
  });

  it('lê frase por frase em pt-BR, com a voz natural, e avisa quando termina', () => {
    falar('q-1', 'Primeira frase. Segunda frase.');

    expect(voz.cancel).toHaveBeenCalled();
    expect(voz.faladas.map(f => f.text)).toEqual(['Primeira frase.', 'Segunda frase.']);
    expect(voz.faladas[0].lang).toBe('pt-BR');
    expect(voz.faladas[0].voice?.name).toBe('Microsoft Francisca Online (Natural)');
    expect(chaveFalando()).toBe('q-1');

    voz.faladas[1].onend?.(new Event('end') as SpeechSynthesisEvent);
    expect(chaveFalando()).toBeNull();
  });

  it('pararFala cancela e limpa', () => {
    falar('q-1', 'Uma frase.');
    pararFala();
    expect(voz.cancel).toHaveBeenCalledTimes(2);
    expect(chaveFalando()).toBeNull();
  });

  it('sem síntese de voz no navegador, não faz nada', () => {
    removerVozFalsa();
    expect(() => falar('q-1', 'Uma frase.')).not.toThrow();
    expect(chaveFalando()).toBeNull();
  });
});
