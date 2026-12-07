import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { RegisterPage } from './RegisterPage';
import { ApiError } from '../api/client';
import { renderWithProviders } from '../test-utils';
import { authApi } from '../api/authApi';
import { useSlowRequestHint } from '../hooks/useSlowRequestHint';
import { termosEmDiaNesteNavegador } from '../lib/legal';

const navigateSpy = vi.fn();
vi.mock('react-router-dom', async (importOriginal) => {
  const actual = await importOriginal<typeof import('react-router-dom')>();
  return { ...actual, useNavigate: () => navigateSpy };
});

vi.mock('../api/authApi', () => ({
  authApi: { login: vi.fn(), register: vi.fn() },
}));

// Depois de cadastrar um recrutador, a sessão vira de recrutador e o
// CompanyProvider busca a empresa — não deve sair pra rede no teste.
vi.mock('../api/companyApi', () => ({
  companyApi: { get: vi.fn().mockReturnValue(new Promise(() => {})), invites: vi.fn() },
}));

// Gatilho por tempo coberto em useSlowRequestHint.test.ts.
vi.mock('../hooks/useSlowRequestHint', () => ({ useSlowRequestHint: vi.fn() }));

const CPF_VALIDO = '529.982.247-25';

describe('RegisterPage', () => {
  beforeEach(() => {
    navigateSpy.mockReset();
    vi.mocked(authApi.register).mockReset();
    vi.mocked(useSlowRequestHint).mockReset();
  });
  afterEach(() => localStorage.clear());

  async function preencher(
    user: ReturnType<typeof userEvent.setup>,
    { senha = 'segredo123', confirmar = 'segredo123', cpf = CPF_VALIDO } = {},
  ) {
    await user.type(screen.getByLabelText('Nome'), 'Bruno');
    await user.type(screen.getByLabelText('Email'), 'bruno@teste.com');
    await user.type(screen.getByLabelText('CPF'), cpf);
    await user.type(screen.getByLabelText('Senha'), senha);
    await user.type(screen.getByLabelText('Confirmar senha'), confirmar);
    await user.click(screen.getByRole('checkbox', { name: /Li e aceito/ }));
  }

  async function preencherEEnviar(user: ReturnType<typeof userEvent.setup>) {
    await preencher(user);
    await user.click(screen.getByRole('button', { name: 'Cadastrar' }));
  }

  it('formata o CPF enquanto digita', async () => {
    const user = userEvent.setup();
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await user.type(screen.getByLabelText('CPF'), '52998224725');
    expect(screen.getByLabelText('CPF')).toHaveValue('529.982.247-25');
  });

  it('cadastro com sucesso: chama register com o cpf só dígitos, loga e navega', async () => {
    const user = userEvent.setup();
    vi.mocked(authApi.register).mockResolvedValue({ token: 'tok-novo', nome: 'Bruno', tipo: 'CANDIDATO', emailConfirmado: false });
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencherEEnviar(user);

    await waitFor(() => expect(navigateSpy).toHaveBeenCalledWith('/'));
    // Sem mexer na escolha, o cadastro é de candidato.
    expect(authApi.register).toHaveBeenCalledWith({
      email: 'bruno@teste.com', senha: 'segredo123', nome: 'Bruno', tipo: 'CANDIDATO', cpf: '52998224725', aceitouTermos: true,
    });
    expect(localStorage.getItem('token')).toBe('tok-novo');
    // Cadastro comum: a sessão começa com o aviso de confirmar o email.
    expect(localStorage.getItem('emailConfirmado')).toBe('false');
  });

  it('vindo do link de um teste, manda o token do convite junto e volta pro teste', async () => {
    const user = userEvent.setup();
    vi.mocked(authApi.register).mockResolvedValue({ token: 'tok-novo', nome: 'Bruno', tipo: 'CANDIDATO', emailConfirmado: true });
    renderWithProviders(<RegisterPage />, { route: '/register?voltar=%2Fteste%2Ftok123' });

    await preencherEEnviar(user);

    await waitFor(() => expect(navigateSpy).toHaveBeenCalledWith('/teste/tok123'));
    expect(vi.mocked(authApi.register).mock.calls[0][0]).toMatchObject({ conviteTeste: 'tok123' });
    expect(localStorage.getItem('emailConfirmado')).toBe('true');
  });
  // Recrutador que funda a empresa: sem campo de CPF (nome da empresa
  // obrigatório, CNPJ opcional).
  async function preencherRecrutador(user: ReturnType<typeof userEvent.setup>, cnpj?: string) {
    await user.click(screen.getByRole('radio', { name: /Quero cadastrar minha empresa/ }));
    await user.type(screen.getByLabelText('Nome'), 'Bruno');
    await user.type(screen.getByLabelText('Nome da empresa'), 'Acme');
    await user.type(screen.getByLabelText('Email'), 'bruno@teste.com');
    if (cnpj) await user.type(screen.getByLabelText('CNPJ da empresa (opcional)'), cnpj);
    await user.type(screen.getByLabelText('Senha'), 'segredo123');
    await user.type(screen.getByLabelText('Confirmar senha'), 'segredo123');
    await user.click(screen.getByRole('checkbox', { name: /Li e aceito/ }));
    await user.click(screen.getByRole('button', { name: 'Cadastrar' }));
  }

  it('recrutador sem CNPJ: não pede CPF, cadastra como RECRUTADOR e guarda o tipo da sessão', async () => {
    const user = userEvent.setup();
    vi.mocked(authApi.register).mockResolvedValue({ token: 'tok-rh', nome: 'Bruno', tipo: 'RECRUTADOR', emailConfirmado: false });
    renderWithProviders(<RegisterPage />, { route: '/register' });

    expect(screen.getByRole('radio', { name: /Sou candidato/ })).toBeChecked();
    await preencherRecrutador(user);

    expect(screen.queryByLabelText('CPF')).not.toBeInTheDocument();
    await waitFor(() => expect(navigateSpy).toHaveBeenCalledWith('/'));
    expect(authApi.register).toHaveBeenCalledWith({
      email: 'bruno@teste.com', senha: 'segredo123', nome: 'Bruno', tipo: 'RECRUTADOR', nomeEmpresa: 'Acme', aceitouTermos: true,
    });
    expect(localStorage.getItem('tipo')).toBe('RECRUTADOR');
  });

  it('?perfil=empresa (vindo da página inicial): já abre no caminho de cadastrar a empresa', () => {
    renderWithProviders(<RegisterPage />, { route: '/register?perfil=empresa' });

    expect(screen.getByRole('radio', { name: /Quero cadastrar minha empresa/ })).toBeChecked();
    expect(screen.getByLabelText('Nome da empresa')).toBeInTheDocument();
  });

  it('recrutador com CNPJ: formata enquanto digita', async () => {
    const user = userEvent.setup();
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await user.click(screen.getByRole('radio', { name: /Quero cadastrar minha empresa/ }));
    await user.type(screen.getByLabelText('CNPJ da empresa (opcional)'), '11222333000181');

    expect(screen.getByLabelText('CNPJ da empresa (opcional)')).toHaveValue('11.222.333/0001-81');
  });

  it('recrutador com CNPJ: envia só os dígitos', async () => {
    const user = userEvent.setup();
    vi.mocked(authApi.register).mockResolvedValue({ token: 'tok-rh', nome: 'Bruno', tipo: 'RECRUTADOR', emailConfirmado: false });
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencherRecrutador(user, '11222333000181');

    await waitFor(() => expect(authApi.register).toHaveBeenCalledWith({
      email: 'bruno@teste.com', senha: 'segredo123', nome: 'Bruno', tipo: 'RECRUTADOR', nomeEmpresa: 'Acme', cnpj: '11222333000181', aceitouTermos: true,
    }));
  });

  it('recrutador de empresa já cadastrada: explica o convite de equipe e não oferece cadastro', async () => {
    const user = userEvent.setup();
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await user.click(screen.getByRole('radio', { name: /empresa já cadastrada/ }));

    const explicacao = screen.getByRole('region', { name: 'Como entrar na equipe da sua empresa' });
    expect(explicacao).toHaveTextContent('própria conta');
    expect(explicacao).toHaveTextContent('Equipe');
    expect(screen.queryByRole('button', { name: 'Cadastrar' })).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Email')).not.toBeInTheDocument();
    // Dá pra voltar e cadastrar normalmente.
    await user.click(screen.getByRole('radio', { name: /Sou candidato/ }));
    expect(screen.getByRole('button', { name: 'Cadastrar' })).toBeInTheDocument();
  });

  it('já logado: não mostra o formulário de cadastro', () => {
    renderWithProviders(<RegisterPage />, { route: '/register', auth: { token: 'tok', nome: 'Bruno' } });

    expect(screen.queryByRole('heading', { name: 'Criar conta' })).not.toBeInTheDocument();
  });

  it('recrutador com CNPJ inválido: mostra erro e nem chama a API', async () => {
    const user = userEvent.setup();
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencherRecrutador(user, '11222333000182');

    expect(await screen.findByText(/CNPJ inválido/)).toBeInTheDocument();
    expect(authApi.register).not.toHaveBeenCalled();
  });

  it('CPF inválido: mostra erro e nem chama a API', async () => {
    const user = userEvent.setup();
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencher(user, { cpf: '111.111.111-11' });
    await user.click(screen.getByRole('button', { name: 'Cadastrar' }));

    expect(await screen.findByText('CPF inválido. Confira os números.')).toBeInTheDocument();
    expect(authApi.register).not.toHaveBeenCalled();
    expect(navigateSpy).not.toHaveBeenCalled();
  });

  it('erro da API (ex.: email já usado) aparece na tela e não navega', async () => {
    const user = userEvent.setup();
    vi.mocked(authApi.register).mockRejectedValue(new Error('Email já cadastrado'));
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencherEEnviar(user);

    expect(await screen.findByText('Email já cadastrado')).toBeInTheDocument();
    expect(navigateSpy).not.toHaveBeenCalled();
  });

  it('sem aceitar os Termos: mostra erro na caixa e nem chama a API', async () => {
    const user = userEvent.setup();
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencher(user);
    // preencher marca a caixa; desmarca para simular quem não aceitou.
    await user.click(screen.getByRole('checkbox', { name: /Li e aceito/ }));
    await user.click(screen.getByRole('button', { name: 'Cadastrar' }));

    expect(await screen.findByText(/aceite os Termos de uso/)).toBeInTheDocument();
    expect(screen.getByRole('checkbox', { name: /Li e aceito/ })).toHaveAttribute('aria-invalid', 'true');
    expect(authApi.register).not.toHaveBeenCalled();
  });

  it('os links dos Termos e da Política abrem em outra aba, sem perder o formulário', () => {
    renderWithProviders(<RegisterPage />, { route: '/register' });

    expect(screen.getByRole('link', { name: 'Termos de uso' })).toHaveAttribute('target', '_blank');
    expect(screen.getByRole('link', { name: 'Política de privacidade' })).toHaveAttribute('href', '/privacidade');
  });

  it('cadastro com sucesso: o aviso dos Termos não aparece depois (o navegador lembra do aceite)', async () => {
    const user = userEvent.setup();
    vi.mocked(authApi.register).mockResolvedValue({ token: 'tok-novo', nome: 'Bruno', tipo: 'CANDIDATO', emailConfirmado: false });
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencherEEnviar(user);

    await waitFor(() => expect(navigateSpy).toHaveBeenCalledWith('/'));
    expect(termosEmDiaNesteNavegador()).toBe(true);
  });

  it('senha e confirmação diferentes: mostra erro e nem chama a API', async () => {
    const user = userEvent.setup();
    renderWithProviders(<RegisterPage />, { route: '/register' });

    await preencher(user, { senha: 'segredo123', confirmar: 'outra-coisa' });
    await user.click(screen.getByRole('button', { name: 'Cadastrar' }));

    expect(await screen.findByText('As senhas não conferem.')).toBeInTheDocument();
    expect(authApi.register).not.toHaveBeenCalled();
    expect(navigateSpy).not.toHaveBeenCalled();
  });

  it('renderiza o aviso de "servidor acordando" quando useSlowRequestHint indica lentidão', () => {
    vi.mocked(useSlowRequestHint).mockReturnValue(true);
    renderWithProviders(<RegisterPage />, { route: '/register' });

    expect(screen.getByText(/servidor está acordando/i)).toBeInTheDocument();
  });

  it('email já cadastrado: o erro aparece no campo de email', async () => {
    vi.mocked(authApi.register).mockRejectedValue(new ApiError('Email já cadastrado: ana@x.com', 409, 'AUTH_EMAIL_TAKEN'));
    renderWithProviders(<RegisterPage />);

    await userEvent.type(screen.getByLabelText('Nome'), 'Ana');
    await userEvent.type(screen.getByLabelText('Email'), 'ana@x.com');
    await userEvent.type(screen.getByLabelText('CPF'), '52998224725');
    await userEvent.type(screen.getByLabelText('Senha'), 'segredo1');
    await userEvent.type(screen.getByLabelText('Confirmar senha'), 'segredo1');
    await userEvent.click(screen.getByRole('checkbox', { name: /Li e aceito/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Cadastrar' }));

    const campo = await screen.findByLabelText(/^Email/);
    expect(campo).toHaveAttribute('aria-invalid', 'true');
    expect(campo.closest('label')).toHaveTextContent('Email já cadastrado: ana@x.com');

    await userEvent.type(campo, 'a');
    expect(campo).toHaveAttribute('aria-invalid', 'false');
    expect(screen.queryByText(/Email já cadastrado/)).not.toBeInTheDocument();
  });
});
