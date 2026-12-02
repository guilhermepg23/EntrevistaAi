import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useSinaisIntegridade } from './useSinaisIntegridade';

function avancar(ms: number) {
  vi.setSystemTime(Date.now() + ms);
}

describe('useSinaisIntegridade', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-02T10:00:00Z'));
  });
  afterEach(() => {
    vi.useRealTimers();
    sessionStorage.clear();
  });

  it('conta as saídas da janela e o tempo fora, ignorando piscadas curtas', () => {
    const { result } = renderHook(() => useSinaisIntegridade('q-1', true));

    act(() => { window.dispatchEvent(new Event('blur')); });
    avancar(200);
    act(() => { window.dispatchEvent(new Event('focus')); });

    act(() => { window.dispatchEvent(new Event('blur')); });
    avancar(30_000);
    act(() => { window.dispatchEvent(new Event('focus')); });
    avancar(60_000);

    expect(result.current.coletar()).toEqual({
      colagensBloqueadas: 0, saidasAba: 1, segundosFora: 30, segundosResposta: 90,
    });
  });

  it('conta a saída ainda em curso quando a resposta sai com a janela sem foco', () => {
    const { result } = renderHook(() => useSinaisIntegridade('q-2', true));

    act(() => { window.dispatchEvent(new Event('blur')); });
    avancar(10_000);

    expect(result.current.coletar()).toMatchObject({ saidasAba: 1, segundosFora: 10 });
  });

  it('não mede nada enquanto inativo (campo travado ou treino)', () => {
    const { result } = renderHook(() => useSinaisIntegridade('q-3', false));

    act(() => { window.dispatchEvent(new Event('blur')); });
    avancar(10_000);
    act(() => { window.dispatchEvent(new Event('focus')); });

    expect(result.current.coletar()).toMatchObject({ saidasAba: 0, segundosFora: 0, segundosResposta: 0 });
  });

  it('remontar na mesma página mantém a contagem sem somar saída', () => {
    const primeiro = renderHook(() => useSinaisIntegridade('q-4', true));
    act(() => { primeiro.result.current.registrarColagem(); });
    avancar(5_000);
    primeiro.unmount();

    const segundo = renderHook(() => useSinaisIntegridade('q-4', true));
    expect(segundo.result.current.coletar()).toMatchObject({ colagensBloqueadas: 1, saidasAba: 0, segundosResposta: 5 });
  });
});
