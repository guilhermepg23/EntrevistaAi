# Roadmap v1.4.0: Entrevix pronto para usuários reais

Ideias levantadas em 2026-11-16, depois da v1.3.0 e da troca de nome para Entrevix. O ponto de partida foi conferir o que o app já tem (vaga específica no treino, keep-alive do Supabase, ordenação de resultados), para não repetir nada.

O usuário pediu para começar pela **página inicial pública**.

## Bloco 1: antes de mostrar para pessoas de verdade

A ordem recomendada é landing → termos e privacidade → cold start. Com isso fechado, o produto pode ser divulgado no `entrevix.com.br`.

1. **Página inicial pública (landing).** Hoje `/` manda quem não está logado direto para o login, sem explicar o que é o Entrevix. A landing explica o produto, com uma parte para candidatos e outra para empresas, e é a porta de entrada do domínio.
2. **Termos de uso e política de privacidade (LGPD).** O app coleta CPF, CNPJ, voz, currículo e respostas, e manda conteúdo para a OpenAI. Com usuários reais é obrigação legal. Inclui o aceite no cadastro.
3. **Confirmação de email no cadastro.** Evita contas falsas e emails digitados errado. Depende da Brevo configurada no Render.
4. **Fim do cold start (~50 s).** O keep-alive atual (`.github/workflows/keep-alive.yml`) só cuida do Supabase, duas vezes por semana. O Render pode ficar acordado com um ping a cada ~10 min (o plano grátis tem 750 h/mês, o que cobre um serviço 24/7) ou com o plano pago (US$ 7/mês, que também libera SMTP).
5. **Monitoramento de erros e de queda.** Sentry (erros do front e do back) e UptimeRobot (site fora do ar), ambos com plano grátis.

## Bloco 2: candidato

6. **IA lendo as perguntas em voz alta (TTS).** O candidato já responde por áudio (`POST /interviews/transcribe`). Com a pergunta falada, vira uma simulação de entrevista de verdade. É o diferencial mais visível.
7. **Entrevista comportamental (método STAR).** Perguntas como "conte uma situação difícil" e feedback na estrutura Situação, Tarefa, Ação e Resultado. Hoje o foco é técnico.
8. **Metas e sequência de treinos.** Um objetivo ("entrevista na sexta"), lembretes e sequência de dias, para a pessoa voltar.

## Bloco 3: empresa

9. **Sinais de integridade no teste.** Registrar troca de aba, texto colado e tempo fora do padrão, e mostrar ao recrutador no resultado do candidato.
10. **Comparar candidatos lado a lado e exportar resultados** (CSV ou PDF).
11. **Aviso por email ao recrutador** quando um candidato termina o teste. Depende da Brevo.

## Bloco 4: mais adiante

12. **Assinatura**: adiada desde a ideia 4 da v1.3 (ver ROADMAP-v1.3).
13. **Verificação da empresa por CNPJ**: anotada no ROADMAP-v1.2 ("Para depois").
14. **Login com Google**, para reduzir o atrito no cadastro.

## Fora do código, em andamento

- **Domínio** `entrevix.com.br`: registrado em 2026-11-13. O DNS vai para o Cloudflare, com Email Routing para `contato@entrevix.com.br`, encaminhado ao Gmail do usuário.
- **Email do app**: Brevo. O SMTP da Brevo também serve para o "Enviar como" do Gmail.
- **Migração das contas** (Supabase, OpenAI, Render, Vercel e, por último, GitHub) para o email do projeto. O Registro.br e o Cloudflare ficam no Gmail pessoal, para não depender do próprio domínio.

## Andamento

### Item 1: página inicial pública, implementada em 2026-11-16

**Decisões do usuário:** o candidato em primeiro plano, com a parte para empresas mais abaixo, e ícones e ilustrações no lugar de capturas de tela.

- **Rota `/`:** o visitante vê a `LandingPage`; quem está logado continua na tela inicial do seu tipo de conta. Sessão que acabou de vencer vai para o login, que avisa "sua sessão expirou".
- **Conteúdo:**
  - topo com "Começar grátis", "Já tenho conta" e o atalho "Sou empresa";
  - como funciona, em 3 passos;
  - 6 recursos do candidato;
  - seção para empresas, com a paleta verde-petróleo e "Cadastrar minha empresa", que abre `/register?perfil=empresa` já no caminho certo;
  - chamada final e rodapé.
  Todos os textos descrevem recursos que existem no app.
- **Ilustração:** uma entrevista em miniatura feita em HTML e CSS, decorativa (`aria-hidden`), que não fica desatualizada quando as telas mudam.
- **Ícones:** `components/Icone.tsx`, em SVG inline no estilo Lucide, sem dependência nova.
- **Topo para visitantes:** "Entrar" e "Criar conta" em todas as páginas públicas, menos no login e no cadastro. A página inicial usa um layout mais largo (1120 px).
- **Verificação:** front com 351 testes, build ok. Conferida em captura a 1280 px e num quadro de 375 px, sem rolagem lateral. O Edge headless não desce de 496 px de janela, por isso a captura de celular é feita num iframe.

**Publicada como v1.4.0 em 2026-11-17** (tag `v1.4.0`), depois de o usuário ver a página na Vercel. Os próximos itens saem nas versões seguintes.

### Situação em 2026-11-17: ideias guardadas para depois

- **Domínio:** `https://entrevix.com.br` no ar (Vercel, com `www` redirecionando) e liberado no CORS do Render. Falta o Email Routing do `contato@`, que o usuário deixou para depois.
- **Adiados pelo usuário:** item 2 (LGPD) e tudo que depende do email (item 3, e os avisos dos itens 8 e 11).
- **Fora do código, sugerido:** UptimeRobot chamando `/health` a cada 5 min resolve o item 4 (cold start) e parte do item 5 (aviso de queda), sem mudar nada no app.

Itens que dá para desenvolver sem LGPD e sem email, com o esforço estimado:

| Item | O que é | Esforço |
|---|---|---|
| 6. Perguntas em voz alta | A IA lê a pergunta e o candidato responde por áudio. Voz pela OpenAI (centavos por treino) ou pela do navegador (grátis, mais robótica). | médio |
| 7. Comportamental (STAR) | Novo tipo de treino, com feedback em Situação, Tarefa, Ação e Resultado. Mudam os prompts e o relatório. | médio |
| 8. Metas e sequência | Objetivo com data e sequência de dias. Os lembretes por email ficam para depois. | pequeno a médio |
| 9. Integridade no teste | Troca de aba, texto colado e tempo fora do padrão, mostrados no resultado do candidato. | médio |
| 10. Comparar e exportar | Candidatos lado a lado, exportação em CSV (rápido) e PDF (mais trabalho). | médio |
| 14. Login com Google | Menos atrito no cadastro; precisa de credenciais no Google Cloud. | médio |

**Ordem recomendada:** 6 (voz), depois 7 (STAR). O usuário ainda não escolheu e pediu para guardar as ideias para depois.

### Item 7: entrevista comportamental (STAR), implementada em 2026-11-24

**Decisões do usuário:** tipo separado no formulário (Técnica / Comportamental), feedback com as 4 etapas STAR e status em cada uma, e só no treino do candidato por enquanto.

- **Banco (V12):** `interviews.tipo` (`TECNICA` por padrão, então as entrevistas antigas continuam técnicas) e a tabela `answer_star`, com uma linha por etapa (`SITUACAO`, `TAREFA`, `ACAO`, `RESULTADO`), o status (`CLARA`, `FRACA`, `AUSENTE`) e um comentário curto.
- **API:** `POST /interviews` aceita `tipo` (opcional). `InterviewResponse` e o relatório público trazem `tipo`; a resposta de `POST .../answer` e a transcrição trazem `star` (lista vazia no técnico). No comportamental, `stack` guarda o cargo ou a área.
- **IA:** prompts próprios para gerar a pergunta (JSON e streaming, com o trecho comum em `ai/ComportamentalPrompts`), avaliar a resposta (exige as 4 etapas; faltando uma, o schema é inválido) e escrever o relatório. O histórico enviado para a próxima pergunta inclui o STAR de cada resposta, para a IA pedir o detalhe que costuma faltar.
- **Front:** escolha do tipo na "Nova entrevista" (o campo vira "Cargo ou área"), bloco "Método STAR" na avaliação de cada resposta (`components/StarEtapas.tsx`), selo "Comportamental" na lista de treinos, título do relatório e do relatório público, e "Praticar os gaps" mantendo o tipo.
- **Fora desta versão:** os pontos fracos recorrentes consideram só os treinos técnicos (o "próximo treino" sugerido é técnico). O teste de empresa comportamental fica para depois.
- **Verificação:** back com 304 testes (Docker ligado, 0 pulados, V12 aplicada num Postgres vazio), front com 355, build ok. Testado contra a OpenAI real num backend local na 8081, com 5 respostas de qualidades diferentes. Isso levou a 2 ajustes de prompt: a resposta modelo recontava a história do candidato, e o relatório dava "aprovado com ressalvas" com nota 4 (agora a recomendação segue a nota). Não visto no navegador.

**Publicado como v1.5.0 em 2026-11-27** (tag `v1.5.0`), junto com o link "Página inicial" no login e no cadastro, depois de o usuário testar em produção.

### Item 9: sinais de integridade no teste, implementado em 2026-12-02

**Decisões do usuário:** só no teste de empresa (no treino o candidato só engana a si mesmo); colar é bloqueado **e** registrado.

- **Limite honesto:** o navegador não impede a cola por completo (outra aba, outro aparelho). Por isso são três camadas: bloquear o colar, registrar sinais e avisar o candidato antes, o que já inibe.
- **Banco (V13):** `answers.colagens_bloqueadas`, `saidas_aba`, `segundos_fora`, `segundos_resposta`, todos nullable (null = não medido: treino ou resposta anterior).
- **API:** `POST .../answer` aceita `integridade` (opcional, `@Min(0)`, ignorado no treino). A transcrição do resultado do candidato (`GET /assessments/{id}/results/{interviewId}`) traz `integridade` por resposta; a lista de resultados traz `respostasComAlerta`. O candidato nunca recebe os sinais.
- **Front:** `hooks/useSinaisIntegridade` (blur/focus e `visibilitychange`, saídas abaixo de 500 ms ignoradas, rascunho no sessionStorage para o F5 não zerar; recarregar com a pergunta aberta conta 1 saída). `AnswerInput` com `protegido` bloqueia colar e arrastar e mostra o aviso. Avisos no banner do teste e no "Como funciona o teste". Recrutador: quadro "Integridade" no topo do resultado, linha em cada resposta e "⚠ N respostas com sinal de cola" na lista.
- **Fora desta versão:** velocidade de digitação (a resposta por voz chega toda de uma vez e daria falso alarme) e câmera/tela cheia.
- **Verificação:** back 310 (5 pulados, Docker desligado, então a V13 não rodou num Postgres), front 368, build ok. Não visto no navegador.

**Item 9 no ar em 2026-12-02 (806cacb):** o Render expõe `IntegridadeDto` no api-docs (V13 aplicada, app subiu com validate), `/health` UP, e a Vercel serve o bundle com o aviso de colar.

### Item 6: perguntas em voz alta, implementado em 2026-12-02

**Decisões do usuário:** voz do navegador agora, OpenAI depois; no treino e no teste de empresa.

- **Sem backend.** `lib/voz.ts` concentra a fonte da voz (`speechSynthesis`): `falar(chave, texto)` e `pararFala()`. Trocar pela OpenAI depois é mudar só esse arquivo (tocar um áudio vindo de um endpoint novo).
- **Voz:** prefere uma pt-BR "Natural"/"Online" (Edge, Chrome), depois Google, depois qualquer pt-BR. Lê frase por frase, porque o Chrome corta falas longas (~15 s) nas vozes online.
- **Front:** alto-falante em cada pergunta (`components/BotaoOuvir.tsx`, vira "parar" durante a leitura; aparece também na transcrição do relatório) e a opção "Ler as perguntas em voz alta" no topo do chat, salva no navegador (`localStorage`). Com ela ligada, cada pergunta nova é lida uma vez. Gravar a resposta, enviar ou sair da tela param a leitura (senão o microfone capta a voz). Sem síntese de voz no navegador, nada aparece.
- **Verificação:** front 375 testes, build ok. Não ouvido num navegador de verdade (o teste usa um `speechSynthesis` falso).

**Publicado como v1.6.0 em 2026-12-02** (tag `v1.6.0`), com os itens 9 e 6, depois de o usuário testar em produção.

### Item 8: metas e sequência de treinos, implementado em 2026-12-02

**Decisões do usuário:** meta com data e quantidade de treinos (uma por vez), sequência contada por treino concluído, meta salva no servidor.

- **Banco (V14):** `metas_treino`, uma linha por candidato (`user_id` como chave, `on delete cascade`): `titulo`, `data_alvo`, `treinos_alvo` (1 a 50) e `criado_em`.
- **API:** `GET /interviews/meta` (204 sem meta), `PUT /interviews/meta` (cria ou edita; editar mantém `criado_em`, então o progresso não zera) e `DELETE /interviews/meta`. A data precisa ser de hoje até 1 ano à frente, no fuso de Brasília (o Render roda em UTC; `Clock` injetável em `config/ClockConfig`). Só candidato.
- **Front:** bloco "Seu ritmo" no topo da página inicial (`components/MetaESequencia.tsx`). A sequência e o progresso saem da lista de treinos que a página já carrega (`lib/progresso.ts`), no fuso do navegador: dias seguidos (a sequência continua valendo até o fim do dia sem treino), recorde, os últimos 7 dias, e a meta com contagem regressiva, barra e "X de Y treinos". Testes de empresa não contam.
- **Fora desta versão:** lembretes por email (dependem da Brevo).
- **Verificação:** back 322 (5 pulados, Docker desligado, então a V14 não rodou num Postgres), front 386, build ok. Visual conferido com captura do Edge headless num HTML estático com o CSS do build; não visto no app rodando.

### Item 8, extra: lembretes por email, implementado em 2026-12-03

**Decisões do usuário:** lembretes da meta e da sequência; ligados por padrão ao criar a meta, com opção de desligar.

- **Quem recebe:** só candidato com meta ainda não vencida e lembretes ligados. Sem meta, nenhum email.
- **Regras (`LembreteService.decidir`, dias de Brasília):** no máximo um email por dia, nesta prioridade: véspera da data; sequência de 2 ou mais dias que quebra se não treinar hoje; ritmo atrasado (menos treinos do que o proporcional ao tempo decorrido), este no máximo a cada 3 dias. Todo email diz como desligar.
- **Banco:** colunas `lembretes`, `ultimo_lembrete_em` e `ultimo_lembrete_ritmo_em` na própria V14 (ela ainda não tinha rodado em lugar nenhum).
- **Agendamento:** o Render grátis dorme, então não há `@Scheduled`. O workflow `.github/workflows/lembretes.yml` roda todo dia às 20:00 UTC (17:00 em Brasília) e chama `POST /jobs/lembretes` com o cabeçalho `X-Job-Token`. Sem `JOBS_TOKEN` configurado, o endpoint responde 403 e o workflow não faz nada.
- **Para funcionar em produção (com o usuário):** gerar um valor aleatório e pôr o mesmo em `JOBS_TOKEN` no Render e no secret `JOBS_TOKEN` do GitHub; configurar a Brevo no Render (`BREVO_API_KEY` e `MAIL_FROM` verificado). Sem a Brevo, o job roda e não envia nada.
- **Front:** caixa "Receber lembretes por email" no formulário da meta e "Lembretes por email ligados/desligados" no bloco.
- **Base de ajuda do chatbot:** atualizada com a voz, a meta, os lembretes e a integridade (que tinham ficado de fora na v1.6.0).
- **Verificação:** back 336 (5 pulados, Docker desligado), front 386, build ok.

### Item 10: comparar candidatos e exportar, implementado em 2026-12-03

**Decisões do usuário:** escolher de 2 a 4 candidatos e ver lado a lado; CSV do resumo por candidato; PDF pelo "Imprimir" do navegador.

- **Sem backend:** usa `GET /assessments/{id}/results` e `GET /assessments/{id}/results/{interviewId}`, que já existiam.
- **Lista de resultados:** caixa de seleção em cada candidato (máximo de 4), barra "Comparar" e botão "Exportar CSV".
- **Comparação (`/empresa/testes/:id/comparar?c=...`, `ComparacaoCandidatosPage`):** situação, nota, recomendação, nível, integridade, resumo, pontos fortes e de melhoria, e a nota média por tópico (as perguntas variam por candidato, então "—" quando o tópico não apareceu).
- **CSV (`lib/exportar.ts`):** separador `;` e BOM UTF-8 (abre certo no Excel em português), célula que começa com `=`, `+`, `-` ou `@` vira texto (proteção contra injeção de fórmula), na ordem da lista.
- **PDF:** botão "Imprimir / salvar PDF" no resultado do candidato e na comparação, com `@media print` que esconde o topo, os botões e o chat de ajuda.
- **Junto:** borda dos campos de formulário mais escura (`--color-input-border`, 3,2:1), pedido do usuário; base de ajuda do recrutador atualizada.
- **Verificação:** front 395 testes, build ok. Visual da comparação conferido com captura do Edge headless num HTML estático; a impressão não foi vista.

**Publicado como v1.7.0 em 2026-12-03** (tag `v1.7.0`), com os itens 8 (metas, sequência e lembretes) e 10 (comparar e exportar) e o layout novo da página inicial.

### Item 11: aviso ao recrutador por email, implementado em 2026-12-03

**Decisões do usuário:** o aviso vai só para quem criou o teste ("cada um tem suas próprias responsabilidades"), e só essa pessoa pode desligar, teste por teste.

- **Banco (V15):** `assessments.avisar_conclusao` (ligado por padrão).
- **Quando:** o `AssessmentReportListener` (assíncrono, depois do commit da última resposta) tenta gerar o relatório e então chama o `AvisoConclusaoService`, para o email sair com a nota. Se o relatório falhar, o email sai sem nota ("relatório em preparo").
- **Desistência (pedido do usuário antes do commit):** "Sair do teste" num teste de empresa publica `InterviewAbandonedEvent`; o listener manda "<candidato> desistiu do teste" com quantas perguntas respondeu e o link. A mesma caixa liga e desliga os dois avisos.
- **Não avisa** se o aviso estiver desligado, se a conta de quem criou foi excluída ou se essa pessoa saiu da empresa.
- **API:** `PUT /assessments/{id}/aviso-conclusao` com `{ "ligado": bool }`; 403 `ASSESSMENT_NOT_CREATOR` para quem não criou. `AssessmentResponse` ganhou `criadoPorMim` e `avisarConclusao`.
- **Front:** caixa "Avisar por email quando um candidato terminar ou desistir" no detalhe do teste, só para quem criou; os colegas veem "Quando um candidato termina ou desiste, <nome> recebe um aviso por email."
- **Verificação:** back 350 (5 pulados, Docker desligado: V15 não rodou num Postgres), front 400, build ok.

**Publicado como v1.8.0 em 2026-12-03** (tag `v1.8.0`), com o item 11 (avisos de conclusão e desistência), testado pelo usuário em produção.

### Item 3: confirmação de email no cadastro, implementado em 2026-12-03

**Decisão do usuário:** "entra, mas com limites". A conta entra e navega sem confirmar; o que gasta IA ou fala com outras pessoas espera a confirmação.

- **Banco (V16):** `users.email_confirmado_em` (null = não confirmou) e o link pendente (`confirmacao_token_hash`, `confirmacao_expira_em`, `confirmacao_enviada_em`). As contas que já existiam ficam confirmadas.
- **Link:** como a recuperação de senha, token aleatório no email e só o hash no banco; vale 48 h (`EMAIL_CONFIRMATION_TTL_HOURS`); um por conta (reenviar substitui); "Reenviar" só depois de 60 s (429 `EMAIL_CONFIRM_TOO_SOON`).
- **Barrado sem confirmar (403 `EMAIL_NOT_CONFIRMED`):** começar treino, transcrever áudio, revisar currículo, criar teste, convidar candidato e convidar colega. A aba Convites vem vazia (o email ainda não é prova de quem é a pessoa) e aceitar um teste pela aba exige confirmação.
- **Já nasce confirmada:** quem aceita convite de equipe e quem se cadastra pelo link de um teste enviado ao mesmo email (`conviteTeste` no cadastro). Aceitar pelo link (`?token=` no aceite) também confirma.
- **Lembretes** da meta só vão para email confirmado.
- **API:** `POST /auth/confirm-email` (público), `POST /account/confirm-email/resend`; `AuthResponse` e `AccountResponse` ganharam `emailConfirmado`.
- **Front:** aviso amarelo no topo com "Reenviar email" e "Já confirmei" (confere no servidor ao aparecer); página `/confirmar-email`; o client liga o aviso ao receber `EMAIL_NOT_CONFIRMED`.
- **Verificação:** back 368 (com Docker: integração rodou V15 e V16 num Postgres e confirma pelo link de verdade), front 411, build ok. Visual do aviso conferido a 1440 e 390 px com backend falso.

**Publicado como v1.9.0 em 2026-12-03** (tag `v1.9.0`), com o item 3 (confirmação de email), testado pelo usuário em produção.

### Itens 4 e 5: cold start e monitoramento, implementados em 2026-12-03

- **Cold start (item 4):** o caminho é o monitor do UptimeRobot chamando `/health` a cada 5 min, que deixa o Render acordado (o plano grátis tem 750 h/mês, o que cobre um serviço 24 h; com outro serviço grátis na mesma conta, as horas não fecham). O cron do GitHub não serve para isso: atrasa e pula execuções. Como segunda linha, o front chama `/health` assim que abre (`api/acordarServidor.ts`), e o servidor acorda enquanto a pessoa lê a página ou digita o login. O keep-alive do Supabase continua, porque `/health` não toca no banco.
- **Erros (item 5), backend:** `sentry-spring-boot-starter-jakarta`, ligado por `SENTRY_DSN` (vazio = desligado). Vão para o Sentry o 500 (com o `traceId` que o usuário vê na tela), as falhas da IA (503), os erros do streaming de pergunta e do chatbot, e as falhas de email (só tipo e canal, sem destinatário). Os 4xx não vão. `config/SentryConfig` tira da URL a query string e os tokens (links de convite) e apaga usuário, cookies e corpo.
- **Erros (item 5), front:** `@sentry/react`, ligado por `VITE_SENTRY_DSN`. A biblioteca vem num pedaço separado do JS, baixado só com DSN: sem DSN o site não fica mais pesado. Pega erros não tratados e os do `ErrorBoundary`. `lib/monitoramento.ts` desliga a coleta de usuário, cookies, cabeçalhos e corpos, e limpa as URLs da página, da navegação e das chamadas.
- **Queda:** o mesmo monitor do UptimeRobot avisa por email quando `/health` para de responder; um segundo monitor olha o site.
- **Fora do código (o usuário faz, sem passar chaves pelo chat):** criar a conta no Sentry com dois projetos (Spring Boot e React), colar `SENTRY_DSN` no Render e `VITE_SENTRY_DSN` na Vercel (e fazer um novo deploy na Vercel); criar a conta no UptimeRobot com os dois monitores.
- **Verificação:** back 370, front 415, build ok. Sem DSN, o build não baixa o Sentry (o pedaço só é pedido por `import()` dinâmico).

**Publicado como v1.10.0 em 2026-12-07** (tag `v1.10.0`), com os itens 4 e 5. Sentry ligado no back e no front (o DSN do front ficou no código como reserva, porque a Vercel não entregava `VITE_SENTRY_DSN` ao build), erros 4xx do Spring fora do Sentry, e os dois monitores do UptimeRobot (`/health` e site) verdes.

### Item 2: termos de uso e política de privacidade (LGPD), implementado em 2026-12-07

**Decisões do usuário:** controlador identificado pelo nome completo (pessoa física); contato de privacidade no Gmail pessoal; aceite obrigatório no cadastro e aviso único para as contas antigas; "Baixar meus dados" (portabilidade) fica para depois, com o pedido feito por email.

- **Banco (V17):** `users.termos_versao` e `users.termos_aceitos_em`. As contas antigas ficam com null, ou seja, com o aceite pendente.
- **Versão:** `TermosDeUso.VERSAO_ATUAL` no back e `TERMOS_VERSAO` em `frontend/src/lib/legal.ts`, sempre iguais. Ao mudar o texto de forma relevante, troque as duas, e todo mundo aceita de novo.
- **API:** `aceitouTermos` obrigatório (`@AssertTrue`) em `POST /auth/register` e `POST /auth/team-invites/{token}/accept`; `POST /account/termos` registra o aceite de quem já tinha conta (aceitar de novo não muda a data); `AccountResponse.termosPendentes`.
- **Front:** páginas públicas `/termos` e `/privacidade` (`DocumentoLegal`), caixa `AceiteTermos` no cadastro e no convite de equipe (links em outra aba), `AvisoTermos` cobrindo a tela para quem tem o aceite pendente ("Li e aceito" ou "Sair"; não aparece em /termos, /privacidade e /conta), links no rodapé da página inicial. O navegador lembra o aceite (`termosAceitos:<versão>`) para não consultar o servidor a cada página.
- **Base do chatbot:** seção "Termos de uso e privacidade" em `ajuda/geral.md`.
- **Fora desta versão:** "Baixar meus dados" e o Email Routing do `contato@` (o contato é o Gmail por escolha do usuário).
- **Verificação:** back 379 (5 pulados, Docker desligado: a V17 roda no Postgres só no CI), front 428, build ok. Cadastro e política conferidos em captura a 1280 px; o aviso das contas antigas não foi visto no navegador.
- **Texto:** escrito a partir do que o código faz (dados, fornecedores, retenção). Não é parecer jurídico; vale uma revisão por advogado antes de crescer.

**Publicado como v1.11.0 em 2026-12-07** (tag `v1.11.0`), com o item 2 (LGPD), testado pelo usuário em produção (aviso na conta antiga e aceite no cadastro novo). Junto, a correção do `package-lock` que deixava o CI do front vermelho desde a v1.10.0.
