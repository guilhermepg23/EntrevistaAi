package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.ConfirmacaoEmailException;
import com.guilherme.entrevistaia.exception.EmailNaoConfirmadoException;
import com.guilherme.entrevistaia.mail.ConfirmacaoEmailMailer;
import com.guilherme.entrevistaia.repository.UserRepository;
import com.guilherme.entrevistaia.security.SecureTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailConfirmacaoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-03T15:00:00Z");
    private static final OffsetDateTime AGORA_ODT = OffsetDateTime.ofInstant(AGORA, ZoneOffset.UTC);

    @Mock private UserRepository userRepository;
    @Mock private ConfirmacaoEmailMailer mailer;

    private EmailConfirmacaoService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new EmailConfirmacaoService(userRepository, mailer, Clock.fixed(AGORA, ZoneOffset.UTC),
            "https://app.exemplo/", 48);
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("ana@x.com");
        user.setNome("Ana");
        lenient().when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    void exigir_barraQuemNaoConfirmou() {
        assertThatThrownBy(() -> EmailConfirmacaoService.exigir(user)).isInstanceOf(EmailNaoConfirmadoException.class);
        user.setEmailConfirmadoEm(AGORA_ODT);
        assertThatCode(() -> EmailConfirmacaoService.exigir(user)).doesNotThrowAnyException();
    }

    @Test
    void enviarLink_salvaSoOHashEMandaOLinkComOToken() {
        service.enviarLink(user);

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailer).enviar(eq("ana@x.com"), eq("Ana"), link.capture());
        assertThat(link.getValue()).startsWith("https://app.exemplo/confirmar-email?token=");
        String token = link.getValue().substring(link.getValue().indexOf("=") + 1);
        assertThat(user.getConfirmacaoTokenHash()).isEqualTo(SecureTokens.hash(token)).isNotEqualTo(token);
        assertThat(user.getConfirmacaoExpiraEm()).isEqualTo(AGORA_ODT.plusHours(48));
        assertThat(user.getConfirmacaoEnviadaEm()).isEqualTo(AGORA_ODT);
        verify(userRepository).save(user);
    }

    @Test
    void enviarLink_naoFazNadaSeJaConfirmou() {
        user.setEmailConfirmadoEm(AGORA_ODT);
        service.enviarLink(user);
        verify(mailer, never()).enviar(anyString(), anyString(), anyString());
    }

    @Test
    void reenviar_recusaAntesDeUmMinuto() {
        user.setConfirmacaoEnviadaEm(AGORA_ODT.minusSeconds(20));

        assertThatThrownBy(() -> service.reenviar(user))
            .isInstanceOf(ConfirmacaoEmailException.class)
            .hasMessageContaining("40 segundos");
        verify(mailer, never()).enviar(anyString(), anyString(), anyString());
    }

    @Test
    void reenviar_depoisDeUmMinutoTrocaOLink() {
        user.setConfirmacaoTokenHash("hash-antigo");
        user.setConfirmacaoEnviadaEm(AGORA_ODT.minusMinutes(2));

        service.reenviar(user);

        assertThat(user.getConfirmacaoTokenHash()).isNotEqualTo("hash-antigo");
        verify(mailer).enviar(eq("ana@x.com"), eq("Ana"), anyString());
    }

    @Test
    void confirmar_marcaAContaEApagaOLink() {
        user.setConfirmacaoTokenHash(SecureTokens.hash("tok"));
        user.setConfirmacaoExpiraEm(AGORA_ODT.plusHours(1));
        when(userRepository.findByConfirmacaoTokenHash(SecureTokens.hash("tok"))).thenReturn(Optional.of(user));

        service.confirmar("tok");

        assertThat(user.emailConfirmado()).isTrue();
        assertThat(user.getEmailConfirmadoEm()).isEqualTo(AGORA_ODT);
        assertThat(user.getConfirmacaoTokenHash()).isNull();
        verify(userRepository).save(user);
    }

    @Test
    void confirmar_recusaLinkVencidoOuDesconhecido() {
        user.setConfirmacaoTokenHash(SecureTokens.hash("tok"));
        user.setConfirmacaoExpiraEm(AGORA_ODT.minusSeconds(1));
        when(userRepository.findByConfirmacaoTokenHash(SecureTokens.hash("tok"))).thenReturn(Optional.of(user));
        when(userRepository.findByConfirmacaoTokenHash(SecureTokens.hash("outro"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmar("tok")).isInstanceOf(ConfirmacaoEmailException.class);
        assertThatThrownBy(() -> service.confirmar("outro")).isInstanceOf(ConfirmacaoEmailException.class);
        assertThatThrownBy(() -> service.confirmar(" ")).isInstanceOf(ConfirmacaoEmailException.class);
        assertThat(user.emailConfirmado()).isFalse();
        verify(userRepository, never()).save(any());
    }
}
