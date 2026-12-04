// Monitoramento de erros do front (v1.4, item 5). Liga no build de produção
// (DSN abaixo) ou com VITE_SENTRY_DSN. A biblioteca do Sentry vem num pedaço
// separado do JS, baixado só com DSN: em dev, o site não carrega nada a mais.
//
// Sem dados pessoais: nada de usuário, e as URLs (da página, das chamadas à
// API, da navegação) saem sem query string e sem tokens. Os links de convite,
// de relatório público e de redefinir senha carregam segredos na URL, e quem
// visse o painel do Sentry poderia usá-los.

type SentryModulo = typeof import('@sentry/react');

let sentry: Promise<SentryModulo | null> | null = null;

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const TOKEN = /^[A-Za-z0-9_-]{20,}$/;

// Tira query string e âncora, e troca por "[token]" todo trecho do caminho que
// parece um token. Ids (UUID) ficam: ajudam a achar o registro do erro.
export function limparUrl(url: string): string {
  const semQuery = url.split(/[?#]/)[0];
  const m = /^([a-z][a-z0-9+.-]*:\/\/[^/]*)(.*)$/i.exec(semQuery);
  const base = m ? m[1] : '';
  const caminho = m ? m[2] : semQuery;
  return base + caminho
    .split('/')
    .map(p => (!UUID.test(p) && TOKEN.test(p) ? '[token]' : p))
    .join('/');
}

function limparCampo(obj: Record<string, unknown> | undefined, campo: string) {
  if (obj && typeof obj[campo] === 'string') obj[campo] = limparUrl(obj[campo] as string);
}

// DSN do projeto entrevix-frontend no Sentry. Fica no código porque a Vercel não
// entrega as variáveis ao build de produção (mesmo problema da VITE_API_URL, ver
// api/config.ts). Não é segredo: o DSN do front vai no JS de qualquer jeito e só
// permite enviar erros. Vale só no build de produção, para o `npm run dev` e os
// testes não mandarem nada; VITE_SENTRY_DSN, se vier, tem prioridade.
const DSN_PRODUCAO =
  'https://3fa737d8be34d0a294d4ee39390f5c32@o4512543477989376.ingest.us.sentry.io/4512543627345920';

export function iniciarMonitoramento(
  dsn: string | undefined = import.meta.env.VITE_SENTRY_DSN || (import.meta.env.PROD ? DSN_PRODUCAO : undefined),
) {
  if (!dsn || sentry) return;
  sentry = import('@sentry/react')
    .then(S => {
      S.init({
        dsn,
        release: `frontend-${__APP_VERSION__}`,
        environment: import.meta.env.MODE,
        // Nada de usuário, cookies, cabeçalhos, corpos nem query string.
        dataCollection: {
          userInfo: false, cookies: false, httpHeaders: false, httpBodies: [], urlQueryParams: false,
        },
        beforeSend(event) {
          delete event.user;
          if (event.request) {
            limparCampo(event.request as Record<string, unknown>, 'url');
            delete event.request.query_string;
            delete event.request.cookies;
            // O Referer repete a URL da página anterior, com token e tudo.
            if (event.request.headers) delete event.request.headers.Referer;
          }
          return event;
        },
        beforeBreadcrumb(crumb) {
          const dados = crumb.data as Record<string, unknown> | undefined;
          limparCampo(dados, 'url');
          limparCampo(dados, 'from');
          limparCampo(dados, 'to');
          return crumb;
        },
      });
      return S;
    })
    .catch(() => null);
}

export function reportarErro(erro: unknown, contexto?: Record<string, string>) {
  sentry?.then(S => S?.captureException(erro, contexto ? { extra: contexto } : undefined));
}
