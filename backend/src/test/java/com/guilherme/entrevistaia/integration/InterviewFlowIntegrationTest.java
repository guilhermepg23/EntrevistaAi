package com.guilherme.entrevistaia.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guilherme.entrevistaia.ai.*;
import com.guilherme.entrevistaia.entity.AvaliacaoEtapaStar;
import com.guilherme.entrevistaia.entity.Dificuldade;
import com.guilherme.entrevistaia.entity.EtapaStar;
import com.guilherme.entrevistaia.entity.StatusEtapaStar;
import com.guilherme.entrevistaia.entity.NivelDominio;
import com.guilherme.entrevistaia.entity.NivelPercebido;
import com.guilherme.entrevistaia.entity.Recomendacao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Diferente dos outros testes (unitários, com tudo mockado), este sobe a
// aplicação Spring inteira de verdade — banco Postgres real via Testcontainers
// (não H2: queremos pegar problemas de sintaxe/tipo específicos do Postgres,
// e também validar o comportamento real do open-in-view com lazy loading,
// ver decisão em application.yml) — só os 3 clients de IA são mockados, pra
// não depender de internet/custo de API real nem tornar o teste não-determinístico.
//
// Cobre o caminho feliz completo: registro -> criar entrevista -> gerar
// pergunta -> responder (finalizando a entrevista) -> gerar relatório
// (e reaproveitar no segundo GET) -> aparecer certo no histórico.
// disabledWithoutDocker=true: em vez de falhar o build inteiro quando o
// Docker não está disponível/detectável (ex.: incompatibilidade conhecida
// entre o client Java do Testcontainers e certas versões do Docker Desktop
// no Windows — ver README), a classe inteira é pulada.
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class InterviewFlowIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void aiKeyNaoUsada(DynamicPropertyRegistry registry) {
        // Os 3 clients de IA são mockados abaixo, então a chave nunca é
        // realmente usada — só existe pra a aplicação subir sem reclamar.
        registry.add("openai.api-key", () -> "sk-nao-usada-em-teste");
    }

    @Autowired private org.springframework.test.web.servlet.MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private AiQuestionGenerator questionGenerator;
    @MockBean private AiAnswerEvaluator answerEvaluator;
    @MockBean private AiReportGenerator reportGenerator;
    @MockBean private com.guilherme.entrevistaia.mail.ConfirmacaoEmailMailer confirmacaoMailer;

    // v1.4: o tipo e as etapas STAR (tabela answer_star, V12) vão ao banco e
    // voltam na transcrição em ordem S, T, A, R.
    @Test
    void treinoComportamental_salvaEDevolveAsEtapasStar() throws Exception {
        String email = "star-" + UUID.randomUUID() + "@teste.com";
        MvcResult registerResult = mockMvc.perform(post("/auth/register")
                .contentType("application/json")
                .content("""
                    {"aceitouTermos": true, "email": "%s", "senha": "123456", "nome": "Star", "cpf": "39053344705"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(registerResult.getResponse().getContentAsString())
            .get("token").asText();
        confirmarEmail(email);

        MvcResult startResult = mockMvc.perform(post("/interviews")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content("""
                    {"stack": "Desenvolvedor back-end", "nivel": "pleno", "totalPerguntas": 5, "tipo": "COMPORTAMENTAL"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tipo").value("COMPORTAMENTAL"))
            .andReturn();
        UUID interviewId = UUID.fromString(
            objectMapper.readTree(startResult.getResponse().getContentAsString()).get("id").asText());

        when(questionGenerator.generate(any(), eq(1))).thenReturn(
            new AiQuestionResult("Conte sobre um conflito no time.", "Conflito", Dificuldade.INTERMEDIARIO, "motivo"));
        MvcResult questionResult = mockMvc.perform(get("/interviews/{id}/next-question", interviewId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
        UUID questionId = UUID.fromString(
            objectMapper.readTree(questionResult.getResponse().getContentAsString()).get("id").asText());

        when(answerEvaluator.evaluate(any(), eq("Uma vez no projeto X..."))).thenReturn(
            new AiEvaluationResult(6, "ok", List.of(), List.of(), NivelDominio.INTERMEDIARIO, "modelo", List.of(
                new AvaliacaoEtapaStar(EtapaStar.RESULTADO, StatusEtapaStar.AUSENTE, "Faltou o desfecho."),
                new AvaliacaoEtapaStar(EtapaStar.SITUACAO, StatusEtapaStar.CLARA, "Contexto claro."),
                new AvaliacaoEtapaStar(EtapaStar.TAREFA, StatusEtapaStar.CLARA, null),
                new AvaliacaoEtapaStar(EtapaStar.ACAO, StatusEtapaStar.FRACA, "Só \"nós\"."))));

        mockMvc.perform(post("/interviews/questions/{id}/answer", questionId)
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content("""
                    {"resposta": "Uma vez no projeto X..."}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.star[0].etapa").value("SITUACAO"))
            .andExpect(jsonPath("$.star[3].status").value("AUSENTE"));

        mockMvc.perform(get("/interviews/{id}/transcript", interviewId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].star.length()").value(4))
            .andExpect(jsonPath("$[0].star[0].etapa").value("SITUACAO"))
            .andExpect(jsonPath("$[0].star[2].etapa").value("ACAO"))
            .andExpect(jsonPath("$[0].star[2].comentario").value("Só \"nós\"."))
            .andExpect(jsonPath("$[0].star[3].comentario").value("Faltou o desfecho."));
    }

    @Test
    void fluxoCompletoDeEntrevista_deveFuncionarDoRegistroAoRelatorio() throws Exception {
        String email = "integracao-" + UUID.randomUUID() + "@teste.com";

        // 1. Registro -> token JWT de verdade, validado pelo filtro real.
        MvcResult registerResult = mockMvc.perform(post("/auth/register")
                .contentType("application/json")
                .content("""
                    {"aceitouTermos": true, "email": "%s", "senha": "123456", "nome": "Integração", "cpf": "52998224725"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(registerResult.getResponse().getContentAsString())
            .get("token").asText();

        // Sem confirmar o email, o treino não começa (v1.4, item 3).
        mockMvc.perform(post("/interviews")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content("""
                    {"stack": "Java", "nivel": "pleno", "totalPerguntas": 5}
                    """))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("EMAIL_NOT_CONFIRMED"));
        confirmarEmail(email);
        mockMvc.perform(get("/account").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.emailConfirmado").value(true));

        // 2. Cria entrevista de 1 pergunta só, pra forçar finalização na primeira resposta.
        MvcResult startResult = mockMvc.perform(post("/interviews")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content("""
                    {"stack": "Java", "nivel": "junior", "totalPerguntas": 5}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.totalPerguntas").value(5))
            .andReturn();
        JsonNode interview = objectMapper.readTree(startResult.getResponse().getContentAsString());
        UUID interviewId = UUID.fromString(interview.get("id").asText());

        // 3. Gera a pergunta (IA mockada) e persiste de verdade no Postgres.
        when(questionGenerator.generate(any(), eq(1))).thenReturn(
            new AiQuestionResult("O que é a JVM?", "JVM", Dificuldade.BASICO, "motivo"));

        MvcResult questionResult = mockMvc.perform(get("/interviews/{id}/next-question", interviewId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pergunta").value("O que é a JVM?"))
            .andReturn();
        UUID questionId = UUID.fromString(
            objectMapper.readTree(questionResult.getResponse().getContentAsString()).get("id").asText());

        // 4. Responde (IA mockada) — como totalPerguntas ficou 5 mas só
        // respondemos a 1ª, a entrevista NÃO deve finalizar ainda.
        when(answerEvaluator.evaluate(any(), eq("A JVM executa bytecode Java."))).thenReturn(
            new AiEvaluationResult(8, "boa resposta", List.of("clareza"), List.of("faltou detalhe"),
                NivelDominio.INTERMEDIARIO, "resposta modelo"));

        mockMvc.perform(post("/interviews/questions/{id}/answer", questionId)
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content("""
                    {"resposta": "A JVM executa bytecode Java."}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nota").value(8))
            .andExpect(jsonPath("$.interviewFinalizada").value(false));

        // 5. Relatório não pode ser gerado com a entrevista ainda EM_ANDAMENTO.
        mockMvc.perform(get("/interviews/{id}/report", interviewId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errorCode").value("INVALID_INTERVIEW_STATE"));
        verifyNoInteractions(reportGenerator);

        // 6. Histórico reflete o estado real persistido: 1 de 5 perguntas
        // respondidas, ainda em andamento. Esse é o caminho que exercita
        // Interview.getQuestions()/Question.getAnswer() fora da transação do
        // service (ver InterviewResponse.from) — só funciona graças ao
        // spring.jpa.open-in-view=true (decisão registrada em application.yml).
        mockMvc.perform(get("/interviews").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("EM_ANDAMENTO"))
            .andExpect(jsonPath("$[0].perguntasRespondidas").value(1));
    }

    @Test
    void relatorio_deveSerGeradoUmaVezEReaproveitadoNasChamadasSeguintes() throws Exception {
        String email = "integracao-report-" + UUID.randomUUID() + "@teste.com";

        MvcResult registerResult = mockMvc.perform(post("/auth/register")
                .contentType("application/json")
                .content("""
                    {"aceitouTermos": true, "email": "%s", "senha": "123456", "nome": "Integração Report", "cpf": "11144477735"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(registerResult.getResponse().getContentAsString())
            .get("token").asText();
        confirmarEmail(email);

        // Entrevista de 1 pergunta só, pra finalizar (e liberar /report) com
        // uma única chamada de next-question + answer.
        MvcResult startResult = mockMvc.perform(post("/interviews")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content("""
                    {"stack": "Java", "nivel": "junior", "totalPerguntas": 5}
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID interviewId = UUID.fromString(
            objectMapper.readTree(startResult.getResponse().getContentAsString()).get("id").asText());

        when(questionGenerator.generate(any(), anyInt())).thenAnswer(invocation ->
            new AiQuestionResult("Pergunta " + invocation.getArgument(1), "Geral", Dificuldade.BASICO, "motivo"));
        when(answerEvaluator.evaluate(any(), any())).thenReturn(
            new AiEvaluationResult(10, "perfeito", List.of(), List.of(), NivelDominio.AVANCADO, "resposta modelo"));

        // Responde as 5 perguntas em sequência pra finalizar de verdade a entrevista.
        for (int ordem = 1; ordem <= 5; ordem++) {
            MvcResult questionResult = mockMvc.perform(get("/interviews/{id}/next-question", interviewId)
                    .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
            UUID questionId = UUID.fromString(
                objectMapper.readTree(questionResult.getResponse().getContentAsString()).get("id").asText());

            mockMvc.perform(post("/interviews/questions/{id}/answer", questionId)
                    .header("Authorization", "Bearer " + token)
                    .contentType("application/json")
                    .content("""
                        {"resposta": "resposta %d"}
                        """.formatted(ordem)))
                .andExpect(status().isOk());
        }

        when(reportGenerator.generate(any())).thenReturn(new AiReportResult(
            9, "resumo executivo do teste", List.of("forte1"), List.of("fraco1"), List.of("estudar X"),
            NivelPercebido.PLENO, Recomendacao.APROVADO));

        mockMvc.perform(get("/interviews/{id}/report", interviewId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.notaGeral").value(9))
            .andExpect(jsonPath("$.recomendacao").value("APROVADO"));

        // Segunda chamada: não deve chamar a IA de novo, só reaproveitar o
        // relatório já persistido.
        mockMvc.perform(get("/interviews/{id}/report", interviewId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.notaGeral").value(9));

        verify(reportGenerator, times(1)).generate(any());
    }

    // Caminho real ponta a ponta: tipo escolhido no cadastro -> coluna users.tipo
    // (migration V2) -> JwtAuthenticationFilter relê o User e monta a authority
    // -> SecurityConfig barra a rota de candidato com 403 + errorCode.
    @Test
    void recrutador_cadastradoComoTalNaoAcessaEntrevistas() throws Exception {
        String email = "integracao-rh-" + UUID.randomUUID() + "@teste.com";

        MvcResult registerResult = mockMvc.perform(post("/auth/register")
                .contentType("application/json")
                .content("""
                    {"aceitouTermos": true, "email": "%s", "senha": "123456", "nome": "Recrutadora",
                     "nomeEmpresa": "Acme", "cnpj": "11.222.333/0001-81", "tipo": "RECRUTADOR"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tipo").value("RECRUTADOR"))
            .andReturn();
        String token = objectMapper.readTree(registerResult.getResponse().getContentAsString())
            .get("token").asText();

        mockMvc.perform(get("/interviews").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED_ACCOUNT_TYPE"));

        // Rotas comuns aos dois tipos continuam abertas pra ele. Sem CPF; a
        // empresa fundada no cadastro aparece na conta, com ele de ADMIN.
        mockMvc.perform(get("/account").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tipo").value("RECRUTADOR"))
            .andExpect(jsonPath("$.cpfMascarado").doesNotExist())
            .andExpect(jsonPath("$.nomeEmpresa").value("Acme"))
            .andExpect(jsonPath("$.papelEmpresa").value("ADMIN"));

        // O CNPJ mora na empresa (tabela da V4), só com dígitos.
        mockMvc.perform(get("/company").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cnpj").value("11222333000181"))
            .andExpect(jsonPath("$.totalMembros").value(1));
    }

    // Equipe de ponta a ponta no Postgres de verdade: ADMIN convida -> convidado
    // vê o convite (público) e cria a conta por ele -> entra como RECRUTADOR ->
    // ADMIN promove, e a regra do último ADMIN segura o rebaixamento quando
    // sobraria nenhum -> ADMIN remove o membro, que fica sem empresa.
    @Test
    void equipe_conviteAceitePromocaoERemocao() throws Exception {
        String tokenAdmin = registrarRecrutador("integracao-admin-" + UUID.randomUUID() + "@teste.com", "Equipe SA");

        String emailConvidado = "integracao-convidado-" + UUID.randomUUID() + "@teste.com";
        MvcResult conviteResult = mockMvc.perform(post("/company/invites")
                .header("Authorization", "Bearer " + tokenAdmin)
                .contentType("application/json")
                .content("""
                    {"email": "%s", "validadeDias": 2}
                    """.formatted(emailConvidado)))
            .andExpect(status().isCreated())
            // Sem MAIL_HOST no teste: o email não sai, o link é o caminho.
            .andExpect(jsonPath("$.emailEnviado").value(false))
            .andReturn();
        String link = objectMapper.readTree(conviteResult.getResponse().getContentAsString()).get("link").asText();
        String tokenConvite = link.substring(link.lastIndexOf('/') + 1);

        mockMvc.perform(get("/company/invites").header("Authorization", "Bearer " + tokenAdmin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].email").value(emailConvidado));

        mockMvc.perform(get("/auth/team-invites/{token}", tokenConvite))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nomeEmpresa").value("Equipe SA"))
            .andExpect(jsonPath("$.email").value(emailConvidado));

        MvcResult aceiteResult = mockMvc.perform(post("/auth/team-invites/{token}/accept", tokenConvite)
                .contentType("application/json")
                .content("""
                    {"aceitouTermos": true, "nome": "Convidada", "senha": "123456"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tipo").value("RECRUTADOR"))
            .andReturn();
        String tokenConvidada = objectMapper.readTree(aceiteResult.getResponse().getContentAsString())
            .get("token").asText();

        // Convite usado não vale de novo, e sai da lista de pendentes.
        mockMvc.perform(get("/auth/team-invites/{token}", tokenConvite))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/company/invites").header("Authorization", "Bearer " + tokenAdmin))
            .andExpect(jsonPath("$.length()").value(0));

        // A convidada está na mesma empresa, como RECRUTADOR, e não pode convidar.
        mockMvc.perform(get("/company").header("Authorization", "Bearer " + tokenConvidada))
            .andExpect(jsonPath("$.nome").value("Equipe SA"))
            .andExpect(jsonPath("$.meuPapel").value("RECRUTADOR"))
            .andExpect(jsonPath("$.totalMembros").value(2));
        mockMvc.perform(post("/company/invites")
                .header("Authorization", "Bearer " + tokenConvidada)
                .contentType("application/json")
                .content("""
                    {"email": "outro@teste.com", "validadeDias": 3}
                    """))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("COMPANY_ADMIN_REQUIRED"));

        JsonNode membros = objectMapper.readTree(mockMvc.perform(get("/company/members")
                .header("Authorization", "Bearer " + tokenAdmin))
            .andReturn().getResponse().getContentAsString());
        String idAdmin = null;
        String idConvidada = null;
        for (JsonNode m : membros) {
            if (m.get("voce").asBoolean()) idAdmin = m.get("id").asText();
            else idConvidada = m.get("id").asText();
        }

        // Único ADMIN não pode se rebaixar...
        mockMvc.perform(patch("/company/members/{id}/role", idAdmin)
                .header("Authorization", "Bearer " + tokenAdmin)
                .contentType("application/json")
                .content("""
                    {"papel": "RECRUTADOR"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errorCode").value("COMPANY_LAST_ADMIN"));

        // ...mas promover a convidada funciona (vários ADMINs).
        mockMvc.perform(patch("/company/members/{id}/role", idConvidada)
                .header("Authorization", "Bearer " + tokenAdmin)
                .contentType("application/json")
                .content("""
                    {"papel": "ADMIN"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.papel").value("ADMIN"));

        // Remover: a conta continua, só fica sem empresa.
        mockMvc.perform(delete("/company/members/{id}", idConvidada)
                .header("Authorization", "Bearer " + tokenAdmin))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/company").header("Authorization", "Bearer " + tokenConvidada))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("COMPANY_NOT_FOUND"));
    }

    private String registrarRecrutador(String email, String nomeEmpresa) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/register")
                .contentType("application/json")
                .content("""
                    {"aceitouTermos": true, "email": "%s", "senha": "123456", "nome": "Admin",
                     "nomeEmpresa": "%s", "tipo": "RECRUTADOR"}
                    """.formatted(email, nomeEmpresa)))
            .andExpect(status().isCreated())
            .andReturn();
        confirmarEmail(email);
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    // Pega o link que iria por email (o mailer é mock) e confirma pela rota
    // pública, como a pessoa faria ao clicar.
    private void confirmarEmail(String email) throws Exception {
        org.mockito.ArgumentCaptor<String> link = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(confirmacaoMailer, org.mockito.Mockito.atLeastOnce())
            .enviar(org.mockito.ArgumentMatchers.eq(email), org.mockito.ArgumentMatchers.any(), link.capture());
        String token = link.getValue().substring(link.getValue().indexOf("token=") + 6);
        mockMvc.perform(post("/auth/confirm-email")
                .contentType("application/json")
                .content("{\"token\": \"" + token + "\"}"))
            .andExpect(status().isNoContent());
    }
}
