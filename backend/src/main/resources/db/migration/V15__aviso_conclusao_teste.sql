-- v1.4, item 11: aviso por email a quem criou o teste quando um candidato
-- termina. Ligado por padrão; só quem criou o teste pode desligar.
alter table assessments
    add column avisar_conclusao boolean not null default true;
