import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { authApi } from '../api/authApi';
import { accountApi } from '../api/accountApi';
import { useAuth } from '../hooks/useAuth';
import { Carregando } from '../components/HintServidor';

type Estado = 'confirmando' | 'confirmado' | 'erro';

// Link do email de confirmação (/confirmar-email?token=...). Público: o link
// pode ser aberto em outro aparelho, sem login. Confirma assim que abre.
export function ConfirmarEmailPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') ?? '';
  const { isAuthenticated, setEmailConfirmado } = useAuth();
  const [estado, setEstado] = useState<Estado>(token ? 'confirmando' : 'erro');
  const [erro, setErro] = useState<string | null>(token ? null : 'Link inválido: falta o código de confirmação.');
  // O StrictMode roda o efeito duas vezes; a segunda chamada daria "link já
  // usado" logo depois de confirmar.
  const enviado = useRef(false);

  useEffect(() => {
    if (!token || enviado.current) return;
    enviado.current = true;
    authApi.confirmEmail(token)
      .then(() => setEstado('confirmado'))
      .catch(err => {
        setErro(err instanceof Error ? err.message : 'Não foi possível confirmar o email.');
        setEstado('erro');
      });
  }, [token]);

  // Logado neste navegador: tira o aviso do topo. Confere a conta em vez de
  // supor que o link era dela (pode estar logado com outra).
  useEffect(() => {
    if (estado !== 'confirmado' || !isAuthenticated) return;
    accountApi.get()
      .then(conta => setEmailConfirmado(conta.emailConfirmado !== false))
      .catch(() => {});
  }, [estado, isAuthenticated, setEmailConfirmado]);

  return (
    <div className="auth-page">
      <div className="auth-form">
        <h1>Confirmação de email</h1>
        {estado === 'confirmando' && <Carregando texto="Confirmando seu email..." />}
        {estado === 'confirmado' && (
          <>
            <p className="aviso-sucesso" role="status">Email confirmado. Agora você pode usar o Entrevix por completo.</p>
            <p className="auth-switch">
              {isAuthenticated ? <Link to="/">Ir para o início</Link> : <Link to="/login">Entrar</Link>}
            </p>
          </>
        )}
        {estado === 'erro' && (
          <>
            <p className="erro" role="alert">{erro}</p>
            <p className="auth-intro">
              {isAuthenticated
                ? 'Use "Reenviar email" no aviso do topo para receber um link novo.'
                : 'Entre na sua conta e use "Reenviar email" no aviso do topo para receber um link novo.'}
            </p>
            <p className="auth-switch">
              {isAuthenticated ? <Link to="/">Ir para o início</Link> : <Link to="/login">Entrar</Link>}
            </p>
          </>
        )}
      </div>
    </div>
  );
}
