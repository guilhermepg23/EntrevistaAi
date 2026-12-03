package com.guilherme.entrevistaia.controller;

import com.guilherme.entrevistaia.dto.MetaTreinoRequest;
import com.guilherme.entrevistaia.dto.MetaTreinoResponse;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.service.MetaTreinoService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

// Meta de treinos do candidato (v1.4, item 8). Como /interviews/pontos-fracos:
// o caminho literal ganha do /interviews/{id}, e só CANDIDATO acessa.
@RestController
@RequestMapping("/interviews/meta")
public class MetaTreinoController {

    private final MetaTreinoService service;

    public MetaTreinoController(MetaTreinoService service) {
        this.service = service;
    }

    // GET /interviews/meta: a meta atual, ou 204 se o candidato não tem.
    @GetMapping
    public ResponseEntity<MetaTreinoResponse> atual(@AuthenticationPrincipal User user) {
        return service.atual(user)
            .map(meta -> ResponseEntity.ok(MetaTreinoResponse.from(meta)))
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    // PUT /interviews/meta: cria ou edita a meta (edita sem zerar o progresso).
    @PutMapping
    public ResponseEntity<MetaTreinoResponse> salvar(@RequestBody @Valid MetaTreinoRequest request,
                                                     @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(MetaTreinoResponse.from(service.salvar(user, request)));
    }

    // DELETE /interviews/meta: remove a meta (204 mesmo se não havia).
    @DeleteMapping
    public ResponseEntity<Void> remover(@AuthenticationPrincipal User user) {
        service.remover(user);
        return ResponseEntity.noContent().build();
    }
}
