import { Link } from 'react-router-dom';
import { DocumentoLegal } from '../components/DocumentoLegal';
import { CONTATO_PRIVACIDADE, CONTROLADOR_NOME } from '../lib/legal';

// Termos de uso. Ao mudar o texto de forma relevante, troque a versão em
// lib/legal.ts e TermosDeUso.java para pedir um novo aceite.
export function TermosPage() {
  return (
    <DocumentoLegal titulo="Termos de uso">
      <p>
        Estes termos regem o uso do Entrevix, plataforma de treino de entrevistas e de testes de
        seleção com inteligência artificial, mantida por <strong>{CONTROLADOR_NOME}</strong>. Ao criar
        uma conta, você declara que leu e aceita estes termos e a{' '}
        <Link to="/privacidade">Política de privacidade</Link>.
      </p>

      <h2>1. O serviço</h2>
      <ul>
        <li>
          <strong>Candidatos</strong> treinam entrevistas técnicas e comportamentais, analisam o
          currículo e fazem os testes para os quais foram convidados.
        </li>
        <li>
          <strong>Recrutadores</strong>, em nome de uma empresa, montam testes, convidam candidatos e
          veem os resultados.
        </li>
      </ul>
      <p>
        O Entrevix é gratuito hoje. Se isso mudar, avisaremos antes, e nada já feito será cobrado.
      </p>

      <h2>2. A sua conta</h2>
      <ul>
        <li>Você precisa ter 18 anos ou mais.</li>
        <li>Os dados do cadastro devem ser verdadeiros, e o CPF deve ser o seu.</li>
        <li>
          A conta é pessoal. Guarde a senha e não a compartilhe; cada recrutador entra com o próprio
          login.
        </li>
        <li>
          Quem cadastra uma empresa declara que tem autorização para representá-la e responde pelos
          testes que a equipe cria e pelo uso que faz dos resultados.
        </li>
      </ul>

      <h2>3. O que não é permitido</h2>
      <ul>
        <li>se passar por outra pessoa ou por uma empresa que você não representa;</li>
        <li>burlar um teste de empresa, por exemplo pedindo que outra pessoa responda por você;</li>
        <li>
          usar a plataforma para discriminar candidatos por origem, raça, gênero, idade, religião,
          deficiência ou qualquer outro motivo proibido por lei;
        </li>
        <li>enviar conteúdo ilegal, ofensivo ou que viole direitos de terceiros;</li>
        <li>
          tentar acessar dados de outras contas, sobrecarregar o serviço com automações ou contornar os
          limites de uso.
        </li>
      </ul>
      <p>Contas que descumprirem estes termos podem ser suspensas ou excluídas.</p>

      <h2>4. O seu conteúdo</h2>
      <p>
        As respostas, os currículos e os textos que você envia continuam seus. Você nos autoriza a
        usá-los só para prestar o serviço: gerar as perguntas e as avaliações, mostrar os seus
        resultados e, nos testes de empresa, mostrá-los à empresa que convidou você.
      </p>

      <h2>5. Inteligência artificial</h2>
      <p>
        As perguntas, as notas e os relatórios são gerados por inteligência artificial e podem conter
        erros. Eles servem de apoio para o seu estudo e para a avaliação da empresa, mas não substituem
        o julgamento humano. O Entrevix não garante aprovação em entrevistas nem contratação.
      </p>

      <h2>6. Disponibilidade</h2>
      <p>
        Fazemos o possível para manter o serviço no ar, mas ele pode ficar lento ou fora do ar em
        alguns momentos, inclusive para manutenção. Podemos mudar ou encerrar funções, com aviso prévio
        sempre que a mudança afetar o que você usa.
      </p>

      <h2>7. Encerramento</h2>
      <p>
        Você pode excluir a sua conta quando quiser, em <Link to="/conta?tab=config">Minha conta</Link>.
        Se for o último administrador de uma empresa com outros membros, passe a administração a
        alguém antes.
      </p>

      <h2>8. Responsabilidade</h2>
      <p>
        Na medida permitida pela lei, o Entrevix não responde por decisões tomadas com base nas
        avaliações da IA, nem pelo uso que as empresas fazem dos resultados dos testes. Nada nestes
        termos afasta os direitos garantidos pelo Código de Defesa do Consumidor.
      </p>

      <h2>9. Mudanças nestes termos</h2>
      <p>
        Quando houver mudança relevante, avisaremos no próprio app e pediremos um novo aceite para
        continuar usando a conta.
      </p>

      <h2>10. Lei e foro</h2>
      <p>
        Estes termos seguem a lei brasileira. Fica eleito o foro do domicílio do usuário.
      </p>

      <h2>11. Contato</h2>
      <p>
        Dúvidas sobre estes termos: <a href={`mailto:${CONTATO_PRIVACIDADE}`}>{CONTATO_PRIVACIDADE}</a>.
      </p>
    </DocumentoLegal>
  );
}
