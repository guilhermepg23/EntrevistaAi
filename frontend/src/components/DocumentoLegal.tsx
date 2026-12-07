import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { TERMOS_ATUALIZADOS_EM } from '../lib/legal';

// Moldura das páginas /termos e /privacidade: públicas, abertas logado ou não,
// com a data da versão no topo e o link para o outro documento no fim.
export function DocumentoLegal({ titulo, children }: { titulo: string; children: ReactNode }) {
  const outro = titulo === 'Termos de uso'
    ? { to: '/privacidade', texto: 'Política de privacidade' }
    : { to: '/termos', texto: 'Termos de uso' };

  return (
    <article className="documento-legal">
      <h1>{titulo}</h1>
      <p className="documento-legal-data">Última atualização: {TERMOS_ATUALIZADOS_EM}</p>
      {children}
      <p className="documento-legal-rodape">
        Veja também: <Link to={outro.to}>{outro.texto}</Link>
      </p>
    </article>
  );
}
