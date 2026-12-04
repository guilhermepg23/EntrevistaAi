import { screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ConfirmarEmailPage } from './ConfirmarEmailPage';
import { renderWithProviders } from '../test-utils';
import { authApi } from '../api/authApi';
import { accountApi } from '../api/accountApi';
import { ApiError } from '../api/client';
import type { AccountDetails } from '../types/interview';

vi.mock('../api/authApi', () => ({ authApi: { confirmEmail: vi.fn() } }));
vi.mock('../api/accountApi', () => ({ accountApi: { get: vi.fn() } }));

describe('ConfirmarEmailPage', () => {
  beforeEach(() => {
    vi.mocked(authApi.confirmEmail).mockReset().mockResolvedValue(undefined);
    vi.mocked(accountApi.get).mockReset();
  });
  afterEach(() => localStorage.clear());

  it('confirma ao abrir o link, sem login', async () => {
    renderWithProviders(<ConfirmarEmailPage />, { route: '/confirmar-email?token=abc' });

    expect(await screen.findByText(/Email confirmado/)).toBeInTheDocument();
    expect(authApi.confirmEmail).toHaveBeenCalledTimes(1);
    expect(authApi.confirmEmail).toHaveBeenCalledWith('abc');
    expect(screen.getByRole('link', { name: 'Entrar' })).toHaveAttribute('href', '/login');
    expect(accountApi.get).not.toHaveBeenCalled();
  });

  it('logado, tira o aviso do topo depois de conferir a conta', async () => {
    localStorage.setItem('emailConfirmado', 'false');
    vi.mocked(accountApi.get).mockResolvedValue({ emailConfirmado: true } as AccountDetails);
    renderWithProviders(<ConfirmarEmailPage />, {
      route: '/confirmar-email?token=abc', auth: { token: 't', nome: 'Ana', tipo: 'CANDIDATO' },
    });

    await screen.findByText(/Email confirmado/);
    await waitFor(() => expect(localStorage.getItem('emailConfirmado')).toBe('true'));
  });

  it('link vencido ou já usado mostra o motivo e como pedir outro', async () => {
    vi.mocked(authApi.confirmEmail).mockRejectedValue(
      new ApiError('Este link de confirmação não vale mais.', 400, 'EMAIL_CONFIRM_TOKEN_INVALID'),
    );
    renderWithProviders(<ConfirmarEmailPage />, { route: '/confirmar-email?token=velho' });

    expect(await screen.findByRole('alert')).toHaveTextContent('Este link de confirmação não vale mais.');
    expect(screen.getByText(/Reenviar email/)).toBeInTheDocument();
  });

  it('sem token nem chama a API', () => {
    renderWithProviders(<ConfirmarEmailPage />, { route: '/confirmar-email' });
    expect(screen.getByRole('alert')).toHaveTextContent('falta o código');
    expect(authApi.confirmEmail).not.toHaveBeenCalled();
  });
});
