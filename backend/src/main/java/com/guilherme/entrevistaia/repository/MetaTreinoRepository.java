package com.guilherme.entrevistaia.repository;

import com.guilherme.entrevistaia.entity.MetaTreino;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// A chave é o id do candidato (uma meta por candidato).
public interface MetaTreinoRepository extends JpaRepository<MetaTreino, UUID> {

    // Candidatas a lembrete: lembretes ligados e meta ainda não vencida.
    List<MetaTreino> findByLembretesTrueAndDataAlvoGreaterThanEqual(LocalDate hoje);
}
