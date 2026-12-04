package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.entity.Interview;
import com.guilherme.entrevistaia.entity.InterviewStatus;
import com.guilherme.entrevistaia.entity.MetaTreino;
import com.guilherme.entrevistaia.entity.OrigemEntrevista;
import com.guilherme.entrevistaia.entity.TipoConta;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.mail.LembreteMailer;
import com.guilherme.entrevistaia.repository.InterviewRepository;
import com.guilherme.entrevistaia.repository.MetaTreinoRepository;
import com.guilherme.entrevistaia.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LembreteServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 10);

    // Meio-dia em Brasília do dia d.
    private static OffsetDateTime dia(LocalDate d) {
        return d.atTime(12, 0).atOffset(ZoneOffset.ofHours(-3));
    }

    private static MetaTreino meta(LocalDate criada, LocalDate alvo, int treinos) {
        MetaTreino m = new MetaTreino();
        m.setUserId(UUID.randomUUID());
        m.setTitulo("Entrevista na Acme");
        m.setCriadoEm(criada.atTime(9, 0).atOffset(ZoneOffset.ofHours(-3)));
        m.setDataAlvo(alvo);
        m.setTreinosAlvo(treinos);
        return m;
    }

    @Nested
    class Decidir {

        @Test
        void vesperaGanhaDeTudo() {
            MetaTreino m = meta(HOJE.minusDays(5), HOJE.plusDays(1), 5);
            List<OffsetDateTime> feitos = List.of(dia(HOJE.minusDays(1)), dia(HOJE.minusDays(2)));

            Lembrete l = LembreteService.decidir(m, feitos, HOJE).orElseThrow();

            assertThat(l.tipo()).isEqualTo(Lembrete.Tipo.VESPERA);
            assertThat(l.feitos()).isEqualTo(2);
        }

        @Test
        void sequenciaDeDoisDiasSemTreinoHoje() {
            MetaTreino m = meta(HOJE.minusDays(2), HOJE.plusDays(10), 3);
            List<OffsetDateTime> feitos = List.of(dia(HOJE.minusDays(1)), dia(HOJE.minusDays(2)), dia(HOJE.minusDays(4)));

            Lembrete l = LembreteService.decidir(m, feitos, HOJE).orElseThrow();

            assertThat(l.tipo()).isEqualTo(Lembrete.Tipo.SEQUENCIA);
            assertThat(l.sequencia()).isEqualTo(2);
        }

        @Test
        void quemJaTreinouHojeNaoRecebeLembreteDeSequencia() {
            MetaTreino m = meta(HOJE.minusDays(2), HOJE.plusDays(10), 3);
            List<OffsetDateTime> feitos = List.of(dia(HOJE), dia(HOJE.minusDays(1)), dia(HOJE.minusDays(2)));

            assertThat(LembreteService.decidir(m, feitos, HOJE)).isEmpty();
        }

        @Test
        void ritmoAtrasado() {
            // 10 treinos em 10 dias; passados 5, esperava 5 e fez 1.
            MetaTreino m = meta(HOJE.minusDays(5), HOJE.plusDays(5), 10);

            Lembrete l = LembreteService.decidir(m, List.of(dia(HOJE.minusDays(4))), HOJE).orElseThrow();

            assertThat(l.tipo()).isEqualTo(Lembrete.Tipo.RITMO);
            assertThat(l.diasRestantes()).isEqualTo(5);
        }

        @Test
        void ritmoEmDiaNaoGeraLembrete() {
            MetaTreino m = meta(HOJE.minusDays(5), HOJE.plusDays(5), 4);
            List<OffsetDateTime> feitos = List.of(dia(HOJE.minusDays(4)), dia(HOJE.minusDays(2)));

            assertThat(LembreteService.decidir(m, feitos, HOJE)).isEmpty();
        }

        @Test
        void ritmoNoMaximoACadaTresDias_eUmEmailPorDia() {
            MetaTreino m = meta(HOJE.minusDays(5), HOJE.plusDays(5), 10);
            m.setUltimoLembreteRitmoEm(HOJE.minusDays(2));
            assertThat(LembreteService.decidir(m, List.of(), HOJE)).isEmpty();

            m.setUltimoLembreteRitmoEm(HOJE.minusDays(3));
            assertThat(LembreteService.decidir(m, List.of(), HOJE)).isPresent();

            m.setUltimoLembreteEm(HOJE);
            assertThat(LembreteService.decidir(m, List.of(), HOJE)).isEmpty();
        }

        @Test
        void treinosAntesDeCriarAMetaNaoContam() {
            MetaTreino m = meta(HOJE.minusDays(5), HOJE.plusDays(1), 2);
            Lembrete l = LembreteService.decidir(m, List.of(dia(HOJE.minusDays(8))), HOJE).orElseThrow();
            assertThat(l.feitos()).isZero();
        }
    }

    @Nested
    class EnviarDoDia {

        private MetaTreinoRepository metas;
        private UserRepository users;
        private InterviewRepository interviews;
        private LembreteMailer mailer;
        private LembreteService service;
        private User user;
        private MetaTreino meta;

        @BeforeEach
        void setUp() {
            metas = mock(MetaTreinoRepository.class);
            users = mock(UserRepository.class);
            interviews = mock(InterviewRepository.class);
            mailer = mock(LembreteMailer.class);
            // 20:00 UTC = 17:00 em Brasília do dia HOJE.
            Clock clock = Clock.fixed(Instant.parse("2026-12-10T20:00:00Z"), ZoneOffset.UTC);
            service = new LembreteService(metas, users, interviews, mailer, clock);

            user = new User();
            user.setId(UUID.randomUUID());
            user.setEmail("ana@x.com");
            user.setEmailConfirmadoEm(java.time.OffsetDateTime.parse("2026-01-01T00:00:00Z"));
            user.setNome("Ana");
            user.setTipo(TipoConta.CANDIDATO);
            meta = meta(HOJE.minusDays(5), HOJE.plusDays(1), 3);
            meta.setUserId(user.getId());
            when(metas.findByLembretesTrueAndDataAlvoGreaterThanEqual(HOJE)).thenReturn(List.of(meta));
            when(users.findById(user.getId())).thenReturn(Optional.of(user));

            Interview treino = new Interview();
            treino.setOrigem(OrigemEntrevista.TREINO);
            treino.setStatus(InterviewStatus.FINALIZADA);
            treino.setFinalizadoEm(dia(HOJE.minusDays(1)));
            Interview teste = new Interview();
            teste.setOrigem(OrigemEntrevista.CONVITE);
            teste.setStatus(InterviewStatus.FINALIZADA);
            teste.setFinalizadoEm(dia(HOJE.minusDays(1)));
            when(interviews.findByUserOrderByCriadoEmDesc(user)).thenReturn(List.of(treino, teste));
        }

        @Test
        void enviaEMarcaODia() {
            when(mailer.disponivel()).thenReturn(true);
            when(mailer.enviar(anyString(), anyString(), any())).thenReturn(true);

            LembreteService.Resultado r = service.enviarDoDia();

            assertThat(r).isEqualTo(new LembreteService.Resultado(1, 1));
            verify(mailer).enviar(org.mockito.ArgumentMatchers.eq("ana@x.com"), org.mockito.ArgumentMatchers.eq("Ana"),
                org.mockito.ArgumentMatchers.argThat(l -> l.tipo() == Lembrete.Tipo.VESPERA && l.feitos() == 1));
            assertThat(meta.getUltimoLembreteEm()).isEqualTo(HOJE);
            verify(metas).save(meta);
        }

        @Test
        void falhaNoEnvioNaoMarcaODia() {
            when(mailer.disponivel()).thenReturn(true);
            when(mailer.enviar(anyString(), anyString(), any())).thenReturn(false);

            assertThat(service.enviarDoDia().enviados()).isZero();
            assertThat(meta.getUltimoLembreteEm()).isNull();
        }

        @Test
        void semEmailConfiguradoNaoFazNada() {
            when(mailer.disponivel()).thenReturn(false);

            assertThat(service.enviarDoDia()).isEqualTo(new LembreteService.Resultado(0, 0));
            verify(metas, never()).findByLembretesTrueAndDataAlvoGreaterThanEqual(any());
        }
    }
}
