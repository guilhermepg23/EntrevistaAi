package com.guilherme.entrevistaia.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// Meta de treinos do candidato (v1.4, item 8): um objetivo com data e quantos
// treinos fazer até lá. Uma por candidato. O progresso é calculado no front, com
// os treinos concluídos depois de criadoEm; editar a meta não zera o progresso.
@Entity
@Table(name = "metas_treino")
public class MetaTreino {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false, length = 120)
    private String titulo;

    @Column(nullable = false)
    private LocalDate dataAlvo;

    @Column(nullable = false)
    private Integer treinosAlvo;

    @Column(nullable = false)
    private OffsetDateTime criadoEm;

    // Lembretes por email (ver LembreteService). Ligados por padrão.
    @Column(nullable = false)
    private boolean lembretes = true;

    // Dia (Brasília) do último lembrete enviado: no máximo um por dia.
    private LocalDate ultimoLembreteEm;

    // Dia do último lembrete de ritmo atrasado: no máximo a cada 3 dias.
    private LocalDate ultimoLembreteRitmoEm;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public LocalDate getDataAlvo() { return dataAlvo; }
    public void setDataAlvo(LocalDate dataAlvo) { this.dataAlvo = dataAlvo; }
    public Integer getTreinosAlvo() { return treinosAlvo; }
    public void setTreinosAlvo(Integer treinosAlvo) { this.treinosAlvo = treinosAlvo; }
    public OffsetDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(OffsetDateTime criadoEm) { this.criadoEm = criadoEm; }
    public boolean isLembretes() { return lembretes; }
    public void setLembretes(boolean lembretes) { this.lembretes = lembretes; }
    public LocalDate getUltimoLembreteEm() { return ultimoLembreteEm; }
    public void setUltimoLembreteEm(LocalDate ultimoLembreteEm) { this.ultimoLembreteEm = ultimoLembreteEm; }
    public LocalDate getUltimoLembreteRitmoEm() { return ultimoLembreteRitmoEm; }
    public void setUltimoLembreteRitmoEm(LocalDate ultimoLembreteRitmoEm) { this.ultimoLembreteRitmoEm = ultimoLembreteRitmoEm; }
}
