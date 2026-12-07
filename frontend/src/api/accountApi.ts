import type { AccountDetails } from '../types/interview';
import { API_BASE, apiFetch, authHeaders, authHeadersMultipart, handleResponse } from './client';

export const accountApi = {
  get: () =>
    apiFetch(`${API_BASE}/account`, { headers: authHeaders() })
      .then(res => handleResponse<AccountDetails>(res)),

  updateNome: (nome: string) =>
    apiFetch(`${API_BASE}/account`, {
      method: 'PATCH',
      headers: authHeaders(),
      body: JSON.stringify({ nome }),
    }).then(res => handleResponse<AccountDetails>(res)),

  // Foto do recrutador: PUT multipart (campo "arquivo"), já reduzida no navegador.
  uploadFoto: (imagem: Blob) => {
    const form = new FormData();
    form.append('arquivo', imagem, 'foto');
    return apiFetch(`${API_BASE}/account/foto`, {
      method: 'PUT',
      headers: authHeadersMultipart(),
      body: form,
    }).then(res => handleResponse<AccountDetails>(res));
  },

  removeFoto: () =>
    apiFetch(`${API_BASE}/account/foto`, {
      method: 'DELETE',
      headers: authHeaders(),
    }).then(res => handleResponse<AccountDetails>(res)),

  // Manda de novo o link de confirmação. Menos de 1 min depois do último: 429
  // EMAIL_CONFIRM_TOO_SOON, com a mensagem de quanto falta.
  // Aceite dos Termos de uso e da Política de privacidade por quem já tinha conta.
  aceitarTermos: () =>
    apiFetch(`${API_BASE}/account/termos`, {
      method: 'POST',
      headers: authHeaders(),
    }).then(res => handleResponse<AccountDetails>(res)),

  reenviarConfirmacao: () =>
    apiFetch(`${API_BASE}/account/confirm-email/resend`, {
      method: 'POST',
      headers: authHeaders(),
    }).then(res => handleResponse<void>(res)),

  changePassword: (senhaAtual: string, novaSenha: string) =>
    apiFetch(`${API_BASE}/account/change-password`, {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify({ senhaAtual, novaSenha }),
    }).then(res => handleResponse<void>(res)),

  remove: () =>
    apiFetch(`${API_BASE}/account`, {
      method: 'DELETE',
      headers: authHeaders(),
    }).then(res => handleResponse<void>(res)),
};
