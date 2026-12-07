import { Link } from 'react-router-dom';
import { DocumentoLegal } from '../components/DocumentoLegal';
import { CONTATO_PRIVACIDADE, CONTROLADOR_NOME } from '../lib/legal';

// Política de privacidade (LGPD, Lei 13.709/2018). O texto descreve o que o
// código faz de fato: ao mudar o que se coleta, para onde vai ou por quanto
// tempo fica, atualize aqui e troque a versão em lib/legal.ts e TermosDeUso.java.
export function PrivacidadePage() {
  return (
    <DocumentoLegal titulo="Política de privacidade">
      <p>
        Esta política explica quais dados pessoais o Entrevix usa, para quê, com quem eles são
        compartilhados e como você exerce os seus direitos, conforme a Lei Geral de Proteção de
        Dados (LGPD, Lei nº 13.709/2018).
      </p>

      <h2>1. Quem é o responsável</h2>
      <p>
        O Entrevix é mantido por <strong>{CONTROLADOR_NOME}</strong>, pessoa física, que é o
        controlador dos dados tratados na plataforma. Para qualquer assunto de privacidade, escreva
        para <a href={`mailto:${CONTATO_PRIVACIDADE}`}>{CONTATO_PRIVACIDADE}</a>. Esse também é o
        canal do encarregado (art. 41 da LGPD).
      </p>
      <p>
        Nos <strong>testes de empresa</strong>, a empresa que criou o teste decide como usa os
        resultados no processo seletivo dela e responde por isso como controladora. Nesse caso, o
        Entrevix trata os dados em nome da empresa.
      </p>

      <h2>2. Quais dados usamos</h2>
      <ul>
        <li>
          <strong>Cadastro:</strong> nome, email e senha (guardada só como hash, nunca em texto). Para
          candidatos, o CPF. Para recrutadores, a empresa (nome, CNPJ se informado, descrição, site,
          setor, tamanho, cidade, logo e cor) e, se quiserem, uma foto.
        </li>
        <li>
          <strong>Treinos:</strong> o cargo ou a stack, o nível, a descrição da vaga se você colar uma,
          as perguntas, as suas respostas, as avaliações e o relatório final. Também a meta de treinos
          e a sequência de dias, se você criar uma.
        </li>
        <li>
          <strong>Currículo:</strong> o texto do PDF que você envia vai para a IA. O arquivo em si não
          é guardado; guardamos só a análise (nota, resumo, pontos fortes e melhorias).
        </li>
        <li>
          <strong>Voz:</strong> quando você responde falando, o áudio vai para a transcrição e volta como
          texto. O áudio não é guardado. A leitura das perguntas em voz alta usa a voz do seu navegador,
          sem enviar nada.
        </li>
        <li>
          <strong>Testes de empresa:</strong> as respostas, as avaliações e o relatório. Para a
          integridade do teste, também registramos, em cada resposta, as tentativas de colar texto, as
          saídas da aba ou da janela, o tempo fora e o tempo até o envio. Você é avisado disso antes de
          começar.
        </li>
        <li>
          <strong>Chat de ajuda:</strong> as mensagens vão para a IA para gerar a resposta e não são
          guardadas.
        </li>
        <li>
          <strong>Dados técnicos:</strong> o endereço IP, usado só na memória do servidor para limitar o
          número de pedidos por minuto; registros técnicos do servidor; e relatórios de erro, sem nome,
          email nem os tokens dos links.
        </li>
        <li>
          <strong>No seu navegador:</strong> a sessão, os rascunhos das respostas e as preferências ficam
          no armazenamento local do navegador. Não usamos cookies de publicidade nem de análise de
          audiência.
        </li>
      </ul>

      <h2>3. Para que usamos e com qual base legal</h2>
      <ul>
        <li>
          <strong>Prestar o serviço</strong> (criar a conta, gerar perguntas, avaliar respostas, montar
          relatórios, aplicar testes de empresa e enviar os emails do serviço, como confirmação de
          email, recuperação de senha, convites e avisos): execução do contrato (art. 7º, V).
        </li>
        <li>
          <strong>CPF:</strong> evitar contas duplicadas e fraudes, um interesse legítimo (art. 7º, IX).
        </li>
        <li>
          <strong>Sinais de integridade nos testes de empresa:</strong> interesse legítimo da empresa em
          um processo seletivo justo, com aviso prévio ao candidato (art. 7º, IX).
        </li>
        <li>
          <strong>Lembretes da meta por email:</strong> só se você ativar, e você pode desligar quando
          quiser.
        </li>
        <li>
          <strong>Segurança e correção de erros:</strong> interesse legítimo (art. 7º, IX).
        </li>
      </ul>
      <p>Não vendemos dados pessoais e não os usamos para publicidade.</p>

      <h2>4. Inteligência artificial e decisões automatizadas</h2>
      <p>
        As perguntas, as notas, os comentários e as recomendações são gerados por inteligência
        artificial (OpenAI). Eles podem conter erros e servem de apoio. Nos testes de empresa, a
        decisão sobre a vaga é da empresa. Você pode pedir a revisão de uma avaliação feita de forma
        automatizada e informações sobre os critérios usados (art. 20 da LGPD) pelo email de contato.
      </p>
      <p>
        Pelas regras da OpenAI para o uso por API, o conteúdo enviado não é usado para treinar os
        modelos dela.
      </p>

      <h2>5. Com quem compartilhamos</h2>
      <ul>
        <li>
          <strong>Empresas que convidam você para um teste:</strong> veem o seu nome, o seu email, as
          respostas, as avaliações, o relatório e os sinais de integridade daquele teste. Não veem os
          seus treinos.
        </li>
        <li>
          <strong>Quem recebe um link de relatório que você compartilha:</strong> vê aquele relatório
          até você desativar o link.
        </li>
        <li>
          <strong>Fornecedores que operam o serviço</strong>, cada um só com o necessário: OpenAI
          (inteligência artificial e transcrição), Render (servidor), Supabase (banco de dados), Vercel
          (site), Cloudflare (domínio), Brevo (envio de emails) e Sentry (relatórios de erro).
        </li>
        <li>
          <strong>Autoridades</strong>, quando a lei ou uma ordem judicial exigir.
        </li>
      </ul>
      <p>
        Alguns desses fornecedores guardam ou processam dados fora do Brasil, principalmente nos
        Estados Unidos e na União Europeia. Essas transferências seguem o art. 33 da LGPD e as garantias
        contratuais de proteção de dados desses fornecedores.
      </p>

      <h2>6. Por quanto tempo guardamos</h2>
      <p>
        Os dados ficam enquanto a sua conta existir. Ao excluir a conta em{' '}
        <Link to="/conta?tab=config">Minha conta</Link>, apagamos a conta, os treinos, as análises de
        currículo e as entrevistas de testes de empresa (que a empresa deixa de ver). Links de
        recuperação de senha e de confirmação de email expiram sozinhos. Registros técnicos e cópias de
        segurança dos fornecedores podem durar mais um curto período, até serem apagados pela rotina
        deles.
      </p>

      <h2>7. Seus direitos</h2>
      <p>Pela LGPD (art. 18), você pode pedir, a qualquer momento:</p>
      <ul>
        <li>a confirmação de que tratamos os seus dados e o acesso a eles;</li>
        <li>a correção de dados incompletos ou errados (o nome você mesmo edita em Minha conta);</li>
        <li>a anonimização, o bloqueio ou a eliminação de dados desnecessários ou tratados em desacordo com a lei;</li>
        <li>a portabilidade dos dados;</li>
        <li>a eliminação dos dados (a exclusão da conta faz isso na hora);</li>
        <li>a informação sobre com quem compartilhamos os dados;</li>
        <li>a revogação do consentimento, quando ele for a base do tratamento;</li>
        <li>a oposição a um tratamento feito com base no interesse legítimo.</li>
      </ul>
      <p>
        Escreva para <a href={`mailto:${CONTATO_PRIVACIDADE}`}>{CONTATO_PRIVACIDADE}</a>. Respondemos
        em até 15 dias. Se não ficar satisfeito, você pode reclamar à Autoridade Nacional de Proteção
        de Dados (ANPD).
      </p>

      <h2>8. Segurança</h2>
      <p>
        Usamos conexão criptografada (HTTPS), senhas guardadas com hash, links de uso único guardados
        só como hash e controle de acesso por tipo de conta e por empresa. Nenhum sistema é
        totalmente seguro; se acontecer um incidente com risco relevante, avisaremos você e a ANPD.
      </p>

      <h2>9. Idade mínima</h2>
      <p>O Entrevix é destinado a maiores de 18 anos.</p>

      <h2>10. Mudanças nesta política</h2>
      <p>
        Quando houver mudança relevante, avisaremos no próprio app e pediremos um novo aceite. A data da
        última atualização fica no topo desta página.
      </p>
    </DocumentoLegal>
  );
}
