-- v1.4, item 3: confirmação de email no cadastro.
-- email_confirmado_em null = ainda não confirmou. As contas que já existiam
-- contam como confirmadas (usaram o app sem essa regra e recebem os emails).
-- O link de confirmação guarda só o hash do token, como a recuperação de senha;
-- um link por conta (pedir outro substitui o anterior).
alter table users
    add column email_confirmado_em timestamptz,
    add column confirmacao_token_hash varchar(64) unique,
    add column confirmacao_expira_em timestamptz,
    add column confirmacao_enviada_em timestamptz;

update users set email_confirmado_em = coalesce(criado_em, now());
