package com.guilherme.entrevistaia.controller;

import com.guilherme.entrevistaia.dto.AccountResponse;
import com.guilherme.entrevistaia.dto.ChangePasswordRequest;
import com.guilherme.entrevistaia.dto.UpdateAccountRequest;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.service.AccountService;
import com.guilherme.entrevistaia.service.EmailConfirmacaoService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

// Tela "Minha conta" do usuário logado. Todas as rotas exigem token (cai no
// anyRequest().authenticated() do SecurityConfig, sem regra própria lá).
// Casca fina: valida, delega pro AccountService, converte pra DTO.
@RestController
@RequestMapping("/account")
public class AccountController {

    private final AccountService accountService;
    private final EmailConfirmacaoService emailConfirmacaoService;

    public AccountController(AccountService accountService, EmailConfirmacaoService emailConfirmacaoService) {
        this.accountService = accountService;
        this.emailConfirmacaoService = emailConfirmacaoService;
    }

    // POST /account/confirm-email/resend — manda de novo o link de confirmação
    // (o anterior deixa de valer). Já confirmado: 204 sem enviar nada. Pedido
    // menos de 60 s depois do último envio: 429 EMAIL_CONFIRM_TOO_SOON.
    @PostMapping("/confirm-email/resend")
    public ResponseEntity<Void> resendConfirmation(@AuthenticationPrincipal User user) {
        emailConfirmacaoService.reenviar(user);
        return ResponseEntity.noContent().build();
    }

    // GET /account — detalhes da conta (nome, email, CPF mascarado, membro desde).
    @GetMapping
    public ResponseEntity<AccountResponse> me(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(AccountResponse.from(user));
    }

    // POST /account/termos — aceite dos Termos de uso e da Política de
    // privacidade por quem já tinha conta (o aviso aparece ao entrar).
    @PostMapping("/termos")
    public ResponseEntity<AccountResponse> acceptTerms(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(AccountResponse.from(accountService.aceitarTermos(user)));
    }

    // PATCH /account — edita o nome de exibição. Devolve os detalhes já
    // atualizados pro front atualizar o header/sessão.
    @PatchMapping
    public ResponseEntity<AccountResponse> update(@RequestBody @Valid UpdateAccountRequest request,
                                                   @AuthenticationPrincipal User user) {
        User atualizado = accountService.updateNome(user, request.nome());
        return ResponseEntity.ok(AccountResponse.from(atualizado));
    }

    // PUT /account/foto (multipart, campo "arquivo") — recrutador troca a
    // própria foto. PNG, JPEG ou WebP, até 300 KB (o front já reduz antes).
    @PutMapping(value = "/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AccountResponse> updateFoto(@RequestParam("arquivo") MultipartFile arquivo,
                                                      @AuthenticationPrincipal User user) throws IOException {
        return ResponseEntity.ok(AccountResponse.from(accountService.trocarFoto(user, arquivo.getBytes())));
    }

    @DeleteMapping("/foto")
    public ResponseEntity<AccountResponse> removeFoto(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(AccountResponse.from(accountService.removerFoto(user)));
    }

    // POST /account/change-password — troca de senha estando logado (senha
    // atual + nova). Senha atual errada -> 401 (AUTH_INVALID_CREDENTIALS).
    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@RequestBody @Valid ChangePasswordRequest request,
                                                @AuthenticationPrincipal User user) {
        accountService.changePassword(user, request.senhaAtual(), request.novaSenha());
        return ResponseEntity.noContent().build();
    }

    // DELETE /account — exclui a conta e tudo que depende dela (entrevistas,
    // análises de currículo, tokens de recuperação). Irreversível — o front
    // confirma antes de chamar.
    @DeleteMapping
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user) {
        accountService.deleteAccount(user);
        return ResponseEntity.noContent().build();
    }
}
