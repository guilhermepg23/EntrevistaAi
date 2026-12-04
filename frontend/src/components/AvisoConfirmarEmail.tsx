import { useEffect, useState } from 'react';
import { accountApi } from '../api/accountApi';
import { useAuth } from '../hooks/useAuth';

// Aviso no topo para quem ainda não confirmou o email (v1.4, item 3). A conta
// entra e navega, mas o backend barra começar treino, revisar currículo e
// criar ou convidar em testes até a pessoa abrir o link do email.
export function AvisoConfirmarEmail() {
  const { isAuthenticated, emailConfirmado, setEmailConfirmado } = useAuth();
  const [email, setEmail] = useState<string | null>(null);
  const [mensagem, setMensagem] = useState<string | null>(null);
  const [ocupado, setOcupado] = useState(false);

  const pendente = isAuthenticated && !emailConfirmado;

  // Ao aparecer, confere no servidor: a pessoa pode ter confirmado em outro
  // aparelho ou aba. Também traz o email para o texto do aviso.
  useEffect(() => {
    if (!pendente) return;
    let ativo = true;
    accountApi.get()
      .then(conta => {
        if (!ativo) return;
        if (conta.emailConfirmado !== false) setEmailConfirmado(true);
        else setEmail(conta.email);
      })
      .catch(() => { /* o aviso continua; os botões tentam de novo */ });
    return () => { ativo = false; };
  }, [pendente, setEmailConfirmado]);

  if (!pendente) return null;

  async function reenviar() {
    setOcupado(true);
    setMensagem(null);
    try {
      await accountApi.reenviarConfirmacao();
      setMensagem('Enviamos um novo link. Confira também a caixa de spam.');
    } catch (err) {
      setMensagem(err instanceof Error ? err.message : 'Não foi possível reenviar agora.');
    } finally {
      setOcupado(false);
    }
  }

  async function jaConfirmei() {
    setOcupado(true);
    setMensagem(null);
    try {
      const conta = await accountApi.get();
      if (conta.emailConfirmado !== false) setEmailConfirmado(true);
      else setMensagem('Ainda não recebemos a confirmação. Abra o link que enviamos por email.');
    } catch (err) {
      setMensagem(err instanceof Error ? err.message : 'Não foi possível conferir agora.');
    } finally {
      setOcupado(false);
    }
  }

  return (
    <div className="aviso-confirmar-email" role="status">
      <p>
        <strong>Confirme seu email.</strong>{' '}
        Enviamos um link para {email ? <strong>{email}</strong> : 'o seu email'}. Até lá, você navega
        normalmente, mas não começa treinos nem cria testes.
      </p>
      <div className="aviso-confirmar-email-acoes">
        <button type="button" onClick={reenviar} disabled={ocupado}>Reenviar email</button>
        <button type="button" className="botao-secundario" onClick={jaConfirmei} disabled={ocupado}>
          Já confirmei
        </button>
      </div>
      {mensagem && <p className="aviso-confirmar-email-msg" aria-live="polite">{mensagem}</p>}
    </div>
  );
}
