/// <reference types="vite/client" />

declare const __BUILD_ID__: string;
declare const __APP_VERSION__: string;

interface ImportMetaEnv {
  readonly VITE_API_URL: string;
  // Opcional: sem ela o Sentry fica desligado (ver lib/monitoramento.ts).
  readonly VITE_SENTRY_DSN?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
