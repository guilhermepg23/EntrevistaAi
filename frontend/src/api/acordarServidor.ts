import { API_BASE } from './config';

// Cold start do Render (v1.4, item 4): parado por 15 min, o backend grátis
// dorme e leva ~50 s para acordar. O monitor externo (UptimeRobot chamando
// /health a cada 5 min) mantém ele acordado; isto é a segunda linha: assim que
// o site abre, já cutuca o servidor, que vai acordando enquanto a pessoa lê a
// página inicial ou digita o login. A resposta não importa.
export function acordarServidor() {
  fetch(`${API_BASE}/health`, { method: 'GET', cache: 'no-store' }).catch(() => {});
}
