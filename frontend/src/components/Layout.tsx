import { useEffect, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { useCompany } from '../hooks/useCompany';
import { varsModoEmpresa } from '../lib/cor';
import { limparRascunhos } from '../lib/rascunho';
import { AjudaChat } from './AjudaChat';
import { AvisoConfirmarEmail } from './AvisoConfirmarEmail';
import { AvisoNovaVersao } from './AvisoNovaVersao';
import { AvisoTermos } from './AvisoTermos';
import { LogoEmpresa } from './LogoEmpresa';

// Rotas onde "Voltar" não faz sentido: a home é a raiz de quem está logado, e
// o login é pra onde o ProtectedRoute manda quem não está — voltar dali só
// criaria loop.
const SEM_VOLTAR = new Set(['/', '/login']);

// A entrevista em si (não o relatório): ali o botão de ajuda cobriria o campo
// de resposta, e a atenção da pessoa está na pergunta.
const ROTA_ENTREVISTA = /^\/interview\/[^/]+\/?$/;

const ROTAS_DE_ACESSO = new Set(['/login', '/register']);

// Onde o aviso dos Termos não cobre a tela: as próprias páginas dos documentos
// (para ler antes de aceitar) e Minha conta (para quem prefere excluir a conta).
const SEM_AVISO_TERMOS = new Set(['/termos', '/privacidade', '/conta']);

function BackButton() {
  const navigate = useNavigate();

  function voltar() {
    // O react-router guarda em window.history.state.idx o índice da entrada
    // atual na pilha de histórico. idx > 0 = existe uma página anterior dentro
    // do app pra onde voltar; senão (ex.: link aberto direto), cai na home.
    const idx: number = window.history.state?.idx ?? 0;
    if (idx > 0) navigate(-1);
    // Deslogado também cai em "/": desde a v1.4 é a página inicial pública.
    else navigate('/', { replace: true });
  }

  return (
    <button type="button" className="header-back" onClick={voltar} aria-label="Voltar">
      <span aria-hidden="true">←</span>
      <span className="header-back-label">Voltar</span>
    </button>
  );
}

export function Layout({ children }: { children: ReactNode }) {
  const { isAuthenticated, nome, tipo, logout } = useAuth();
  const { company } = useCompany();
  const navigate = useNavigate();
  const location = useLocation();
  const [menuAberto, setMenuAberto] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  // Login e cadastro, deslogado: no lugar do "Voltar" (que podia levar de uma
  // tela de acesso para a outra), um link direto para a página inicial.
  const naTelaDeAcesso = !isAuthenticated && ROTAS_DE_ACESSO.has(location.pathname);
  const mostrarVoltar = !SEM_VOLTAR.has(location.pathname) && !naTelaDeAcesso;

  // Fecha o menu ao clicar fora dele.
  useEffect(() => {
    if (!menuAberto) return;
    function aoClicarFora(e: MouseEvent) {
      if (menuRef.current && !menuRef.current.contains(e.target as Node)) {
        setMenuAberto(false);
      }
    }
    document.addEventListener('mousedown', aoClicarFora);
    return () => document.removeEventListener('mousedown', aoClicarFora);
  }, [menuAberto]);

  function handleLogout() {
    setMenuAberto(false);
    limparRascunhos();
    logout();
    navigate('/login');
  }

  // Modo empresa: o recrutador vê outra paleta (a cor da marca da empresa ou,
  // sem ela, o verde-petróleo de .modo-empresa no CSS), o selo com o nome da
  // empresa e um menu próprio — de propósito bem diferente do candidato, pra
  // ninguém confundir os dois.
  const modoEmpresa = isAuthenticated && tipo === 'RECRUTADOR';
  const mostrarAjuda = isAuthenticated && !ROTA_ENTREVISTA.test(location.pathname);
  // Página inicial pública: mais larga que as telas do app.
  const paginaInicial = !isAuthenticated && location.pathname === '/';
  // Deslogado: "Entrar" e "Criar conta" no topo, menos nas próprias telas de
  // login e cadastro.
  const mostrarAcessoVisitante = !isAuthenticated && !ROTAS_DE_ACESSO.has(location.pathname);
  const classes = ['app-shell', modoEmpresa && 'modo-empresa', mostrarAjuda && 'com-ajuda', paginaInicial && 'pagina-inicial']
    .filter(Boolean).join(' ');
  const estiloMarca = modoEmpresa ? varsModoEmpresa(company?.corMarca) : undefined;

  return (
    <div className={classes} style={estiloMarca}>
      <div className="app-topo">
        <header className="app-header">
          <div className="header-left">
            {mostrarVoltar && <BackButton />}
            {naTelaDeAcesso && (
              <Link to="/" className="header-back" aria-label="Página inicial">
                <span aria-hidden="true">←</span>
                <span className="header-back-label">Página inicial</span>
              </Link>
            )}
            <Link to="/" className="brand">
              <span className="brand-mark" aria-hidden="true">Ex</span>
              <span className="brand-nome">Entrevix</span>
            </Link>
            {modoEmpresa && (
              <span className="selo-empresa">
                Modo empresa
                {company && <LogoEmpresa logoId={company.logoId} nome={company.nome} tamanho="pequena" />}
                {company && <span className="selo-empresa-nome">{company.nome}</span>}
              </span>
            )}
          </div>
          {mostrarAcessoVisitante && (
            <nav className="header-visitante" aria-label="Acesso">
              <Link to="/login" className="header-nav-link">Entrar</Link>
              <Link to="/register" className="botao-link header-criar-conta">Criar conta</Link>
            </nav>
          )}
          {isAuthenticated && (
            <div className="header-user">
              {tipo === 'CANDIDATO' && (
                <nav className="nav-candidato" aria-label="Candidato">
                  <NavLink to="/convites" className="header-nav-link">Convites</NavLink>
                  <NavLink to="/curriculo" className="header-nav-link">Analisar currículo</NavLink>
                </nav>
              )}
              {modoEmpresa && (
                <nav className="nav-empresa" aria-label="Modo empresa">
                  <NavLink to="/" end className="header-nav-link">Painel</NavLink>
                  <NavLink to="/empresa/testes" className="header-nav-link">Testes</NavLink>
                  <NavLink to="/empresa/equipe" className="header-nav-link">Equipe</NavLink>
                  <NavLink to="/empresa/configuracoes" className="header-nav-link">Empresa</NavLink>
                </nav>
              )}
              <div className="header-conta" ref={menuRef}>
                <button
                  type="button"
                  className="header-conta-trigger"
                  aria-haspopup="menu"
                  aria-expanded={menuAberto}
                  onClick={() => setMenuAberto(v => !v)}
                >
                  <span className="header-avatar" aria-hidden="true">
                    {nome ? nome.trim().charAt(0).toUpperCase() : '?'}
                  </span>
                  <span className="header-user-name">{nome}</span>
                  <span className="header-conta-caret" aria-hidden="true">▾</span>
                </button>
                {menuAberto && (
                  <div className="header-conta-menu" role="menu">
                    <Link to="/conta" role="menuitem" onClick={() => setMenuAberto(false)}>
                      {modoEmpresa ? 'Minha conta' : 'Detalhes da conta'}
                    </Link>
                    <Link to="/conta?tab=config" role="menuitem" onClick={() => setMenuAberto(false)}>
                      {modoEmpresa ? 'Configurações pessoais' : 'Configurações'}
                    </Link>
                    {modoEmpresa && (
                      <Link to="/empresa/configuracoes" role="menuitem" onClick={() => setMenuAberto(false)}>
                        Configurações da empresa
                      </Link>
                    )}
                    <button type="button" role="menuitem" onClick={handleLogout}>Sair</button>
                  </div>
                )}
              </div>
            </div>
          )}
        </header>
        <AvisoNovaVersao />
        {/* Fora da página do próprio link, que já mostra o resultado. */}
        {location.pathname !== '/confirmar-email' && <AvisoConfirmarEmail />}
      </div>
      <main className="app-main">{children}</main>
      {/* key: trocar de conta na mesma aba recomeça a conversa do zero. */}
      {mostrarAjuda && <AjudaChat key={tipo} tipo={tipo} />}
      {!SEM_AVISO_TERMOS.has(location.pathname) && <AvisoTermos onSair={handleLogout} />}
    </div>
  );
}
