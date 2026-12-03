package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.dto.MetaTreinoRequest;
import com.guilherme.entrevistaia.entity.MetaTreino;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.MetaRuleException;
import com.guilherme.entrevistaia.repository.MetaTreinoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;

// Meta de treinos do candidato (v1.4, item 8). Uma por candidato: salvar de
// novo edita a mesma meta e mantém criadoEm, para o progresso não zerar. Para
// recomeçar a contagem, o candidato remove a meta e cria outra.
@Service
public class MetaTreinoService {

    private static final Logger log = LoggerFactory.getLogger(MetaTreinoService.class);
    // "Hoje" é o de quem usa o app, não o do servidor (o Render roda em UTC).
    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final MetaTreinoRepository repository;
    private final Clock clock;

    public MetaTreinoService(MetaTreinoRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<MetaTreino> atual(User user) {
        return repository.findById(user.getId());
    }

    @Transactional
    public MetaTreino salvar(User user, MetaTreinoRequest request) {
        LocalDate hoje = LocalDate.now(clock.withZone(FUSO));
        if (request.dataAlvo().isBefore(hoje)) {
            throw new MetaRuleException("dataAlvo: escolha hoje ou uma data futura");
        }
        if (request.dataAlvo().isAfter(hoje.plusYears(1))) {
            throw new MetaRuleException("dataAlvo: no máximo 1 ano a partir de hoje");
        }
        MetaTreino meta = repository.findById(user.getId()).orElseGet(() -> {
            MetaTreino nova = new MetaTreino();
            nova.setUserId(user.getId());
            nova.setCriadoEm(OffsetDateTime.now(clock));
            return nova;
        });
        meta.setTitulo(request.titulo().trim());
        meta.setDataAlvo(request.dataAlvo());
        meta.setTreinosAlvo(request.treinosAlvo());
        meta.setLembretes(request.lembretesLigados());
        log.info("[META_SALVA] userId={} dataAlvo={} treinosAlvo={}", user.getId(), meta.getDataAlvo(), meta.getTreinosAlvo());
        return repository.save(meta);
    }

    @Transactional
    public void remover(User user) {
        if (repository.existsById(user.getId())) {
            repository.deleteById(user.getId());
            log.info("[META_REMOVIDA] userId={}", user.getId());
        }
    }
}
