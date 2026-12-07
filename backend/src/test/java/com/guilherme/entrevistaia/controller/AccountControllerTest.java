package com.guilherme.entrevistaia.controller;

import com.guilherme.entrevistaia.entity.TipoConta;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.ImageRuleException;
import com.guilherme.entrevistaia.exception.InvalidCredentialsException;
import com.guilherme.entrevistaia.repository.UserRepository;
import com.guilherme.entrevistaia.security.JwtService;
import com.guilherme.entrevistaia.security.SecurityConfig;
import com.guilherme.entrevistaia.security.UserAuthorities;
import com.guilherme.entrevistaia.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
@Import(SecurityConfig.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private AccountService accountService;
    @MockBean private com.guilherme.entrevistaia.service.EmailConfirmacaoService emailConfirmacaoService;
    @MockBean private JwtService jwtService;
    @MockBean private UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("ana@teste.com");
        user.setNome("Ana");
        user.setCpf("52998224725");
        user.setCriadoEm(OffsetDateTime.parse("2026-01-05T10:00:00Z"));
    }

    private UsernamePasswordAuthenticationToken auth() {
        return new UsernamePasswordAuthenticationToken(user, null, UserAuthorities.of(user));
    }

    @Test
    void me_deveRetornar200ComDetalhesEOCpfMascarado() throws Exception {
        mockMvc.perform(get("/account").with(authentication(auth())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nome").value("Ana"))
            .andExpect(jsonPath("$.email").value("ana@teste.com"))
            .andExpect(jsonPath("$.cpfMascarado").value("529.***.***-25"))
            .andExpect(jsonPath("$.tipo").value("CANDIDATO"));
    }

    // Conta sem aceite registrado: o front mostra o aviso dos Termos.
    @Test
    void me_contaSemAceiteVemComTermosPendentes() throws Exception {
        mockMvc.perform(get("/account").with(authentication(auth())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.termosPendentes").value(true));
    }

    @Test
    void aceitarTermos_deveRetornar200ComTermosEmDia() throws Exception {
        User aceito = new User();
        aceito.setNome("Ana");
        aceito.setEmail("ana@teste.com");
        aceito.aceitarTermos(OffsetDateTime.now());
        when(accountService.aceitarTermos(any(User.class))).thenReturn(aceito);

        mockMvc.perform(post("/account/termos").with(authentication(auth())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.termosPendentes").value(false));
    }

    @Test
    void aceitarTermos_semAutenticacaoNaoPassa() throws Exception {
        mockMvc.perform(post("/account/termos"))
            .andExpect(status().is4xxClientError());

        verify(accountService, never()).aceitarTermos(any(User.class));
    }

    // /account é comum aos dois tipos de conta — o recrutador também tem
    // "Minha conta" (cai no anyRequest().authenticated(), sem regra de papel).
    @Test
    void me_recrutadorTambemAcessa() throws Exception {
        user.setTipo(TipoConta.RECRUTADOR);

        mockMvc.perform(get("/account").with(authentication(auth())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tipo").value("RECRUTADOR"));
    }

    @Test
    void me_semAutenticacaoDeveRetornar401Ou403() throws Exception {
        mockMvc.perform(get("/account"))
            .andExpect(status().is4xxClientError());
    }

    @Test
    void update_deveRetornar200ComNomeAtualizado() throws Exception {
        User atualizado = new User();
        atualizado.setNome("Ana Paula");
        atualizado.setEmail("ana@teste.com");
        atualizado.setCpf("52998224725");
        when(accountService.updateNome(eq(user), eq("Ana Paula"))).thenReturn(atualizado);

        mockMvc.perform(patch("/account")
                .with(authentication(auth()))
                .contentType("application/json")
                .content("""
                    {"nome": "Ana Paula"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nome").value("Ana Paula"));
    }

    @Test
    void update_deveRetornar400QuandoNomeEmBranco() throws Exception {
        mockMvc.perform(patch("/account")
                .with(authentication(auth()))
                .contentType("application/json")
                .content("""
                    {"nome": "  "}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void reenviarConfirmacao_responde204() throws Exception {
        mockMvc.perform(post("/account/confirm-email/resend").with(authentication(auth())))
            .andExpect(status().isNoContent());
        verify(emailConfirmacaoService).reenviar(user);
    }

    @Test
    void reenviarConfirmacao_cedoDemaisResponde429() throws Exception {
        doThrow(com.guilherme.entrevistaia.exception.ConfirmacaoEmailException.cedoDemais(30))
            .when(emailConfirmacaoService).reenviar(any());

        mockMvc.perform(post("/account/confirm-email/resend").with(authentication(auth())))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.errorCode").value("EMAIL_CONFIRM_TOO_SOON"));
    }

    @Test
    void changePassword_deveRetornar204QuandoOk() throws Exception {
        mockMvc.perform(post("/account/change-password")
                .with(authentication(auth()))
                .contentType("application/json")
                .content("""
                    {"senhaAtual": "atual123", "novaSenha": "novaSenha123"}
                    """))
            .andExpect(status().isNoContent());

        verify(accountService).changePassword(user, "atual123", "novaSenha123");
    }

    @Test
    void changePassword_deveRetornar401QuandoSenhaAtualErrada() throws Exception {
        doThrow(new InvalidCredentialsException())
            .when(accountService).changePassword(any(), eq("errada"), eq("novaSenha123"));

        mockMvc.perform(post("/account/change-password")
                .with(authentication(auth()))
                .contentType("application/json")
                .content("""
                    {"senhaAtual": "errada", "novaSenha": "novaSenha123"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("AUTH_INVALID_CREDENTIALS"));
    }

    @Test
    void changePassword_deveRetornar400QuandoNovaSenhaMuitoCurta() throws Exception {
        mockMvc.perform(post("/account/change-password")
                .with(authentication(auth()))
                .contentType("application/json")
                .content("""
                    {"senhaAtual": "atual123", "novaSenha": "123"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void delete_deveRetornar204EChamarOService() throws Exception {
        mockMvc.perform(delete("/account").with(authentication(auth())))
            .andExpect(status().isNoContent());

        verify(accountService).deleteAccount(user);
    }

    @Test
    void delete_semAutenticacaoDeveRetornar401Ou403() throws Exception {
        mockMvc.perform(delete("/account"))
            .andExpect(status().is4xxClientError());
    }

    @Test
    void putFoto_enviaOsBytesEDevolveOFotoId() throws Exception {
        user.setTipo(TipoConta.RECRUTADOR);
        UUID fotoId = UUID.randomUUID();
        User atualizado = new User();
        atualizado.setNome("Ana");
        atualizado.setEmail("ana@teste.com");
        atualizado.setTipo(TipoConta.RECRUTADOR);
        atualizado.setFotoId(fotoId);
        byte[] bytes = {1, 2, 3};
        when(accountService.trocarFoto(any(), eq(bytes))).thenReturn(atualizado);

        mockMvc.perform(multipart(HttpMethod.PUT, "/account/foto")
                .file(new MockMultipartFile("arquivo", "foto.webp", "image/webp", bytes))
                .with(authentication(auth())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fotoId").value(fotoId.toString()));
    }

    @Test
    void putFoto_candidatoRecebe403() throws Exception {
        when(accountService.trocarFoto(any(), any())).thenThrow(ImageRuleException.fotoSoRecrutador());

        mockMvc.perform(multipart(HttpMethod.PUT, "/account/foto")
                .file(new MockMultipartFile("arquivo", "foto.webp", "image/webp", new byte[] {1}))
                .with(authentication(auth())))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("ACCOUNT_PHOTO_RECRUITER_ONLY"));
    }

    @Test
    void deleteFoto_devolveAContaSemFoto() throws Exception {
        user.setTipo(TipoConta.RECRUTADOR);
        when(accountService.removerFoto(any())).thenReturn(user);

        mockMvc.perform(delete("/account/foto").with(authentication(auth())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fotoId").doesNotExist());
    }
}
