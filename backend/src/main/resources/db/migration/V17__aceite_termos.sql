-- Termos de uso e política de privacidade (LGPD). Guarda qual versão dos
-- documentos a pessoa aceitou e quando. Null = ainda não aceitou: as contas
-- que já existiam veem um aviso ao entrar e aceitam por POST /account/termos.
alter table users
    add column termos_versao varchar(20),
    add column termos_aceitos_em timestamptz;
