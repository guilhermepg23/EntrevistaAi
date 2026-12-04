package com.guilherme.entrevistaia.config;

import io.sentry.SentryOptions;
import io.sentry.protocol.Request;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.regex.Pattern;

// Limpa cada evento antes de ir para o Sentry (v1.4, item 5). Os links da app
// carregam segredos na URL: convite de teste e de equipe no caminho
// (/auth/team-invites/{token}) e o token do convite na query string
// (/assessment-invites/{id}/accept?token=...). Quem tivesse acesso ao painel
// do Sentry poderia usar esses links, então eles saem mascarados. Corpo da
// requisição e cookies já ficam de fora com send-default-pii: false; aqui
// a limpeza é garantida de novo, caso a configuração mude.
@Configuration
public class SentryConfig {

    private static final Pattern UUID = Pattern.compile(
        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    // Tokens da app (SecureTokens) são base64url longos; ids são UUIDs e ficam,
    // porque ajudam a achar o registro do erro.
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{20,}");

    @Bean
    public SentryOptions.BeforeSendCallback sentryLimpaDados() {
        return (event, hint) -> {
            Request request = event.getRequest();
            if (request != null) {
                request.setUrl(limparUrl(request.getUrl()));
                request.setQueryString(null);
                request.setCookies(null);
                request.setData(null);
            }
            event.setUser(null);
            return event;
        };
    }

    // Tira a query string e troca por "[token]" todo trecho do caminho que
    // parece um token.
    static String limparUrl(String url) {
        if (url == null) return null;
        int q = url.indexOf('?');
        String semQuery = q >= 0 ? url.substring(0, q) : url;
        int inicioCaminho = semQuery.indexOf("://");
        int barra = inicioCaminho >= 0 ? semQuery.indexOf('/', inicioCaminho + 3) : 0;
        if (barra < 0) return semQuery;
        String base = semQuery.substring(0, barra);
        String[] partes = semQuery.substring(barra).split("/", -1);
        for (int i = 0; i < partes.length; i++) {
            String p = partes[i];
            if (!UUID.matcher(p).matches() && TOKEN.matcher(p).matches()) partes[i] = "[token]";
        }
        return base + String.join("/", partes);
    }
}
