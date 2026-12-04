# Conta de recrutador (modo empresa)

O modo empresa tem cores próprias (a cor da marca da empresa ou, se ela não tiver uma, verde-petróleo) e, no topo, o selo com o nome e a logo da empresa. O menu do topo tem Painel, Testes, Equipe e Empresa.

## Confirmar o email

Quem cria a empresa pelo cadastro recebe um email com o link "Confirme seu email". Até abrir esse link, a conta entra e navega, mas não cria testes nem convida candidatos ou colegas; o aviso amarelo no topo tem "Reenviar email" (de novo depois de um minuto; confira o spam) e "Já confirmei". Quem entra pelo convite de equipe já tem o email confirmado.

## Empresa e papéis
- Cada recrutador pertence a uma empresa e tem a própria conta; ninguém compartilha o login da empresa. Quem escolhe "Quero cadastrar minha empresa" no cadastro cria a empresa (nome obrigatório, CNPJ opcional) e vira administrador. Os outros recrutadores entram pelo convite de equipe.
- Recrutador removido da equipe fica sem empresa; o Painel mostra o formulário para criar uma empresa nova.
- **Papéis:** ADMIN (administrador) ou RECRUTADOR. Os dois criam testes, convidam candidatos e veem resultados. Só o ADMIN edita os dados da empresa, a logo, o perfil público e a cor da marca, e só ele gerencia a equipe.
- A empresa pode ter vários administradores, mas sempre precisa de pelo menos um.

## Equipe
No menu "Equipe":
- **Convidar recrutador:** informe o email e escolha a validade do convite, de 2 a 7 dias. O link chega por email quando o envio está disponível. Ele também aparece na tela para copiar, mas só nessa hora: se perder, cancele o convite e convide de novo.
- Quem recebe o convite abre o link e cria a conta de recrutador ali mesmo, já dentro da empresa: informa nome e senha, e o email é o do convite. O convite é para quem ainda não tem conta com esse email.
- **Convites pendentes** podem ser cancelados.
- **Membros:** o ADMIN promove um membro a ADMIN, volta um ADMIN para RECRUTADOR e remove membros. Não dá para tirar o último ADMIN.

## Configurações da empresa
No menu "Empresa" (ou em "Configurações da empresa", no menu do seu nome). Só o ADMIN edita; os outros só veem.
- **Dados da empresa:** nome, CNPJ e o texto "Sobre a empresa", que o candidato vê no convite.
- **Logo:** PNG, JPEG ou WebP (SVG não). O app reduz a imagem antes de enviar. A logo aparece no topo do modo empresa, no convite, na aba Convites do candidato e no teste.
- **Perfil público:** site, setor, tamanho e cidade, todos opcionais. Aparecem para o candidato em "Sobre a empresa". O site precisa ser um endereço http ou https.
- **Cor da marca:** escolha a cor pelo seletor ou digite o código (por exemplo #1a73e8). A cor vira a cor do modo empresa para toda a equipe (topo, botões, links e o painel) e serve de destaque no convite e no teste que o candidato vê. Se a cor for clara demais para ler, o app usa uma versão mais escura dela, e a prévia avisa quando isso acontece. "Remover cor" volta o modo empresa ao verde-petróleo.

## Foto
Cada recrutador pode pôr a própria foto em Minha conta, na aba Configurações, seção "Foto". Ela aparece na tela Equipe. Dá para trocar ou remover a qualquer momento.

## Criar um teste de entrevista
Menu "Testes", botão "Novo teste":
- **Título**, **stack**, **nível** (Júnior, Pleno ou Sênior) e **número de perguntas**.
- **Descrição da vaga:** guia as perguntas que a IA faz.
- **Perguntas fixas (opcional):** são feitas primeiro, na ordem, antes das que a IA gera. Sem perguntas fixas, a IA gera todas.
- O teste vale 3 meses a partir da criação.
- Dá para editar o teste até alguém começar a fazê-lo. Depois disso, ele não pode mais ser editado, para todos os candidatos responderem ao mesmo teste.
- **Arquivar** encerra o teste: ele sai da lista de abertos e para de aceitar novos candidatos.
- O formulário guarda um rascunho no navegador; se a página recarregar, o que foi preenchido volta.

## Convidar candidatos
No detalhe do teste, em "Convidar candidato":
- Informe o email do candidato. O convite vai por email quando o envio está disponível, e o link aparece na tela para copiar e mandar por WhatsApp, LinkedIn ou outro canal. O link só aparece nessa hora: se perder, convide o mesmo email de novo.
- O convite vale enquanto o teste estiver aberto. Cada link é de uso único.
- O candidato precisa entrar com uma conta de candidato com o email convidado. Se não tiver, ele cria a conta pelo próprio link.
- Cada convite gera uma única entrevista; o candidato não refaz o teste.
- Convites ainda não usados podem ser cancelados.

## Resultados
No detalhe do teste, a seção "Resultados" lista quem começou o teste, com andamento, nota, recomendação e nível.
- Dá para ordenar por maior nota ou mais recentes e filtrar por recomendação.
- Clique num candidato para ver o resultado completo: o relatório da IA (nota, nível, pontos fortes e de melhoria) e cada pergunta com a resposta e a avaliação.
- **Integridade:** no teste, o candidato não consegue colar nem arrastar texto no campo de resposta, e é avisado antes de começar. O resultado mostra um quadro "Integridade" com o total de tentativas de colar e de saídas da aba (com o tempo fora), e cada resposta traz uma linha como "Tentou colar 2 vezes · Saiu da aba 1 vez (40 s fora) · Respondeu em 2 min". Na lista, quem teve alerta aparece com "⚠ N respostas com sinal de cola". São indícios medidos no navegador do candidato, não prova: trocar de aba pode ter outro motivo. Testes feitos antes dessa função não têm esses dados.
- **Comparar:** marque de 2 a 4 candidatos na lista de resultados e clique em "Comparar". A comparação mostra, lado a lado, a situação, a nota, a recomendação, o nível, a integridade, o resumo, os pontos fortes e de melhoria e a nota média por tópico. As perguntas são geradas pela IA para cada candidato, então nem todos passam pelos mesmos tópicos (aparece "—").
- **Exportar:** "Exportar CSV", no topo dos resultados, baixa uma planilha com uma linha por candidato (nome, email, situação, datas, perguntas respondidas, nota, recomendação, nível e respostas com alerta de integridade). Abre direto no Excel e no Google Planilhas.
- **PDF:** no resultado de um candidato ou na comparação, "Imprimir / salvar PDF" abre a impressão do navegador; escolha "Salvar como PDF" como destino.
- **Aviso por email:** quando um candidato termina um teste, quem criou o teste recebe um email com o nome do candidato, a nota (quando o relatório já ficou pronto) e o link do resultado. Se o candidato desiste no meio ("Sair do teste"), o email diz quantas perguntas ele respondeu. O aviso vai só para quem criou o teste, e só essa pessoa pode desligá-lo, no detalhe do teste, em "Avisar por email quando um candidato terminar ou desistir". Os colegas veem para quem o aviso vai, mas não mudam.
- O relatório é gerado sozinho quando o candidato termina, e pode levar alguns instantes ("Relatório em preparo").
- Qualquer membro da empresa vê os resultados de todos os testes da empresa.
- A recomendação é uma sugestão da IA para apoiar a decisão, não uma decisão automática.

## O que a conta de recrutador não faz
- Não faz treinos de entrevista nem testes; isso é da conta de candidato.
- Não fala com o candidato pelo app: o contato sobre o processo seletivo é por fora.
