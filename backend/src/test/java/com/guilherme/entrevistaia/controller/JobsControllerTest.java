package com.guilherme.entrevistaia.controller;

import com.guilherme.entrevistaia.repository.UserRepository;
import com.guilherme.entrevistaia.security.JwtService;
import com.guilherme.entrevistaia.security.SecurityConfig;
import com.guilherme.entrevistaia.service.LembreteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JobsController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.jobs-token=segredo-de-teste")
class JobsControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private LembreteService lembreteService;
    @MockBean private JwtService jwtService;
    @MockBean private UserRepository userRepository;

    @Test
    void comOTokenCerto_enviaOsLembretes() throws Exception {
        when(lembreteService.enviarDoDia()).thenReturn(new LembreteService.Resultado(4, 2));

        mockMvc.perform(post("/jobs/lembretes").header("X-Job-Token", "segredo-de-teste"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.avaliados").value(4))
            .andExpect(jsonPath("$.enviados").value(2));
    }

    @Test
    void semTokenOuComTokenErrado_403() throws Exception {
        mockMvc.perform(post("/jobs/lembretes")).andExpect(status().isForbidden());
        mockMvc.perform(post("/jobs/lembretes").header("X-Job-Token", "outro")).andExpect(status().isForbidden());
        verify(lembreteService, never()).enviarDoDia();
    }
}
