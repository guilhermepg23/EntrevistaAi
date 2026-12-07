import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AvisoTermos } from './AvisoTermos';
import { renderWithProviders } from '../test-utils';
import { accountApi } from '../api/accountApi';
import { marcarTermosEmDia, termosEmDiaNesteNavegador } from '../lib/legal';
import type { AccountDetails } from '../types/interview';

vi.mock('../api/accountApi', () => ({
  accountApi: { get: vi.fn(), aceitarTermos: vi.fn() },
}));

function conta(termosPendentes: boolean): AccountDetails {
  return {
    nome: 'Ana', email: 'ana@x.com', cpfMascarado: null, criadoEm: null, tipo: 'CANDIDATO',
    nomeEmpresa: null, papelEmpresa: null, emailConfirmado: true, termosPendentes,
  };
}

const LOGADA = { auth: { token: 't', nome: 'Ana', tipo: 'CANDIDATO' as const } };

describe('AvisoTermos', () => {
  beforeEach(() => {
    vi.mocked(accountApi.get).mockReset().mockResolvedValue(conta(true));
    vi.mocked(accountApi.aceitarTermos).mockReset().mockResolvedValue(conta(false));
  });
  afterEach(() => localStorage.clear());

  it('conta antiga, sem aceite: cobre a tela com o aviso e os links dos documentos', async () => {
    renderWithProviders(<AvisoTermos onSair={vi.fn()} />, LOGADA);

    expect(await screen.findByRole('dialog', { name: 'Termos de uso e privacidade' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Termos de uso' })).toHaveAttribute('href', '/termos');
    expect(screen.getByRole('link', { name: 'Política de privacidade' })).toHaveAttribute('href', '/privacidade');
  });

  it('"Li e aceito" registra no servidor, fecha o aviso e o navegador passa a lembrar', async () => {
    const user = userEvent.setup();
    renderWithProviders(<AvisoTermos onSair={vi.fn()} />, LOGADA);

    await user.click(await screen.findByRole('button', { name: 'Li e aceito' }));

    expect(accountApi.aceitarTermos).toHaveBeenCalled();
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(termosEmDiaNesteNavegador()).toBe(true);
  });

  it('falha ao registrar: o aviso continua, com a mensagem', async () => {
    const user = userEvent.setup();
    vi.mocked(accountApi.aceitarTermos).mockRejectedValue(new Error('Sem conexão'));
    renderWithProviders(<AvisoTermos onSair={vi.fn()} />, LOGADA);

    await user.click(await screen.findByRole('button', { name: 'Li e aceito' }));

    expect(await screen.findByText('Sem conexão')).toBeInTheDocument();
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(termosEmDiaNesteNavegador()).toBe(false);
  });

  it('"Sair" chama a saída da conta', async () => {
    const user = userEvent.setup();
    const onSair = vi.fn();
    renderWithProviders(<AvisoTermos onSair={onSair} />, LOGADA);

    await user.click(await screen.findByRole('button', { name: 'Sair' }));

    expect(onSair).toHaveBeenCalled();
  });

  it('conta em dia: não mostra nada e lembra no navegador', async () => {
    vi.mocked(accountApi.get).mockResolvedValue(conta(false));
    renderWithProviders(<AvisoTermos onSair={vi.fn()} />, LOGADA);

    await waitFor(() => expect(termosEmDiaNesteNavegador()).toBe(true));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('já em dia neste navegador: nem consulta o servidor', () => {
    marcarTermosEmDia();
    renderWithProviders(<AvisoTermos onSair={vi.fn()} />, LOGADA);

    expect(accountApi.get).not.toHaveBeenCalled();
  });

  it('deslogado: não consulta nem mostra nada', () => {
    renderWithProviders(<AvisoTermos onSair={vi.fn()} />);

    expect(accountApi.get).not.toHaveBeenCalled();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });
});
