import type { AuthResponse, CandidateAssessmentInvite, PublicTeamInvite, TipoConta } from '../types/interview';
import { API_BASE, apiFetch, handleAuthResponse } from './client';

export interface RegisterDados {
  email: string;
  senha: string;
  nome: string;
  tipo: TipoConta;
  // Só dígitos.
  cpf?: string;
  // Recrutador: funda a empresa no cadastro (nome obrigatório, CNPJ opcional).
  nomeEmpresa?: string;
  cnpj?: string;
  // Token do link do teste (/teste/:token) quando o cadastro vem de lá: com o
  // convite para este email, a conta já nasce confirmada.
  conviteTeste?: string;
  // Caixa "Li e aceito os Termos de uso e a Política de privacidade" (LGPD).
  // O backend recusa o cadastro sem ela (400).
  aceitouTermos: boolean;
}

export const authApi = {
  // Objeto (não argumentos posicionais) porque os documentos variam com o tipo:
  // candidato manda cpf; recrutador pode mandar cnpj (opcional) e nunca cpf.
  register: (dados: RegisterDados) =>
    apiFetch(`${API_BASE}/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(dados),
    }).then(res => handleAuthResponse<AuthResponse>(res)),

  // Convite de equipe (públicas: o convidado ainda não tem conta). Convite
  // inválido/expirado/usado -> 404 COMPANY_INVITE_INVALID.
  getTeamInvite: (token: string) =>
    apiFetch(`${API_BASE}/auth/team-invites/${encodeURIComponent(token)}`)
      .then(res => handleAuthResponse<PublicTeamInvite>(res)),

  acceptTeamInvite: (token: string, nome: string, senha: string, aceitouTermos: boolean) =>
    apiFetch(`${API_BASE}/auth/team-invites/${encodeURIComponent(token)}/accept`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ nome, senha, aceitouTermos }),
    }).then(res => handleAuthResponse<AuthResponse>(res)),

  // Convite de teste de empresa (pública: quem abre o link pode não ter
  // conta). Vencido, cancelado ou já usado -> 404 ASSESSMENT_INVITE_INVALID.
  getAssessmentInvite: (token: string) =>
    apiFetch(`${API_BASE}/auth/assessment-invites/${encodeURIComponent(token)}`)
      .then(res => handleAuthResponse<CandidateAssessmentInvite>(res)),

  login: (email: string, senha: string) =>
    apiFetch(`${API_BASE}/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, senha }),
    }).then(res => handleAuthResponse<AuthResponse>(res)),

  // Dispara o email com o link de recuperação. Responde 200 mesmo se o email
  // não existir (o backend não revela isso) — a tela mostra sempre a mesma
  // mensagem de "se existir, enviamos".
  forgotPassword: (email: string) =>
    apiFetch(`${API_BASE}/auth/forgot-password`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email }),
    }).then(res => handleAuthResponse<void>(res)),

  // Confirma o email com o token do link (público: pode abrir em outro aparelho).
  // Link inválido, vencido ou já usado -> 400 EMAIL_CONFIRM_TOKEN_INVALID.
  confirmEmail: (token: string) =>
    apiFetch(`${API_BASE}/auth/confirm-email`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token }),
    }).then(res => handleAuthResponse<void>(res)),

  // Troca a senha usando o token que veio no link do email.
  resetPassword: (token: string, novaSenha: string) =>
    apiFetch(`${API_BASE}/auth/reset-password`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token, novaSenha }),
    }).then(res => handleAuthResponse<void>(res)),
};
