import { screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { TermosPage } from './TermosPage';
import { PrivacidadePage } from './PrivacidadePage';
import { renderWithProviders } from '../test-utils';
import { CONTATO_PRIVACIDADE, CONTROLADOR_NOME, TERMOS_ATUALIZADOS_EM } from '../lib/legal';

describe('Termos de uso e Política de privacidade', () => {
  it('Termos: título, data da versão, quem mantém e link para a Política', () => {
    renderWithProviders(<TermosPage />, { route: '/termos' });

    expect(screen.getByRole('heading', { level: 1, name: 'Termos de uso' })).toBeInTheDocument();
    expect(screen.getByText(`Última atualização: ${TERMOS_ATUALIZADOS_EM}`)).toBeInTheDocument();
    expect(screen.getByText(CONTROLADOR_NOME)).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: 'Política de privacidade' })[0]).toHaveAttribute('href', '/privacidade');
  });

  it('Política: controlador, canal de contato e direitos do titular', () => {
    renderWithProviders(<PrivacidadePage />, { route: '/privacidade' });

    expect(screen.getByRole('heading', { level: 1, name: 'Política de privacidade' })).toBeInTheDocument();
    expect(screen.getByText(CONTROLADOR_NOME)).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: CONTATO_PRIVACIDADE })[0])
      .toHaveAttribute('href', `mailto:${CONTATO_PRIVACIDADE}`);
    expect(screen.getByRole('heading', { name: '7. Seus direitos' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Termos de uso' })).toHaveAttribute('href', '/termos');
  });
});
