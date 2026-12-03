package com.guilherme.entrevistaia.controller;

import com.guilherme.entrevistaia.service.LembreteService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

// Tarefas agendadas, chamadas de fora pelo GitHub Actions (.github/workflows/
// lembretes.yml), porque o Render grátis dorme e um @Scheduled não rodaria.
// Sem usuário logado: a chamada se autentica com o cabeçalho X-Job-Token, que
// precisa bater com JOBS_TOKEN. Sem JOBS_TOKEN configurado, nada roda.
@RestController
@RequestMapping("/jobs")
public class JobsController {

    private static final Logger log = LoggerFactory.getLogger(JobsController.class);

    private final LembreteService lembreteService;
    private final byte[] token;

    public JobsController(LembreteService lembreteService, @Value("${app.jobs-token:}") String token) {
        this.lembreteService = lembreteService;
        this.token = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
    }

    // POST /jobs/lembretes: envia os lembretes do dia da meta e da sequência.
    @PostMapping("/lembretes")
    public ResponseEntity<LembreteService.Resultado> lembretes(
            @RequestHeader(value = "X-Job-Token", required = false) String recebido) {
        if (!autorizado(recebido)) {
            log.warn("[JOB_NAO_AUTORIZADO] job=lembretes");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(lembreteService.enviarDoDia());
    }

    private boolean autorizado(String recebido) {
        if (token.length == 0 || recebido == null) return false;
        return MessageDigest.isEqual(token, recebido.getBytes(StandardCharsets.UTF_8));
    }
}
