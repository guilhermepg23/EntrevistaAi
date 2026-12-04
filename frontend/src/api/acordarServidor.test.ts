import { afterEach, describe, expect, it, vi } from 'vitest';
import { acordarServidor } from './acordarServidor';

describe('acordarServidor', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('chama /health e ignora falha de rede', async () => {
    const fetchMock = vi.fn().mockRejectedValue(new TypeError('offline'));
    vi.stubGlobal('fetch', fetchMock);
    acordarServidor();
    await Promise.resolve();
    expect(fetchMock).toHaveBeenCalledWith('http://localhost:8080/health', { method: 'GET', cache: 'no-store' });
  });
});
