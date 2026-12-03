-- v1.4, item 8: meta de treinos do candidato ("entrevista na Acme em 12/12,
-- 5 treinos até lá"). Uma meta por candidato; o progresso é contado a partir
-- de criado_em, com os treinos concluídos (não fica guardado aqui).
--
-- Lembretes por email (meta e sequência): ligados por padrão ao criar a meta,
-- no máximo um por dia (ultimo_lembrete_em) e o de ritmo a cada 3 dias
-- (ultimo_lembrete_ritmo_em). Ver LembreteService.
create table metas_treino (
    user_id                  uuid         not null,
    titulo                   varchar(120) not null,
    data_alvo                date         not null,
    treinos_alvo             integer      not null check (treinos_alvo between 1 and 50),
    criado_em                timestamp(6) with time zone not null,
    lembretes                boolean      not null default true,
    ultimo_lembrete_em       date,
    ultimo_lembrete_ritmo_em date,
    primary key (user_id),
    constraint fk_metas_treino_user foreign key (user_id) references users on delete cascade
);

create index idx_metas_treino_lembretes on metas_treino (data_alvo) where lembretes;
