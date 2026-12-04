package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.entity.Interview;
import com.guilherme.entrevistaia.entity.InterviewStatus;
import com.guilherme.entrevistaia.entity.MetaTreino;
import com.guilherme.entrevistaia.entity.TipoConta;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.mail.LembreteMailer;
import com.guilherme.entrevistaia.repository.InterviewRepository;
import com.guilherme.entrevistaia.repository.MetaTreinoRepository;
import com.guilherme.entrevistaia.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Lembretes por email da meta e da sequência (v1.4, item 8). Roda uma vez por
// dia, chamado pelo GitHub Actions em POST /jobs/lembretes (o Render grátis
// dorme, então um @Scheduled aqui dentro não seria confiável).
//
// Só candidatos com meta ainda não vencida e lembretes ligados. No máximo um
// email por dia, nesta prioridade: véspera da data, sequência prestes a
// quebrar, ritmo atrasado (este no máximo a cada 3 dias). Os dias são os de
// Brasília, e só contam treinos concluídos (testes de empresa, não).
@Service
public class LembreteService {

    private static final Logger log = LoggerFactory.getLogger(LembreteService.class);
    static final int INTERVALO_RITMO_DIAS = 3;

    private final MetaTreinoRepository metaRepository;
    private final UserRepository userRepository;
    private final InterviewRepository interviewRepository;
    private final LembreteMailer mailer;
    private final Clock clock;

    public LembreteService(MetaTreinoRepository metaRepository, UserRepository userRepository,
                           InterviewRepository interviewRepository, LembreteMailer mailer, Clock clock) {
        this.metaRepository = metaRepository;
        this.userRepository = userRepository;
        this.interviewRepository = interviewRepository;
        this.mailer = mailer;
        this.clock = clock;
    }

    public record Resultado(int avaliados, int enviados) {}

    @Transactional
    public Resultado enviarDoDia() {
        LocalDate hoje = LocalDate.now(clock.withZone(MetaTreinoService.FUSO));
        if (!mailer.disponivel()) {
            log.warn("[LEMBRETES_SEM_EMAIL] Nenhum canal de email configurado (BREVO_API_KEY); nada enviado.");
            return new Resultado(0, 0);
        }
        List<MetaTreino> metas = metaRepository.findByLembretesTrueAndDataAlvoGreaterThanEqual(hoje);
        int enviados = 0;
        for (MetaTreino meta : metas) {
            Optional<User> user = userRepository.findById(meta.getUserId());
            // Só para email confirmado: lembrete para email de outra pessoa seria spam.
            if (user.isEmpty() || user.get().getTipo() != TipoConta.CANDIDATO || !user.get().emailConfirmado()) continue;
            Optional<Lembrete> lembrete = decidir(meta, diasDeTreino(user.get()), hoje);
            if (lembrete.isEmpty()) continue;
            if (mailer.enviar(user.get().getEmail(), user.get().getNome(), lembrete.get())) {
                meta.setUltimoLembreteEm(hoje);
                if (lembrete.get().tipo() == Lembrete.Tipo.RITMO) meta.setUltimoLembreteRitmoEm(hoje);
                metaRepository.save(meta);
                enviados++;
                log.info("[LEMBRETE_ENVIADO] userId={} tipo={}", meta.getUserId(), lembrete.get().tipo());
            }
        }
        log.info("[LEMBRETES_DO_DIA] dia={} avaliados={} enviados={}", hoje, metas.size(), enviados);
        return new Resultado(metas.size(), enviados);
    }

    // Os treinos concluídos do candidato, como instantes de conclusão.
    private List<java.time.OffsetDateTime> diasDeTreino(User user) {
        return interviewRepository.findByUserOrderByCriadoEmDesc(user).stream()
            .filter(i -> !i.deConvite() && i.getStatus() == InterviewStatus.FINALIZADA && i.getFinalizadoEm() != null)
            .map(Interview::getFinalizadoEm)
            .toList();
    }

    // A regra, sem banco nem email, para testar direto.
    static Optional<Lembrete> decidir(MetaTreino meta, List<java.time.OffsetDateTime> concluidos, LocalDate hoje) {
        if (hoje.equals(meta.getUltimoLembreteEm())) return Optional.empty();
        long diasRestantes = ChronoUnit.DAYS.between(hoje, meta.getDataAlvo());
        if (diasRestantes < 0) return Optional.empty();

        int feitos = (int) concluidos.stream().filter(c -> !c.isBefore(meta.getCriadoEm())).count();
        int restantes = (int) diasRestantes;

        if (diasRestantes == 1) {
            return Optional.of(new Lembrete(Lembrete.Tipo.VESPERA, meta, feitos, restantes, 0));
        }

        Set<LocalDate> dias = concluidos.stream()
            .map(c -> c.atZoneSameInstant(MetaTreinoService.FUSO).toLocalDate())
            .collect(Collectors.toSet());
        if (!dias.contains(hoje)) {
            int sequencia = 0;
            for (LocalDate d = hoje.minusDays(1); dias.contains(d); d = d.minusDays(1)) sequencia++;
            if (sequencia >= 2) {
                return Optional.of(new Lembrete(Lembrete.Tipo.SEQUENCIA, meta, feitos, restantes, sequencia));
            }
        }

        LocalDate inicio = meta.getCriadoEm().atZoneSameInstant(MetaTreinoService.FUSO).toLocalDate();
        long total = ChronoUnit.DAYS.between(inicio, meta.getDataAlvo());
        long decorridos = ChronoUnit.DAYS.between(inicio, hoje);
        boolean ritmoRecente = meta.getUltimoLembreteRitmoEm() != null
            && ChronoUnit.DAYS.between(meta.getUltimoLembreteRitmoEm(), hoje) < INTERVALO_RITMO_DIAS;
        if (feitos < meta.getTreinosAlvo() && total > 0 && decorridos >= 2 && !ritmoRecente) {
            long esperado = meta.getTreinosAlvo() * decorridos / total;
            if (feitos < esperado) {
                return Optional.of(new Lembrete(Lembrete.Tipo.RITMO, meta, feitos, restantes, 0));
            }
        }
        return Optional.empty();
    }
}
