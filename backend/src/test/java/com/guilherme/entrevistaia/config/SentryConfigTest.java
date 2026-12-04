package com.guilherme.entrevistaia.config;

import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.protocol.Request;
import io.sentry.protocol.User;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// O que vai para o Sentry não pode levar links que funcionem (convites) nem
// dados pessoais.
class SentryConfigTest {

    @Test
    void urlPerdeQueryStringETokensMasMantemUuids() {
        assertThat(SentryConfig.limparUrl(
            "https://api.x.com/auth/team-invites/AbCdEfGhIjKlMnOpQrStUvWxYz012345_-/accept"))
            .isEqualTo("https://api.x.com/auth/team-invites/[token]/accept");
        assertThat(SentryConfig.limparUrl(
            "https://api.x.com/assessment-invites/3f2a1c9e-1b2c-4d5e-8f90-123456789abc/accept?token=segredo"))
            .isEqualTo("https://api.x.com/assessment-invites/3f2a1c9e-1b2c-4d5e-8f90-123456789abc/accept");
        assertThat(SentryConfig.limparUrl("/interviews/transcribe")).isEqualTo("/interviews/transcribe");
        assertThat(SentryConfig.limparUrl("https://api.x.com")).isEqualTo("https://api.x.com");
        assertThat(SentryConfig.limparUrl(null)).isNull();
    }

    @Test
    void eventoSaiSemQueryCookiesCorpoNemUsuario() {
        Request request = new Request();
        request.setUrl("https://api.x.com/auth/assessment-invites/AbCdEfGhIjKlMnOpQrStUvWxYz012345");
        request.setQueryString("token=segredo");
        request.setCookies("JSESSIONID=1");
        request.setData(Map.of("senha", "123"));
        SentryEvent event = new SentryEvent();
        event.setRequest(request);
        User user = new User();
        user.setEmail("ana@x.com");
        event.setUser(user);

        SentryEvent limpo = new SentryConfig().sentryLimpaDados().execute(event, new Hint());

        assertThat(limpo.getRequest().getUrl()).isEqualTo("https://api.x.com/auth/assessment-invites/[token]");
        assertThat(limpo.getRequest().getQueryString()).isNull();
        assertThat(limpo.getRequest().getCookies()).isNull();
        assertThat(limpo.getRequest().getData()).isNull();
        assertThat(limpo.getUser()).isNull();
    }
}
