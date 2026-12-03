package com.guilherme.entrevistaia.controller;

import com.guilherme.entrevistaia.dto.MetaTreinoRequest;
import com.guilherme.entrevistaia.entity.MetaTreino;
import com.guilherme.entrevistaia.entity.TipoConta;
import com.guilherme.entrevistaia.entity.User;
import com.guilherme.entrevistaia.exception.MetaRuleException;
import com.guilherme.entrevistaia.repository.UserRepository;
import com.guilherme.entrevistaia.security.JwtService;
import com.guilherme.entrevistaia.security.SecurityConfig;
import com.guilherme.entrevistaia.security.UserAuthorities;
import com.guilherme.entrevistaia.service.MetaTreinoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MetaTreinoController.class)
@Import(SecurityConfig.class)
class MetaTreinoControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private MetaTreinoService service;
    @MockBean private JwtService jwtService;
    @MockBean private UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("teste@teste.com");
    }

    private UsernamePasswordAuthenticationToken auth(User u) {
        return new UsernamePasswordAuthenticationToken(u, null, UserAuthorities.of(u));
    }

    private MetaTreino meta() {
        MetaTreino m = new MetaTreino();
        m.setUserId(user.getId());
        m.setTitulo("Entrevista na Acme");
        m.setDataAlvo(LocalDate.of(2026, 12, 12));
        m.setTreinosAlvo(5);
        m.setCriadoEm(OffsetDateTime.parse("2026-12-02T10:00:00Z"));
        return m;
    }

    @Test
    void semMeta_devolve204() throws Exception {
        when(service.atual(user)).thenReturn(Optional.empty());

        mockMvc.perform(get("/interviews/meta").with(authentication(auth(user))))
            .andExpect(status().isNoContent());
    }

    @Test
    void devolveAMeta() throws Exception {
        when(service.atual(user)).thenReturn(Optional.of(meta()));

        mockMvc.perform(get("/interviews/meta").with(authentication(auth(user))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.titulo").value("Entrevista na Acme"))
            .andExpect(jsonPath("$.dataAlvo").value("2026-12-12"))
            .andExpect(jsonPath("$.treinosAlvo").value(5));
    }

    @Test
    void salvaAMeta() throws Exception {
        when(service.salvar(eq(user), any(MetaTreinoRequest.class))).thenReturn(meta());

        mockMvc.perform(put("/interviews/meta").with(authentication(auth(user)))
                .contentType("application/json")
                .content("""
                    {"titulo": "Entrevista na Acme", "dataAlvo": "2026-12-12", "treinosAlvo": 5}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.titulo").value("Entrevista na Acme"));
    }

    @Test
    void treinosAlvoForaDoLimite_vira400() throws Exception {
        mockMvc.perform(put("/interviews/meta").with(authentication(auth(user)))
                .contentType("application/json")
                .content("""
                    {"titulo": "Acme", "dataAlvo": "2026-12-12", "treinosAlvo": 0}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void dataPassada_vira400() throws Exception {
        when(service.salvar(eq(user), any(MetaTreinoRequest.class)))
            .thenThrow(new MetaRuleException("dataAlvo: escolha hoje ou uma data futura"));

        mockMvc.perform(put("/interviews/meta").with(authentication(auth(user)))
                .contentType("application/json")
                .content("""
                    {"titulo": "Acme", "dataAlvo": "2020-01-01", "treinosAlvo": 3}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void removeAMeta() throws Exception {
        mockMvc.perform(delete("/interviews/meta").with(authentication(auth(user))))
            .andExpect(status().isNoContent());
        verify(service).remover(user);
    }

    @Test
    void recrutadorNaoAcessa() throws Exception {
        user.setTipo(TipoConta.RECRUTADOR);

        mockMvc.perform(get("/interviews/meta").with(authentication(auth(user))))
            .andExpect(status().isForbidden());
    }
}
