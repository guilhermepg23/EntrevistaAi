import { useEffect, useRef, useState } from 'react';
import { accountApi } from '../api/accountApi';
import { useAuth } from '../hooks/useAuth';
import { marcarTermosEmDia, termosEmDiaNesteNavegador } from '../lib/legal';

// Aviso para quem já tinha conta antes dos Termos de uso e da Política de
// privacidade (ou quando o texto muda): cobre a tela até a pessoa aceitar ou
// sair. Quem acabou de se cadastrar já aceitou na própria caixa do cadastro.
//
// Consulta GET /account uma vez por sessão; depois do aceite, o navegador
// lembra (lib/legal) e não pergunta de novo.
export function AvisoTermos({ onSair }: { onSair: () => void }) {
  const { isAuthenticated } = useAuth();
  const [pendente, setPendente] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const titulo = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    if (!isAuthenticated || termosEmDiaNesteNavegador()) {
      setPendente(false);
      return;
    }
    let ativo = true;
    accountApi.get()
      .then(conta => {
        if (!ativo) return;
        if (conta.termosPendentes) setPendente(true);
        else marcarTermosEmDia();
      })
      // Falhou a consulta: não trava o app; tenta de novo na próxima visita.
      .catch(() => {});
    return () => { ativo = false; };
  }, [isAuthenticated]);

  useEffect(() => {
    if (pendente) titulo.current?.focus();
  }, [pendente]);

  if (!pendente) return null;

  async function aceitar() {
    setOcupado(true);
    setErro(null);
    try {
      await accountApi.aceitarTermos();
      marcarTermosEmDia();
      setPendente(false);
    } catch (err) {
      setErro(err instanceof Error ? err.message : 'Não foi possível registrar o aceite agora.');
    } finally {
      setOcupado(false);
    }
  }

  return (
    <div className="aviso-termos-fundo">
      <div className="aviso-termos" role="dialog" aria-modal="true" aria-labelledby="aviso-termos-titulo">
        <h2 id="aviso-termos-titulo" ref={titulo} tabIndex={-1}>Termos de uso e privacidade</h2>
        <p>
          O Entrevix agora tem <a href="/termos" target="_blank" rel="noopener">Termos de uso</a> e
          uma <a href="/privacidade" target="_blank" rel="noopener">Política de privacidade</a>,
          que explicam quais dados usamos, para quê e quais são os seus direitos.
          Para continuar usando a sua conta, leia e aceite os dois.
        </p>
        <p className="aviso-termos-nota">
          Se não concordar, você pode sair e excluir a conta em Minha conta.
        </p>
        {erro && <p className="erro" role="alert">{erro}</p>}
        <div className="aviso-termos-acoes">
          <button type="button" onClick={aceitar} disabled={ocupado}>
            {ocupado ? 'Registrando...' : 'Li e aceito'}
          </button>
          <button type="button" className="botao-secundario" onClick={onSair} disabled={ocupado}>
            Sair
          </button>
        </div>
      </div>
    </div>
  );
}
