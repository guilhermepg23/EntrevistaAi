package com.guilherme.entrevistaia.repository;

import com.guilherme.entrevistaia.entity.Company;
import com.guilherme.entrevistaia.entity.PapelEmpresa;
import com.guilherme.entrevistaia.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Repositório Spring Data JPA: é só uma interface, sem nenhuma implementação
// escrita por nós. O Spring gera a implementação em tempo de execução (proxy).
// JpaRepository<User, UUID> já dá de graça: save(), findById(), findAll(), delete()...
public interface UserRepository extends JpaRepository<User, UUID> {

    // "Query methods": o Spring lê o NOME do método e monta o SQL sozinho.
    // findByEmail(x) vira "SELECT * FROM users WHERE email = x".
    Optional<User> findByEmail(String email);

    // Link de confirmação de email: só o hash do token fica salvo.
    Optional<User> findByConfirmacaoTokenHash(String confirmacaoTokenHash);

    // Vira um SELECT COUNT/EXISTS otimizado (não traz a entidade inteira).
    // Usado no AuthController pra checar duplicidade de email antes de cadastrar.
    boolean existsByEmail(String email);

    // Idem, pra duplicidade de CPF no cadastro (o CPF é normalizado pra só
    // dígitos antes desta checagem — ver AuthController.register).
    boolean existsByCpf(String cpf);

    // Membros da equipe de uma empresa (tela "Equipe"), em ordem alfabética.
    List<User> findByCompanyOrderByNomeAsc(Company company);

    // Regra do "nunca uma empresa sem ADMIN" (ver CompanyService).
    long countByCompanyAndPapelEmpresa(Company company, PapelEmpresa papel);

    long countByCompany(Company company);
}
