// Dados dos Termos de uso e da Política de privacidade (LGPD), num lugar só.
//
// TERMOS_VERSAO precisa ser igual a TermosDeUso.VERSAO_ATUAL no backend. Ao
// mudar o texto de forma relevante, troque as duas: quem aceitou a versão
// anterior volta a ver o aviso para aceitar a nova.
export const TERMOS_VERSAO = '2026-12-07';

// Data mostrada no topo das páginas ("Última atualização").
export const TERMOS_ATUALIZADOS_EM = '7 de dezembro de 2026';

// Controlador dos dados (art. 5º, VI da LGPD): quem mantém o Entrevix.
export const CONTROLADOR_NOME = 'Guilherme Pereira Gonçalves';

// Canal para pedidos de privacidade (acesso, correção, exclusão etc.).
export const CONTATO_PRIVACIDADE = 'guipereirag9@gmail.com';

// Guarda no navegador que esta sessão já está com os Termos em dia, para o
// aviso não consultar o servidor a cada página. A chave leva a versão: com
// texto novo, a consulta volta a acontecer. É só um atalho: quem decide é o
// backend (termosPendentes em GET /account).
const CHAVE = `termosAceitos:${TERMOS_VERSAO}`;

export function termosEmDiaNesteNavegador(): boolean {
  return localStorage.getItem(CHAVE) === 'true';
}

export function marcarTermosEmDia() {
  localStorage.setItem(CHAVE, 'true');
}

export function esquecerTermos() {
  localStorage.removeItem(CHAVE);
}
