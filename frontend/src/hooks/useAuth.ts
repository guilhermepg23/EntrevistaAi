import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { createElement } from 'react';
import type { TipoConta } from '../types/interview';
import { recarregarPagina } from '../lib/navegador';
import { tokenVencido } from '../lib/jwt';
import { esquecerTermos } from '../lib/legal';

const TOKEN_KEY = 'token';
const NOME_KEY = 'nome';
const TIPO_KEY = 'tipo';
const EMAIL_CONFIRMADO_KEY = 'emailConfirmado';
export const SESSION_EXPIRED_EVENT = 'auth:session-expired';
// Disparado pelo client quando a API responde 403 EMAIL_NOT_CONFIRMED: a sessão
// passa a mostrar o aviso de confirmar o email.
export const EMAIL_NAO_CONFIRMADO_EVENT = 'auth:email-nao-confirmado';

interface AuthContextValue {
  isAuthenticated: boolean;
  nome: string | null;
  // Decide o conjunto de telas (ver App.tsx). Só navegação: quem barra o acesso
  // de verdade é o backend (SecurityConfig responde 403 pro tipo errado).
  tipo: TipoConta;
  sessionExpired: boolean;
  // false depois do cadastro comum, até abrir o link do email (v1.4, item 3).
  // Só decide o aviso no topo: quem barra as ações é o backend.
  emailConfirmado: boolean;
  login: (token: string, nome: string, tipo: TipoConta, emailConfirmado?: boolean) => void;
  setEmailConfirmado: (confirmado: boolean) => void;
  logout: () => void;
  clearSessionExpired: () => void;
  // Atualiza só o nome exibido (header, saudações) depois de editar o perfil na
  // tela de conta — o token continua o mesmo (não carrega o nome).
  updateNome: (nome: string) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

// Sessões abertas antes da escolha de tipo no cadastro não têm "tipo" no
// storage — e toda conta dessa época era de candidato.
function lerTipo(): TipoConta {
  return localStorage.getItem(TIPO_KEY) === 'RECRUTADOR' ? 'RECRUTADOR' : 'CANDIDATO';
}

// Sessões anteriores à confirmação de email não têm a chave, e toda conta
// dessa época conta como confirmada.
function lerEmailConfirmado(): boolean {
  return localStorage.getItem(EMAIL_CONFIRMADO_KEY) !== 'false';
}

function limparSessao() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(NOME_KEY);
  localStorage.removeItem(TIPO_KEY);
  localStorage.removeItem(EMAIL_CONFIRMADO_KEY);
  esquecerTermos();
}

// Sessão que venceu enquanto o app estava fechado: o estado inicial já nasce
// deslogado (o topo não abre com o nome e o menu da conta antiga) e o login
// avisa "sua sessão expirou". Só lê; quem limpa o storage é um efeito no
// AuthProvider, porque o StrictMode roda os inicializadores duas vezes.
function sessaoVencida(): boolean {
  const token = localStorage.getItem(TOKEN_KEY);
  return token !== null && tokenVencido(token);
}

// Context (não useState solto) de propósito: login/logout precisam ser vistos
// por TODOS os componentes que consultam auth (Layout, ProtectedRoute) na
// mesma renderização — com hooks independentes cada um tinha seu próprio
// estado e o header nunca sabia que o usuário tinha acabado de logar.
export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessionExpired, setSessionExpired] = useState(sessaoVencida);
  const [nome, setNome] = useState<string | null>(() => (sessaoVencida() ? null : localStorage.getItem(NOME_KEY)));
  const [tipo, setTipo] = useState<TipoConta>(() => (sessaoVencida() ? 'CANDIDATO' : lerTipo()));
  const [emailConfirmado, setEmailConfirmadoState] = useState(lerEmailConfirmado);
  const [isAuthenticated, setIsAuthenticated] = useState(
    () => localStorage.getItem(TOKEN_KEY) !== null && !sessaoVencida(),
  );

  // Tira do storage a sessão vencida que o estado inicial já ignorou.
  useEffect(() => {
    if (sessaoVencida()) limparSessao();
  }, []);

  const logout = useCallback(() => {
    limparSessao();
    setNome(null);
    setTipo('CANDIDATO');
    setEmailConfirmadoState(true);
    setIsAuthenticated(false);
  }, []);

  const setEmailConfirmado = useCallback((confirmado: boolean) => {
    localStorage.setItem(EMAIL_CONFIRMADO_KEY, String(confirmado));
    setEmailConfirmadoState(confirmado);
  }, []);

  const login = useCallback((token: string, nomeRecebido: string, tipoRecebido: TipoConta, confirmado = true) => {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(NOME_KEY, nomeRecebido);
    localStorage.setItem(TIPO_KEY, tipoRecebido);
    localStorage.setItem(EMAIL_CONFIRMADO_KEY, String(confirmado));
    setEmailConfirmadoState(confirmado);
    setNome(nomeRecebido);
    setTipo(tipoRecebido);
    setIsAuthenticated(true);
    setSessionExpired(false);
  }, []);

  const clearSessionExpired = useCallback(() => setSessionExpired(false), []);

  const updateNome = useCallback((novoNome: string) => {
    localStorage.setItem(NOME_KEY, novoNome);
    setNome(novoNome);
  }, []);

  // interviewApi dispara este evento quando uma chamada volta 401/403 sem
  // corpo de erro de negócio (ver handleResponse em api/interviewApi.ts) —
  // ou seja, token ausente/expirado/inválido, não uma regra de negócio.
  useEffect(() => {
    function handleSessionExpired() {
      logout();
      setSessionExpired(true);
    }
    window.addEventListener(SESSION_EXPIRED_EVENT, handleSessionExpired);
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, handleSessionExpired);
  }, [logout]);

  useEffect(() => {
    const aoBarrar = () => setEmailConfirmado(false);
    window.addEventListener(EMAIL_NAO_CONFIRMADO_EVENT, aoBarrar);
    return () => window.removeEventListener(EMAIL_NAO_CONFIRMADO_EVENT, aoBarrar);
  }, [setEmailConfirmado]);

  // Aba que ficou aberta até a sessão vencer (ex.: de um dia para o outro):
  // ao voltar para ela, sai na hora, em vez de esperar a próxima chamada à API.
  useEffect(() => {
    function aoVoltarParaAba() {
      if (document.visibilityState !== 'visible') return;
      const token = localStorage.getItem(TOKEN_KEY);
      if (token !== null && tokenVencido(token)) {
        logout();
        setSessionExpired(true);
      }
    }
    document.addEventListener('visibilitychange', aoVoltarParaAba);
    return () => document.removeEventListener('visibilitychange', aoVoltarParaAba);
  }, [logout]);

  // O token fica no localStorage, que é um só para todas as abas. Se outra aba
  // entra com outra conta (ou sai), esta passaria a mandar o token novo com as
  // telas da conta antiga — ex.: telas da empresa com token de candidato, e
  // tudo volta 403 ACCESS_DENIED_ACCOUNT_TYPE. Recarregar faz a aba assumir a
  // conta atual (ou ir pro login). O evento "storage" só chega nas OUTRAS abas.
  useEffect(() => {
    function handleStorage(e: StorageEvent) {
      if (e.key === TOKEN_KEY && e.newValue !== e.oldValue) {
        recarregarPagina();
      }
    }
    window.addEventListener('storage', handleStorage);
    return () => window.removeEventListener('storage', handleStorage);
  }, []);

  return createElement(
    AuthContext.Provider,
    {
      value: {
        isAuthenticated, nome, tipo, sessionExpired, emailConfirmado,
        login, logout, clearSessionExpired, updateNome, setEmailConfirmado,
      },
    },
    children
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth precisa ser usado dentro de <AuthProvider>');
  return ctx;
}
