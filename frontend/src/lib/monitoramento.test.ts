import { describe, expect, it, vi } from 'vitest';
import type { BrowserOptions, ErrorEvent } from '@sentry/react';

const init = vi.fn();
const captureException = vi.fn();
vi.mock('@sentry/react', () => ({ init, captureException }));

describe('monitoramento', () => {
  it('limparUrl tira query, âncora e tokens, e mantém ids', async () => {
    const { limparUrl } = await import('./monitoramento');
    expect(limparUrl('https://entrevix.com.br/teste/AbCdEfGhIjKlMnOpQrStUvWxYz01?x=1'))
      .toBe('https://entrevix.com.br/teste/[token]');
    expect(limparUrl('https://entrevix.com.br/redefinir-senha?token=segredo#topo'))
      .toBe('https://entrevix.com.br/redefinir-senha');
    expect(limparUrl('/interview/3f2a1c9e-1b2c-4d5e-8f90-123456789abc/report'))
      .toBe('/interview/3f2a1c9e-1b2c-4d5e-8f90-123456789abc/report');
    expect(limparUrl('/empresa/testes')).toBe('/empresa/testes');
  });

  it('sem DSN não carrega o Sentry, e reportar não faz nada', async () => {
    vi.resetModules();
    const m = await import('./monitoramento');
    m.iniciarMonitoramento('');
    m.reportarErro(new Error('x'));
    await new Promise(r => setTimeout(r, 0));
    expect(init).not.toHaveBeenCalled();
    expect(captureException).not.toHaveBeenCalled();
  });

  it('com DSN liga sem dados pessoais e manda os erros', async () => {
    vi.resetModules();
    const m = await import('./monitoramento');
    m.iniciarMonitoramento('https://chave@o0.ingest.sentry.io/1');
    const erro = new Error('quebrou');
    m.reportarErro(erro, { componentStack: 'at X' });
    await vi.waitFor(() => expect(captureException).toHaveBeenCalledWith(erro, { extra: { componentStack: 'at X' } }));

    const opcoes = init.mock.calls[0][0] as BrowserOptions;
    expect(opcoes.dataCollection).toMatchObject({ userInfo: false, cookies: false, httpBodies: [] });
    const evento = {
      user: { email: 'ana@x.com' },
      request: {
        url: 'https://entrevix.com.br/convite-equipe/AbCdEfGhIjKlMnOpQrStUvWxYz01',
        query_string: 'a=1',
        headers: { Referer: 'https://entrevix.com.br/redefinir-senha?token=segredo', 'User-Agent': 'x' },
      },
    } as unknown as ErrorEvent;
    const limpo = opcoes.beforeSend!(evento, {}) as ErrorEvent;
    expect(limpo.user).toBeUndefined();
    expect(limpo.request!.url).toBe('https://entrevix.com.br/convite-equipe/[token]');
    expect(limpo.request!.query_string).toBeUndefined();
    expect(limpo.request!.headers).toEqual({ 'User-Agent': 'x' });

    const crumb = opcoes.beforeBreadcrumb!({
      category: 'navigation',
      data: { from: '/teste/AbCdEfGhIjKlMnOpQrStUvWxYz01', to: '/confirmar-email?token=abc' },
    });
    expect(crumb!.data).toEqual({ from: '/teste/[token]', to: '/confirmar-email' });
  });
});
