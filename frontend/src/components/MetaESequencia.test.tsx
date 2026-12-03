import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MetaESequencia } from './MetaESequencia';
import { interviewApi } from '../api/interviewApi';
import type { Interview, MetaTreino } from '../types/interview';
import { diaLocal } from '../lib/progresso';

vi.mock('../api/interviewApi', () => ({
  interviewApi: { meta: vi.fn(), salvarMeta: vi.fn(), removerMeta: vi.fn() },
}));

function diasAtras(n: number): Date {
  const d = new Date();
  d.setHours(12, 0, 0, 0);
  d.setDate(d.getDate() - n);
  return d;
}

function treino(n: number): Interview {
  const fim = diasAtras(n).toISOString();
  return {
    id: `t-${n}`, stack: 'Java', nivel: 'pleno', status: 'FINALIZADA', totalPerguntas: 5,
    perguntasRespondidas: 5, criadoEm: fim, origem: 'TREINO', finalizadoEm: fim,
  };
}

function meta(o: Partial<MetaTreino> = {}): MetaTreino {
  const daqui5 = new Date();
  daqui5.setDate(daqui5.getDate() + 5);
  return {
    titulo: 'Entrevista na Acme', dataAlvo: diaLocal(daqui5), treinosAlvo: 4,
    criadoEm: diasAtras(3).toISOString(), lembretes: true, ...o,
  };
}

describe('MetaESequencia', () => {
  beforeEach(() => {
    vi.mocked(interviewApi.meta).mockReset().mockResolvedValue(null);
    vi.mocked(interviewApi.salvarMeta).mockReset();
    vi.mocked(interviewApi.removerMeta).mockReset().mockResolvedValue(undefined);
  });
  afterEach(() => vi.clearAllMocks());

  it('mostra a sequência de dias e o convite para criar uma meta', async () => {
    render(<MetaESequencia treinos={[treino(0), treino(1), treino(4)]} />);

    expect(screen.getByText('dias seguidos', { exact: false })).toHaveTextContent('2 dias seguidos');
    expect(screen.getByText('Treino de hoje feito. Volte amanhã para continuar.')).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: 'Definir uma meta' })).toBeInTheDocument();
  });

  it('cria uma meta pelo formulário', async () => {
    const user = userEvent.setup();
    const salva = meta();
    vi.mocked(interviewApi.salvarMeta).mockResolvedValue(salva);
    render(<MetaESequencia treinos={[]} />);

    await user.click(await screen.findByRole('button', { name: 'Definir uma meta' }));
    await user.type(screen.getByLabelText('Objetivo'), 'Entrevista na Acme');
    await user.type(screen.getByLabelText('Data'), salva.dataAlvo);
    await user.clear(screen.getByLabelText('Treinos até lá'));
    await user.type(screen.getByLabelText('Treinos até lá'), '4');

    expect(screen.getByLabelText(/Receber lembretes por email/)).toBeChecked();
    await user.click(screen.getByLabelText(/Receber lembretes por email/));
    await user.click(screen.getByRole('button', { name: 'Salvar meta' }));

    expect(interviewApi.salvarMeta).toHaveBeenCalledWith({ titulo: 'Entrevista na Acme', dataAlvo: salva.dataAlvo, treinosAlvo: 4, lembretes: false });
    // Sem sequência ainda: a meta salva aparece na linha compacta.
    expect(await screen.findByText(/Entrevista na Acme em 5 dias · 0 de 4 treinos/)).toBeInTheDocument();
  });

  it('sem sequência nem recorde, mostra a versão compacta de uma linha', async () => {
    vi.mocked(interviewApi.meta).mockResolvedValue(meta({ treinosAlvo: 3 }));
    render(<MetaESequencia treinos={[]} />);

    const linha = await screen.findByText(/0 dias seguidos/);
    expect(linha.closest('p')).toHaveTextContent('0 dias seguidos · Entrevista na Acme em 5 dias · 0 de 3 treinos');
    expect(screen.getByRole('button', { name: 'Editar' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Remover' })).toBeInTheDocument();
    // Sem os 7 dias nem a barra do cartão completo.
    expect(screen.queryByRole('list', { name: 'Últimos 7 dias' })).not.toBeInTheDocument();
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument();
  });

  it('compacta sem meta convida a definir uma, e Editar abre o formulário completo', async () => {
    const user = userEvent.setup();
    vi.mocked(interviewApi.meta).mockResolvedValueOnce(null).mockResolvedValueOnce(meta());
    const { unmount } = render(<MetaESequencia treinos={[]} />);
    expect((await screen.findByText(/0 dias seguidos/)).closest('p'))
      .toHaveTextContent('0 dias seguidos · Conclua um treino para começar uma sequência.');
    expect(screen.getByRole('button', { name: 'Definir uma meta' })).toBeInTheDocument();
    unmount();

    render(<MetaESequencia treinos={[]} />);
    await user.click(await screen.findByRole('button', { name: 'Editar' }));
    expect(screen.getByLabelText('Objetivo')).toHaveValue('Entrevista na Acme');
  });

  it('mostra o progresso da meta com os treinos feitos depois de criá-la', async () => {
    vi.mocked(interviewApi.meta).mockResolvedValue(meta());
    render(<MetaESequencia treinos={[treino(0), treino(1), treino(10)]} />);

    expect(await screen.findByText('Entrevista na Acme')).toBeInTheDocument();
    expect(screen.getByText(/faltam 5 dias/)).toBeInTheDocument();
    expect(screen.getByRole('progressbar', { name: 'Progresso da meta' })).toHaveAttribute('aria-valuenow', '2');
    expect(screen.getByText(/Faltam 2 treinos/)).toBeInTheDocument();
  });

  it('remove a meta', async () => {
    const user = userEvent.setup();
    vi.mocked(interviewApi.meta).mockResolvedValue(meta());
    render(<MetaESequencia treinos={[]} />);

    await user.click(await screen.findByRole('button', { name: 'Remover' }));

    expect(interviewApi.removerMeta).toHaveBeenCalled();
    expect(await screen.findByRole('button', { name: 'Definir uma meta' })).toBeInTheDocument();
  });
});
