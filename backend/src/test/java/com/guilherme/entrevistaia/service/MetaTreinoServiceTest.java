package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.dto.MetaTreinoRequest;
import com.guilherme.entrevistaia.entity.MetaTreino;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.MetaRuleException;
import com.guilherme.entrevistaia.repository.MetaTreinoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MetaTreinoServiceTest {

    // 2026-12-03 01:00 UTC = 2026-12-02 22:00 em Brasília: "hoje" é dia 2.
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);
    private MetaTreinoRepository repository;
    private MetaTreinoService service;
    private User user;

    @BeforeEach
    void setUp() {
        repository = mock(MetaTreinoRepository.class);
        when(repository.save(any(MetaTreino.class))).thenAnswer(i -> i.getArgument(0));
        service = new MetaTreinoService(repository, clock);
        user = new User();
        user.setId(UUID.randomUUID());
    }

    @Test
    void criaAMetaComCriadoEmAgora() {
        when(repository.findById(user.getId())).thenReturn(Optional.empty());

        MetaTreino meta = service.salvar(user, new MetaTreinoRequest("  Entrevista na Acme ", LocalDate.of(2026, 12, 12), 5, null));

        assertThat(meta.getTitulo()).isEqualTo("Entrevista na Acme");
        assertThat(meta.getTreinosAlvo()).isEqualTo(5);
        assertThat(meta.getCriadoEm()).isEqualTo(OffsetDateTime.now(clock));
    }

    @Test
    void hojeEmBrasiliaEhAceito_mesmoComOServidorJaNoDiaSeguinte() {
        when(repository.findById(user.getId())).thenReturn(Optional.empty());

        MetaTreino meta = service.salvar(user, new MetaTreinoRequest("Acme", LocalDate.of(2026, 12, 2), 1, null));

        assertThat(meta.getDataAlvo()).isEqualTo(LocalDate.of(2026, 12, 2));
    }

    @Test
    void editarMantemCriadoEm_paraNaoZerarOProgresso() {
        MetaTreino existente = new MetaTreino();
        existente.setUserId(user.getId());
        existente.setCriadoEm(OffsetDateTime.parse("2026-11-20T10:00:00Z"));
        when(repository.findById(user.getId())).thenReturn(Optional.of(existente));

        MetaTreino meta = service.salvar(user, new MetaTreinoRequest("Acme", LocalDate.of(2026, 12, 20), 8, null));

        assertThat(meta.getCriadoEm()).isEqualTo(OffsetDateTime.parse("2026-11-20T10:00:00Z"));
        assertThat(meta.getTreinosAlvo()).isEqualTo(8);
    }

    @Test
    void recusaDataPassadaOuAlemDeUmAno() {
        assertThatThrownBy(() -> service.salvar(user, new MetaTreinoRequest("Acme", LocalDate.of(2026, 12, 1), 3, null)))
            .isInstanceOf(MetaRuleException.class);
        assertThatThrownBy(() -> service.salvar(user, new MetaTreinoRequest("Acme", LocalDate.of(2027, 12, 3), 3, null)))
            .isInstanceOf(MetaRuleException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void removerSemMetaNaoFazNada() {
        when(repository.existsById(user.getId())).thenReturn(false);
        service.remover(user);
        verify(repository, never()).deleteById(any());
    }
}
