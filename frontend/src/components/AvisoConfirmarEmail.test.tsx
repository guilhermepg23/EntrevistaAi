import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AvisoConfirmarEmail } from './AvisoConfirmarEmail';
import { renderWithProviders } from '../test-utils';
import { accountApi } from '../api/accountApi';
import { ApiError } from '../api/client';
import type { AccountDetails } from '../types/interview';

vi.mock('../api/accountApi', () => ({
  accountApi: { get: vi.fn(), reenviarConfirmacao: vi.fn() },
}));

function conta(emailConfirmado: boolean): AccountDetails {
  return {
    nome: 'Ana', email: 'ana@x.com', cpfMascarado: null, criadoEm: null, tipo: 'CANDIDATO',
    nomeEmpresa: null, papelEmpresa: null, emailConfirmado,
  };
}

function renderPendente() {
  localStorage.setItem('emailConfirmado', 'false');
  return renderWithProviders(<AvisoConfirmarEmail />, { auth: { token: 't', nome: 'Ana', tipo: 'CANDIDATO' } });
}

describe('AvisoConfirmarEmail', () => {
  beforeEach(() => {
    vi.mocked(accountApi.get).mockReset().mockResolvedValue(conta(false));
    vi.mocked(accountApi.reenviarConfirmacao).mockReset().mockResolvedValue(undefined);
  });
  afterEach(() => localStorage.clear());

  it('não aparece para conta confirmada (inclusive sessões antigas, sem a marca)', () => {
    renderWithProviders(<AvisoConfirmarEmail />, { auth: { token: 't', nome: 'Ana', tipo: 'CANDIDATO' } });
    expect(screen.queryByText(/Confirme seu email/)).not.toBeInTheDocument();
    expect(accountApi.get).not.toHaveBeenCalled();
  });

  it('mostra o aviso com o email da conta', async () => {
    renderPendente();
    expect(screen.getByText(/Confirme seu email/)).toBeInTheDocument();
    expect(await screen.findByText('ana@x.com')).toBeInTheDocument();
  });

  it('some sozinho se a conta já foi confirmada em outro aparelho', async () => {
    vi.mocked(accountApi.get).mockResolvedValue(conta(true));
    renderPendente();
    await waitFor(() => expect(screen.queryByText(/Confirme seu email/)).not.toBeInTheDocument());
    expect(localStorage.getItem('emailConfirmado')).toBe('true');
  });

  it('reenviar manda um link novo e avisa; cedo demais mostra quanto falta', async () => {
    const user = userEvent.setup();
    renderPendente();

    await user.click(screen.getByRole('button', { name: 'Reenviar email' }));
    expect(accountApi.reenviarConfirmacao).toHaveBeenCalled();
    expect(await screen.findByText(/Enviamos um novo link/)).toBeInTheDocument();

    vi.mocked(accountApi.reenviarConfirmacao).mockRejectedValue(
      new ApiError('Acabamos de enviar um email. Aguarde 40 segundos para pedir outro.', 429, 'EMAIL_CONFIRM_TOO_SOON'),
    );
    await user.click(screen.getByRole('button', { name: 'Reenviar email' }));
    expect(await screen.findByText(/Aguarde 40 segundos/)).toBeInTheDocument();
  });

  it('"Já confirmei" confere no servidor', async () => {
    const user = userEvent.setup();
    renderPendente();
    await screen.findByText('ana@x.com');

    await user.click(screen.getByRole('button', { name: 'Já confirmei' }));
    expect(await screen.findByText(/Ainda não recebemos a confirmação/)).toBeInTheDocument();

    vi.mocked(accountApi.get).mockResolvedValue(conta(true));
    await user.click(screen.getByRole('button', { name: 'Já confirmei' }));
    await waitFor(() => expect(screen.queryByText(/Confirme seu email/)).not.toBeInTheDocument());
  });
});
