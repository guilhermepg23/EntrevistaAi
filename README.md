# Entrevix: simulador de entrevistas técnicas com IA

[![CI](https://github.com/guilhermepg23/EntrevistaAi/actions/workflows/ci.yml/badge.svg)](https://github.com/guilhermepg23/EntrevistaAi/actions/workflows/ci.yml)
&nbsp;·&nbsp; **Demo:** https://entrevix.com.br

Projeto de portfólio: simulador de entrevistas técnicas adaptativo, usando IA para gerar
perguntas, avaliar respostas e produzir um relatório final.

Desde a v1.1 há dois tipos de conta. O **candidato** treina entrevistas e faz os testes
para os quais foi convidado. O **recrutador** trabalha em nome de uma empresa: monta testes,
convida candidatos e vê os resultados (ver [Modo empresa](#modo-empresa-v11)).

> **Cold start**: o backend roda no plano grátis do Render, que hiberna após 15 min sem
> acesso. Um monitor do UptimeRobot o mantém acordado; se mesmo assim ele dormir, a primeira
> requisição leva ~1 min (o app mostra um aviso).

## Estrutura

- `backend/` — Spring Boot (Java), API REST + integração com OpenAI
- `frontend/` — React + TypeScript, interface tipo chat

## Telas

Modo empresa: resultados de um teste e o resultado completo de um candidato. Mais
capturas em [`docs/`](docs/).

![Resultados do teste](docs/empresa-resultados.jpg)
![Resultado do candidato](docs/empresa-resultado-candidato.jpg)

## Status atual

### Backend — funcional, testado ponta a ponta

- Modelagem de entidades JPA (User, Interview, Question, Answer, FeedbackReport,
  ResumeAnalysis)
- Autenticação JWT completa (register/login, filtro, security config, CORS)
- **Cadastro com CPF**: `@Cpf` (Bean Validation) valida formato + dígitos verificadores +
  rejeita sequências repetidas; coluna `cpf` única no `User`, normalizada pra só dígitos,
  com checagem de duplicidade no registro (`AUTH_CPF_TAKEN`)
- **Recuperação de senha por email** (`POST /auth/forgot-password` → `/auth/reset-password`):
  `PasswordResetToken` com hash SHA-256 do token (nunca em texto puro), validade curta
  (`app.password-reset.ttl-minutes`, 30min) e uso único. `forgot-password` responde sempre
  200 (não revela se o email existe). Envio via `PasswordResetMailer` sobre o `EmailSender`
  (API da Brevo ou SMTP); sem nenhum dos dois configurado, o mailer só loga o link
- **Conta do usuário** (`/account`): `GET` (nome, email, CPF mascarado `123.***.***-09`,
  membro desde), `PATCH` (editar nome), `POST /change-password` (senha atual + nova),
  `DELETE` (exclui a conta e cascateia entrevistas, análises de currículo e tokens)
- Integração real com a OpenAI (geração de pergunta adaptativa, avaliação de resposta,
  relatório final), com retry (3 tentativas) e tratamento de erro centralizado
- Geração de pergunta **em streaming** via SSE (`/next-question/stream`), com eventos
  `delta` (token a token, efeito "IA digitando") e `done` (pergunta final persistida);
  roda em executor dedicado pra não bloquear o pool de threads do servlet
- **Análise de currículo (PDF)**: upload opcional (`POST /{id}/resume`), extração de
  texto (PDFBox) e leitura via IA, que passa a influenciar as próximas perguntas e é
  comparada ao desempenho real no relatório final
- **Transcrição de áudio** (`POST /interviews/transcribe`, multipart): recebe o áudio da
  resposta falada e devolve só o texto (OpenAI Audio Transcriptions, `gpt-4o-mini-transcribe`,
  com retry). Não avalia nem persiste — o candidato revisa o texto antes de enviar
- **Análise de currículo avulsa** (`POST /resume-reviews`, multipart; `GET /resume-reviews`
  pro histórico): fora de qualquer entrevista — extrai o texto do PDF (PDFBox, reaproveitado)
  e a IA devolve nota 0-10, veredito (`RUIM`/`REGULAR`/`BOM`/`EXCELENTE`) e uma lista de
  melhorias acionáveis, focando na qualidade do currículo em si (estrutura, resultados
  quantificados, consistência de datas). Cada envio vira uma linha nova em `ResumeReview`
  (`@ManyToOne User`), sem regra de posse de entrevista
- **Compartilhamento público de relatório**: geração/revogação de link (`/{id}/share`,
  `DELETE /{id}/share`) com token, e rota pública sem autenticação
  (`GET /public/{shareToken}/report`)
- Transcript completo da entrevista (`/{id}/transcript`) e abandono de entrevista em
  andamento (`/{id}/abandon`)
- Service layer (InterviewService) com controle de posse (ownership) e máquina de estados
  da entrevista (EM_ANDAMENTO → FINALIZADA / ABANDONADA)
- **Rate limiting por IP** (`RateLimitFilter`, janela de 1 min, sem dependência externa):
  protege `/auth/**` de força bruta e os endpoints que chamam a OpenAI (criar entrevista,
  próxima pergunta, transcrição, avaliação, análise de currículo) de abuso/custo. Limites
  configuráveis por env (`RATE_LIMIT_AUTH_PER_MINUTE`, `RATE_LIMIT_AI_PER_MINUTE`)
- Health check próprio em `/health` (sem Actuator); controllers + DTOs REST documentados
  via Swagger/OpenAPI
- Testes automatizados (`mvn test`, 372 testes, incluindo empresa, testes, convites e
  resultados): unitários (service, JWT, `CpfValidator`,
  `RateLimitFilter`, streaming e transcrição de áudio via MockRestServiceServer, mapeamento
  do JSON da IA, recuperação de senha, conta), controller (MockMvc — cobre todas as rotas,
  incluindo currículo, análise avulsa, CPF/forgot/reset no auth, `/account`, `/health`,
  transcrição, compartilhamento, transcript e abandono) e integração com Postgres real via
  Testcontainers (pulado automaticamente sem Docker)
- **CI** no GitHub Actions (`.github/workflows/ci.yml`): `mvn test` + `npm test` + build do
  front em cada push/PR na `main`
- Docker Compose (Postgres + backend) — validado manualmente, sobe limpo

### Frontend — funcional, roda de ponta a ponta

- Projeto Vite configurado e rodando (`vite.config.ts`, `tsconfig.json`, `index.html`)
- Roteamento completo (`react-router-dom`): login, registro, home (criação de entrevista
  + histórico), chat da entrevista, relatório, relatório público, análise de currículo
  avulsa (`/curriculo`), esqueci/redefinir senha (`/esqueci-senha`, `/redefinir-senha`),
  conta (`/conta`), rotas protegidas
- Páginas em `frontend/src/pages`, uma por rota. Da v1.0: `LoginPage`, `RegisterPage`,
  `ForgotPasswordPage`, `ResetPasswordPage`, `HomePage`, `InterviewChat`/`InterviewChatPage`,
  `InterviewReportPage`, `PublicReportPage`, `ResumeReviewPage`, `AccountPage`. Depois:
  `LandingPage`, `ConfirmarEmailPage`, `CandidateInvitesPage`, `AssessmentInvitePage`, as do
  modo empresa (`RecruiterHomePage`, `AssessmentsPage`, `AssessmentFormPage`,
  `AssessmentDetailPage`, `CandidateResultPage`, `ComparacaoCandidatosPage`, `TeamPage`,
  `TeamInviteAcceptPage`, `CompanySettingsPage`) e `NaoEncontradoPage` (404)
- Componentes visuais: `ChatBubble`, `AnswerInput`, `LoadingIndicator`, `FeedbackBadge`,
  `Layout` (menu de conta no nome do usuário), `ProtectedRoute`
- Hooks: `useAuth` (sessão/token, `updateNome`), `useInterview` (máquina de estados do chat,
  streaming de pergunta token a token, retry da mesma ação em caso de falha),
  `useAudioRecorder` (grava o microfone via MediaRecorder) e `useSlowRequestHint` (aviso de
  cold start)
- Cadastro com **CPF** (`lib/cpf.ts`: máscara ao digitar + validação de dígitos
  verificadores, mesmo algoritmo do backend) e confirmação de senha — tudo checado no
  cliente antes de chamar a API
- **Esqueci a senha**: link no login → `/esqueci-senha` (pede email, mensagem genérica de
  "se existir, enviamos") → email com link pra `/redefinir-senha?token=...` (nova senha)
- **Minha conta** (`/conta`, menu no nome do header): abas Detalhes (nome, email, CPF
  mascarado, membro desde) e Configurações (editar nome, trocar senha, excluir conta com
  confirmação)
- Resposta por voz opcional (todos os navegadores modernos): o botão de microfone no
  `AnswerInput` grava, manda pro backend transcrever (`POST /interviews/transcribe`) e
  anexa o texto ao campo — o candidato revisa antes de enviar
- Análise de currículo avulsa (`ResumeReviewPage`, rota `/curriculo`, link no header): envia
  o PDF (`POST /resume-reviews`), mostra anel de nota, badge de veredito, resumo e lista de
  melhorias, mais um histórico de análises anteriores — sem precisar iniciar entrevista
- Client fetch (`api/interviewApi.ts`, `api/authApi.ts`, `api/accountApi.ts`) sobre um
  `api/client.ts` comum (headers com token, `handleResponse` com o tratamento de sessão
  expirada num lugar só), cobrindo toda a API: streaming (SSE), upload de currículo, análise
  avulsa, recuperação de senha, gestão de conta e compartilhamento público
- `ErrorBoundary` no topo da árvore: um erro de renderização vira tela amigável, não branca
- Base da API em `api/config.ts`: `VITE_API_URL` (do `.env`) com fallback pro backend em
  produção, pra o deploy não quebrar se a env var não entrar no build
- Testes automatizados (Vitest + Testing Library, `npm test`, 415 testes, incluindo as
  telas do modo empresa):
  - **Client/hooks**: parsing do streaming SSE e sessão expirada (`interviewApi`), upload
    multipart da análise de currículo avulsa (`interviewApi.reviewResume`), `useAuth`
    (persistência de sessão, evento de sessão expirada), `useInterview` (máquina de estados
    do chat, retomada de entrevista em andamento, retry da ação que de fato falhou)
  - **Client/hooks (extra)**: `useAudioRecorder` (suporte ausente, ciclo start/stop, Blob
    no fim, permissão negada, cleanup no unmount), `useSlowRequestHint`
  - **Libs**: `lib/cpf` (máscara progressiva, dígitos verificadores, sequências repetidas)
  - **Componentes**: `FeedbackBadge`, `AnswerInput` (incl. gravar → transcrever), `ChatBubble`,
    `Layout` (menu de conta abre/fecha, botão "Voltar" só fora de home/login), `ProtectedRoute`,
    `ErrorBoundary` (renderiza filhos / mostra fallback ao lançar)
  - **Páginas** (render + interação, API/hooks mockados): `LoginPage` (incl. link "esqueci a
    senha"), `RegisterPage` (incl. CPF formatado/ inválido, senhas divergentes),
    `ForgotPasswordPage`, `ResetPasswordPage` (sem token, sucesso, token inválido),
    `AccountPage` (detalhes, editar nome, trocar senha, excluir conta), `HomePage`,
    `InterviewChat`, `InterviewChatPage`, `InterviewReportPage`, `PublicReportPage`,
    `ResumeReviewPage` (upload → nota/veredito/melhorias, histórico, botão travado sem PDF)

## Modo empresa (v1.1)

O tipo de conta (candidato ou recrutador) é escolhido no cadastro e não muda depois. O
recrutador não informa CPF, e o CNPJ da empresa é opcional. As rotas são separadas por
tipo no Spring Security: conta do tipo errado recebe 403 `ACCESS_DENIED_ACCOUNT_TYPE`.

- **Empresa e equipe** (`/company/**`): cada recrutador pertence a uma empresa, com papel
  `ADMIN` ou `RECRUTADOR`; pode haver vários ADMINs, mas nunca nenhum. O ADMIN edita os
  dados da empresa (incluindo o texto "Sobre a empresa", mostrado ao candidato), convida
  recrutadores (link de 2 a 7 dias, também enviado por email), promove e remove membros.
  O modo empresa tem identidade visual própria (paleta verde-petróleo, header escuro).
- **Testes** (`/assessments/**`): título, stack, nível, número de perguntas, descrição da
  vaga e perguntas fixas opcionais, feitas antes das que a IA gera. O teste vale 3 meses a
  partir da criação (`ASSESSMENT_VALIDITY_MONTHS`) e não pode ser editado depois que alguém
  começou. Dá para arquivar.
- **Convite de candidatos**: um convite por email, com link de uso único (só o hash do
  token fica no banco). O candidato precisa ter conta com aquele email; o convite aparece
  na aba "Convites" e na página pública `/teste/:token`. Cada convite gera uma única
  entrevista, sem refazer.
- **Entrevista de convite** (`origem=CONVITE`): o candidato não vê nota, resposta modelo
  nem relatório, só "Resposta enviada". Relatório, currículo e compartilhamento respondem
  403 `INTERVIEW_FEEDBACK_HIDDEN` para ele.
- **Resultados**: qualquer membro da empresa vê, no detalhe do teste, quem fez, com
  andamento, nota, recomendação e nível, ordenados por nota ou data e filtrados por
  recomendação. O resultado de cada candidato reaproveita o relatório da v1.0, com a
  avaliação de cada resposta. O relatório é gerado em segundo plano quando o teste termina
  (`AssessmentReportListener`, `@Async` depois do commit), já que o candidato não o abre.
- **Banco**: migrations Flyway V2 a V6 (tipo de conta, empresas e equipe, testes e
  convites, descrição da empresa). A entrevista ganhou `origem` (`TREINO`/`CONVITE`), que
  prepara a futura assinatura do treino.

Histórico das etapas e decisões em [docs/ROADMAP-v1.1.md](docs/ROADMAP-v1.1.md).

## v1.2: qualidade e identidade da empresa

- **Qualidade** (três blocos, saídos de uma auditoria de rapidez, uso, confiança,
  acessibilidade e falhas):
  - **Nada se perde:** rascunho da resposta e do formulário de teste salvo no navegador;
    erro de rede com "Tentar de novo"; depois do login, volta para a página pedida;
    página 404.
  - **Acessibilidade:** contraste ≥ 4,5:1, `role="alert"`/`status`, alvos de toque de
    40 px e aviso de "servidor acordando" no cold start.
  - **Erros e avisos:** erros mostrados junto do campo e confirmações de sucesso; o
    app avisa quando há uma versão nova publicada.
- **Logo da empresa:** o ADMIN envia a logo em Configurações. O front reduz a imagem
  para 512 px e a converte em WebP antes do envio.
  - **Armazenamento:** o backend guarda a imagem no Postgres (tabela `imagens`, até
    300 KB) e confere o tipo pelos bytes. Aceita PNG, JPEG e WebP, mas não SVG.
  - **Leitura:** pública, em `GET /images/{id}`, com cache de 1 ano. O id muda a cada
    troca.
  - **Onde aparece:** no header do modo empresa, no convite, na aba Convites, no teste e
    no aceite do convite de equipe.
- **Perfil público:** site, setor, tamanho e cidade, editados pelo ADMIN
  (`PATCH /company/perfil`) e mostrados ao candidato em "Sobre a empresa".
  - **Validação do site:** o backend aceita só endereços http(s).
  - **Recusados:** `javascript:`, `data:`, `localhost` e endereços com usuário e senha.
- **Banco:** migrations V7 (imagens e logo) e V8 (perfil).

Plano e decisões em [docs/ROADMAP-v1.2.md](docs/ROADMAP-v1.2.md).

## v1.3: área do candidato, identidade da empresa e Entrevix

- **Nome novo:** o app passou a se chamar **Entrevix**. As URLs e os nomes internos
  continuam os antigos até a migração para o domínio próprio.
- **Área do candidato:**
  - **Evolução das notas:** gráfico das notas dos treinos na tela inicial.
  - **Pontos fracos recorrentes:** a IA agrupa os pontos fracos dos relatórios em temas,
    com cache (`GET /interviews/pontos-fracos`, migration V9), e oferece "Treinar esses
    pontos". Aparece a partir de 2 treinos com relatório.
  - **Convites:** a aba Convites explica como o teste funciona e mostra o andamento, os
    prazos e uma seção "Vencidos" (últimos 30 dias).
- **Identidade da empresa:**
  - **Foto dos recrutadores:** cada um troca a própria foto em Minha conta
    (`PUT`/`DELETE /account/foto`, V10). As fotos aparecem na tela Equipe.
  - **Cor da marca:** o ADMIN escolhe a cor (`PATCH /company/cor-marca`, V11). Ela vira a
    cor do modo empresa para toda a equipe e aparece para o candidato no convite e no
    teste. A paleta é ajustada para ter contraste de 4,5:1 ou mais.
- **Chatbot de suporte:** botão "Ajuda" nas telas logadas (`POST /support/chat`, com
  streaming). Responde a partir de uma base de ajuda (`resources/ajuda/*.md`) e não vê
  dados da conta.
- **Cadastro com 3 caminhos:** candidato, "Quero cadastrar minha empresa" ou recrutador de
  uma empresa já cadastrada. O último só explica o convite de equipe: cada recrutador tem
  o próprio login.
- **Email pela Brevo:** os emails de recuperação de senha e de convites saem por API HTTPS
  (ver [Deploy](#deploy)).

Planos e decisões em [docs/ROADMAP-v1.2.md](docs/ROADMAP-v1.2.md) (etapas 3 a 5) e
[docs/ROADMAP-v1.3.md](docs/ROADMAP-v1.3.md).

## v1.4 e v1.5: página inicial e entrevista comportamental

- **v1.4.0, página inicial pública:** quem não está logado vê em `/` o que é o Entrevix,
  com uma parte para candidatos e outra para empresas. Login e cadastro têm um link de
  volta para ela.
- **v1.5.0, entrevista comportamental (método STAR):** o treino pode ser Técnico ou
  Comportamental (`tipo` em `POST /interviews`, migration V12). No comportamental:
  - as perguntas pedem situações reais, sobre competências variadas, adequadas ao cargo
    ou à área e ao nível;
  - cada resposta é avaliada nas 4 etapas STAR (Situação, Tarefa, Ação, Resultado), cada
    uma como clara, fraca ou ausente, com um comentário (`star` na avaliação e na
    transcrição, tabela `answer_star`);
  - o relatório fala de competências e da etapa que mais falta.
  Por enquanto só no treino do candidato. Os pontos fracos recorrentes consideram só os
  treinos técnicos.

Planos e decisões em [docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md).

## v1.6: integridade no teste e perguntas em voz alta

- **Integridade no teste de empresa:** colar e arrastar texto no campo de resposta ficam
  bloqueados, e cada resposta guarda as tentativas de colar, as saídas da aba ou da
  janela, o tempo fora e o tempo até o envio (`integridade` em
  `POST /interviews/questions/{id}/answer`, migration V13). O recrutador vê um quadro no
  resultado do candidato, uma linha em cada resposta e `respostasComAlerta` na lista. O
  candidato é avisado antes do teste. No treino nada muda.
- **Perguntas em voz alta:** alto-falante em cada pergunta e a opção "Ler as perguntas em
  voz alta" no chat, no treino e no teste. Usa a voz do navegador (`speechSynthesis`); a
  fonte fica em `frontend/src/lib/voz.ts` para trocar pela OpenAI depois.

Planos e decisões em [docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md) (itens 9 e 6).

## v1.7: metas, lembretes, comparar candidatos e página inicial nova

- **Metas e sequência:** bloco "Seu ritmo" na página inicial do candidato, com os dias
  seguidos de treino e uma meta (objetivo, data e treinos até lá) salva no servidor
  (`GET/PUT/DELETE /interviews/meta`, migration V14).
- **Lembretes por email** da meta e da sequência, pela Brevo, no máximo um por dia e
  desligáveis na meta. O workflow `.github/workflows/lembretes.yml` chama
  `POST /jobs/lembretes` todo dia (cabeçalho `X-Job-Token` = `JOBS_TOKEN`), porque o Render
  grátis dorme.
- **Comparar e exportar:** de 2 a 4 candidatos de um teste lado a lado, "Exportar CSV" com o
  resumo por candidato e "Imprimir / salvar PDF" no resultado e na comparação.
- **Página inicial do candidato** mais larga e equilibrada (formulário em 2/3, treinos na
  lateral), com "Como funciona" para quem ainda não treinou.

Planos e decisões em [docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md) (itens 8 e 10).

## v1.8: aviso ao recrutador por email

- **Candidato terminou ou desistiu:** quem criou o teste recebe um email quando um candidato
  conclui (com a nota e a recomendação da IA) ou sai no meio (com quantas perguntas
  respondeu), com o link para o resultado.
- **Liga e desliga por teste:** caixa "Avisar por email quando um candidato terminar ou
  desistir" no detalhe do teste, só para quem o criou (`PUT /assessments/{id}/aviso-conclusao`,
  migration V15); os colegas da empresa veem para quem vai o aviso.

Planos e decisões em [docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md) (item 11).

## v1.9: confirmação de email no cadastro

- **Confirme seu email:** depois do cadastro chega um link (vale 48 h). Até abrir, a conta
  entra e navega, mas não começa treino, não analisa currículo e não cria nem convida em
  testes (403 `EMAIL_NOT_CONFIRMED`). Aviso no topo com "Reenviar email" e "Já confirmei";
  página `/confirmar-email` (`POST /auth/confirm-email`, migration V16).
- **Já nascem confirmadas:** as contas antigas, quem entra por convite de equipe e quem se
  cadastra pelo link de um teste enviado ao próprio email.

Planos e decisões em [docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md) (item 3).

## v1.10: servidor acordado e monitoramento de erros

- **Sem espera na primeira visita:** um monitor do UptimeRobot chama `/health` a cada 5 min
  e mantém o backend acordado; o front também chama `/health` assim que abre.
- **Queda avisada por email:** monitores do UptimeRobot no `/health` e no site.
- **Erros no Sentry:** back e front mandam os erros 500, as falhas da IA, do streaming, do
  chatbot e do email, sem dados pessoais e com os tokens tirados das URLs. Erros 4xx não vão.

Planos e decisões em [docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md) (itens 4 e 5).

## v1.11: termos de uso e política de privacidade (LGPD)

- **Documentos públicos:** `/termos` e `/privacidade`, escritos a partir do que o app faz
  (dados usados, fornecedores, retenção, direitos do titular e revisão de avaliações da IA).
- **Aceite obrigatório** no cadastro e no convite de equipe (`aceitouTermos`; sem ele, 400).
- **Contas antigas:** aviso ao entrar, com "Li e aceito" ou "Sair" (`POST /account/termos`).
- **Registro:** versão aceita e data (migration V17). Ao mudar o texto, trocar a versão em
  `TermosDeUso.java` e em `frontend/src/lib/legal.ts` pede um novo aceite a todos.

Planos e decisões em [docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md) (item 2).

## Deploy

Publicado e validado ponta a ponta em produção:

- **App**: https://entrevix.com.br (o `www` redireciona para cá; a URL antiga da Vercel,
  https://entrevista-ai-five.vercel.app, continua no ar)
- **Análise de currículo** (tela avulsa, sem entrevista): https://entrevix.com.br/curriculo
- **Backend**: Render (`render.yaml` blueprint — web service Docker), health em
  `/health`. No plano grátis, hiberna após 15 min sem acesso (cold start ~50 s); o
  UptimeRobot evita isso (ver abaixo).
- **Banco**: Supabase (Postgres free, sem data de validade — o Postgres free do Render
  expirava em ~30 dias e derrubava o backend). O schema é criado pelo Flyway
  (`backend/src/main/resources/db/migration`) no boot. No Render, preencher:
  - `DATABASE_URL`: `jdbc:postgresql://aws-0-<região>.pooler.supabase.com:5432/postgres?sslmode=require`
    — em **Connect → JDBC → Session pooler**. Não use a conexão direta (só IPv6, o
    Render não alcança).
  - `DB_USERNAME`: `postgres.<ref-do-projeto>` (formato do usuário no pooler).
  - `DB_PASSWORD`: a senha do banco definida ao criar o projeto.
- **Supabase acordado:** o Supabase grátis pausa depois de ~7 dias sem uso do banco. O
  workflow `.github/workflows/keep-alive.yml` faz, duas vezes por semana, uma chamada que
  consulta o banco. Se o banco pausar mesmo assim, use **Restore** no Supabase e confira se
  o último deploy do Render subiu (ele falha com o banco pausado).
- **Frontend**: Vercel (root directory `frontend`, `VITE_API_URL` apontando pro backend),
  com o domínio `entrevix.com.br` no Cloudflare (registros DNS sem proxy, nuvem cinza).
  Push em `main` dispara build/deploy automático nas duas plataformas.
- **`CORS_ALLOWED_ORIGINS`** no Render: as origens exatas do front, separadas por vírgula
  **sem espaço** (o domínio próprio e a URL da Vercel).
- **`FRONTEND_BASE_URL`** (obrigatória em produção): `https://entrevix.com.br`. O backend
  monta com ela os links de convite de teste, convite de equipe, confirmação de email e
  recuperação de senha; sem ela, os links saem com `http://localhost:5173`.
- **`ASSESSMENT_VALIDITY_MONTHS`** (opcional, padrão 3): validade dos testes de empresa.
- **Email** (convites, confirmação de email, recuperação de senha, avisos e lembretes): sai
  pela **Brevo** (API por HTTPS), porque o plano grátis do Render bloqueia as portas de
  SMTP. Setar no Render `BREVO_API_KEY` (Brevo → SMTP & API → API Keys, com permissão de
  **envio** em "E-mails transacionais") e `MAIL_FROM` (hoje `nao-responda@entrevix.com.br`,
  com o domínio autenticado na Brevo por DKIM). `MAIL_FROM_NAME` é opcional (padrão
  "Entrevix"). Fora do Render dá para usar SMTP (`MAIL_HOST`, `MAIL_PORT`,
  `MAIL_USERNAME`, `MAIL_PASSWORD`). Sem nenhum dos dois, o backend sobe normalmente e só
  **loga** o link em vez de enviar; os convites seguem funcionando pelo link copiado na
  tela. O log de início mostra o canal escolhido: `[MAIL_CANAL] brevo`, `smtp` ou `nenhum`.
- **`JOBS_TOKEN`**: o mesmo valor no Render e nos secrets do GitHub. O workflow
  `.github/workflows/lembretes.yml` usa esse token para chamar `POST /jobs/lembretes` uma vez
  por dia.
- **Monitoramento de erros:** Sentry, ligado em produção (sem DSN, fica desligado).
  `SENTRY_DSN` no Render (projeto Spring Boot no Sentry) e `VITE_SENTRY_DSN` na Vercel
  (projeto React; exige um novo deploy, porque entra no build). Como a Vercel não chegou a
  entregar essa variável ao build, o DSN do front também fica em
  `frontend/src/lib/monitoramento.ts`, usado só em produção (um DSN de front é público por
  natureza). Vão só os erros 500, as falhas da IA e de email, sem dados pessoais e com os
  tokens tirados das URLs.
- **Cold start e queda:** um monitor do UptimeRobot (grátis) chama `/health` a cada 5 min,
  o que mantém o Render acordado (750 h/mês cobrem um serviço 24 h) e avisa por email se o
  backend cair. Um segundo monitor olha o site. O front também chama `/health` ao abrir. Um
  alerta de 503 que some em 1 ou 2 min costuma ser só o Render acordando.

## Próximos passos

A v1.11.0 está no ar, com os termos de uso e a política de privacidade (LGPD). As próximas
ideias, por bloco e em ordem de prioridade, estão em
[docs/ROADMAP-v1.4.md](docs/ROADMAP-v1.4.md).

Pendências:
1. **Contas do projeto:** criar o email do projeto no domínio (Email Routing do Cloudflare
   para `contato@`) e migrar para ele as contas de Render, Supabase, Vercel, GitHub, OpenAI,
   Brevo, Sentry e UptimeRobot.
2. **Verificação da empresa:** CNPJ obrigatório e consultado numa base pública, para
   ninguém se passar por uma empresa real (ver [docs/ROADMAP-v1.2.md](docs/ROADMAP-v1.2.md)).
3. **Assinatura:** limitar ou cobrar os treinos (`origem=TREINO`) e escolher o provedor de
   pagamento.
4. **Ideias guardadas:** "Baixar meus dados" (portabilidade), login com Google, voz da
   OpenAI no lugar da voz do navegador e a lista lateral da página inicial com "Ver todos".

## Como rodar tudo localmente (um comando)

No Git Bash, na raiz do projeto:

```bash
./dev.sh
```

O script sobe o Postgres no Docker, o backend pelo Maven (lendo o código direto, sem
gerar imagem) e o front pelo Vite. Ele avisa quando o backend responde e deixa o front em
`http://localhost:5173`. Precisa do `.env` da raiz (o mesmo do Docker Compose) e do
`frontend/.env` (copie do `frontend/.env.example`). Sem `JAVA_HOME`, usa o JDK 21 que o
IntelliJ baixa em `~/.jdks`.

`Ctrl+C` derruba o backend e o front. O Postgres continua no Docker, para a próxima
subida ser rápida; para desligar: `docker compose stop postgres`.

## Como rodar o backend

### Local (IntelliJ / linha de comando)

Requer Postgres rodando localmente e as env vars `DB_USERNAME`, `DB_PASSWORD`, `DB_PORT`,
`JWT_SECRET`, `OPENAI_API_KEY` configuradas na run configuration (ou no ambiente). O email
de recuperação de senha é opcional (`MAIL_*` / `FRONTEND_BASE_URL`); sem eles o link só
aparece no log.

```bash
cd backend
mvn spring-boot:run
```

### Docker Compose (Postgres + backend juntos)

```bash
cp .env.example .env   # preencher com valores reais
docker compose up -d
```

Backend fica em `http://localhost:8080` (Swagger em `/swagger-ui/index.html`), porta
configurável via `BACKEND_PORT` no `.env`.

## Decisões de design já fechadas

- IA: OpenAI GPT-4o-mini (custo baixo), `response_format: json_object`
- Perguntas 100% adaptativas (IA decide próximo tópico/dificuldade com base no histórico)
- Entrevistas de 5-15 perguntas. Resposta é sempre texto; a gravação de voz é
  transcrita pelo backend (`POST /interviews/transcribe`, OpenAI) e só preenche o
  campo — o candidato revisa antes de enviar, a API de resposta recebe texto puro,
  e o áudio não é persistido (só transita pra transcrição)
- Arquitetura de duas chamadas separadas: avaliar resposta primeiro, gerar próxima pergunta depois
- Frontend: useState + fetch simples (sem React Query por enquanto), estilo híbrido chat + input fixo
- Erros: exceções customizadas por tipo + GlobalExceptionHandler com errorCode em cada log
- `spring.jpa.open-in-view=true` mantido de propósito (ver comentário em `application.yml`):
  DTOs acessam relacionamentos lazy fora da transação do service; desligar exigiria mover
  essa montagem pra dentro da camada transacional, o que não valeu o risco pro tamanho
  atual do projeto
- Streaming de pergunta roda em executor dedicado (`streamingExecutor`), separado do pool
  de threads do servlet — a chamada de streaming à OpenAI bloqueia por vários segundos e
  não pode ocupar threads HTTP normais
- Upload de currículo é opcional e não bloqueia a entrevista: se o candidato não envia
  currículo, `GET /{id}/resume` simplesmente responde 404 (não é tratado como erro)
- Análise de currículo avulsa (`/resume-reviews`) é uma trilha separada da do fluxo de
  entrevista (`ResumeAnalysis`): entidade, service, controller e prompt próprios. A do
  fluxo é 1-para-1 com `Interview` e serve pra calibrar perguntas + comparar com o
  desempenho; a avulsa é sobre a qualidade do currículo em si (nota + veredito + melhorias),
  não é idempotente (cada envio vira uma linha), e o "histórico" é a lista por usuário
- CPF: validação de dígitos verificadores (não só formato), no back (`@Cpf`) e no front
  (`lib/cpf`, mesmo algoritmo). Coluna `cpf` é `unique` mas nullable — contas criadas
  antes da coluna não têm CPF; só o cadastro novo exige
- Recuperação de senha: fluxo padrão por email com token de uso único e hash SHA-256 no
  banco. `forgot-password` sempre responde 200 (não revela emails cadastrados). O envio é
  abstraído em `PasswordResetMailer` — sem email configurado, cai no modo "loga o link",
  então dá pra rodar o fluxo inteiro sem infra de email
- Exclusão de conta apaga em cascata: `Interview` (e o que pendura nela) sai por cascade do
  `User`; `ResumeReview` e `PasswordResetToken` têm FK sem cascade e são apagados
  explicitamente no `AccountService` antes do usuário
