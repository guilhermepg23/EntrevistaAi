-- v1.4, item 9: sinais de integridade nas respostas de teste de empresa.
-- Medidos no navegador do candidato e guardados junto da resposta. Ficam null
-- no treino e nas respostas anteriores a esta versão (não medido ≠ zero).
alter table answers
    add column colagens_bloqueadas integer,
    add column saidas_aba          integer,
    add column segundos_fora       integer,
    add column segundos_resposta   integer;
