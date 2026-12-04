package com.guilherme.entrevistaia.service;

import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.ConfirmacaoEmailException;
import com.guilherme.entrevistaia.exception.EmailNaoConfirmadoException;
import com.guilherme.entrevistaia.mail.ConfirmacaoEmailMailer;
import com.guilherme.entrevistaia.repository.UserRepository;
import com.guilherme.entrevistaia.security.SecureTokens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

// Confirmação de email do cadastro (v1.4, item 3).
//
// A conta entra sem confirmar, mas as ações que gastam IA ou falam com outras
// pessoas (começar treino, revisar currículo, criar teste, convidar) chamam
// exigir() antes. O link segue o desenho da recuperação de senha: token
// aleatório no email, só o hash no banco, validade limitada, e um link por
// conta (pedir outro substitui o anterior).
//
// Contas que já provaram o email por outro caminho nascem confirmadas: quem
// aceita convite de equipe ou se cadastra pelo link de um teste de empresa
// (o token do convite chegou naquele email).
@Service
public class EmailConfirmacaoService {

    private static final Logger log = LoggerFactory.getLogger(EmailConfirmacaoService.class);

    // Intervalo mínimo entre dois envios para a mesma conta ("Reenviar email").
    static final Duration INTERVALO_REENVIO = Duration.ofSeconds(60);

    private final UserRepository userRepository;
    private final ConfirmacaoEmailMailer mailer;
    private final Clock clock;
    private final String frontendBaseUrl;
    private final long ttlHoras;

    public EmailConfirmacaoService(UserRepository userRepository, ConfirmacaoEmailMailer mailer, Clock clock,
                                   @Value("${app.frontend-base-url}") String frontendBaseUrl,
                                   @Value("${app.email-confirmation.ttl-hours:48}") long ttlHoras) {
        this.userRepository = userRepository;
        this.mailer = mailer;
        this.clock = clock;
        this.frontendBaseUrl = frontendBaseUrl;
        this.ttlHoras = ttlHoras;
    }

    // Barra a ação se a conta ainda não confirmou o email (403 EMAIL_NOT_CONFIRMED).
    public static void exigir(User user) {
        if (!user.emailConfirmado()) {
            throw new EmailNaoConfirmadoException();
        }
    }

    // Gera um link novo (o anterior deixa de valer), salva e envia. Chamado no
    // cadastro, depois de a conta ser salva. Falha no envio só fica no log: a
    // pessoa pede outro em "Reenviar email".
    @Transactional
    public void enviarLink(User user) {
        if (user.emailConfirmado()) return;
        OffsetDateTime agora = OffsetDateTime.now(clock);
        String rawToken = SecureTokens.gerar();
        user.setConfirmacaoTokenHash(SecureTokens.hash(rawToken));
        user.setConfirmacaoExpiraEm(agora.plusHours(ttlHoras));
        user.setConfirmacaoEnviadaEm(agora);
        userRepository.save(user);

        String link = frontendBaseUrl.replaceAll("/+$", "") + "/confirmar-email?token=" + rawToken;
        log.info("[EMAIL_CONFIRMATION_SENT] userId={} expiraEm={}", user.getId(), user.getConfirmacaoExpiraEm());
        mailer.enviar(user.getEmail(), user.getNome(), link);
    }

    // POST /account/confirm-email/resend. Já confirmado: não faz nada. Pedido
    // antes de INTERVALO_REENVIO: 429, para o botão não virar disparador de email.
    @Transactional
    public void reenviar(User principal) {
        User user = userRepository.findById(principal.getId()).orElse(principal);
        if (user.emailConfirmado()) return;
        OffsetDateTime enviadaEm = user.getConfirmacaoEnviadaEm();
        if (enviadaEm != null) {
            Duration desde = Duration.between(enviadaEm, OffsetDateTime.now(clock));
            if (desde.compareTo(INTERVALO_REENVIO) < 0) {
                throw ConfirmacaoEmailException.cedoDemais(Math.max(1, INTERVALO_REENVIO.minus(desde).toSeconds()));
            }
        }
        enviarLink(user);
    }

    // POST /auth/confirm-email (público: o link pode ser aberto em outro
    // aparelho, sem login). Link desconhecido ou vencido -> 400. Abrir de novo
    // um link já usado também cai em 400, porque o hash é apagado ao confirmar.
    @Transactional
    public User confirmar(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) throw ConfirmacaoEmailException.linkInvalido();
        User user = userRepository.findByConfirmacaoTokenHash(SecureTokens.hash(rawToken))
            .orElseThrow(ConfirmacaoEmailException::linkInvalido);
        OffsetDateTime agora = OffsetDateTime.now(clock);
        if (user.getConfirmacaoExpiraEm() == null || !user.getConfirmacaoExpiraEm().isAfter(agora)) {
            log.info("[EMAIL_CONFIRMATION_EXPIRED] userId={}", user.getId());
            throw ConfirmacaoEmailException.linkInvalido();
        }
        marcarConfirmado(user);
        userRepository.save(user);
        log.info("[EMAIL_CONFIRMED] userId={}", user.getId());
        return user;
    }

    // Marca como confirmado e apaga o link pendente. Não salva: quem chama já
    // está salvando o usuário (cadastro, aceite de convite).
    public void marcarConfirmado(User user) {
        if (!user.emailConfirmado()) {
            user.setEmailConfirmadoEm(OffsetDateTime.now(clock));
        }
        user.setConfirmacaoTokenHash(null);
        user.setConfirmacaoExpiraEm(null);
    }
}
