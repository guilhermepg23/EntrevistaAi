package com.guilherme.entrevistaia.dto;

import com.guilherme.entrevistaia.entity.PapelEmpresa;
import com.guilherme.entrevistaia.entity.TipoConta;
import com.guilherme.entrevistaia.entity.User;

import java.time.OffsetDateTime;
import java.util.UUID;

// Devolvido por GET /account e PATCH /account — os dados da conta do usuário
// logado pra tela "Minha conta". O CPF vai mascarado (123.***.***-09): o valor
// completo nunca sai do backend depois do cadastro.
public record AccountResponse(
    String nome,
    String email,
    String cpfMascarado,
    OffsetDateTime criadoEm,
    TipoConta tipo,
    // Só recrutador: a empresa e o papel dele nela (null se candidato ou se
    // ficou sem empresa). Os dados da empresa em si (CNPJ etc.) ficam em
    // GET /company — "Minha conta" é sobre a pessoa.
    String nomeEmpresa,
    PapelEmpresa papelEmpresa,
    // Foto do recrutador (GET /images/{id}); null sem foto ou se candidato.
    UUID fotoId,
    // false até abrir o link do email de confirmação (v1.4, item 3).
    boolean emailConfirmado,
    // true enquanto a conta não aceitou a versão atual dos Termos de uso e da
    // Política de privacidade (ver TermosDeUso); o front mostra o aviso.
    boolean termosPendentes
) {
    public static AccountResponse from(User user) {
        return new AccountResponse(
            user.getNome(),
            user.getEmail(),
            mascararCpf(user.getCpf()),
            user.getCriadoEm(),
            user.getTipo(),
            user.getCompany() != null ? user.getCompany().getNome() : null,
            user.getPapelEmpresa(),
            user.getFotoId(),
            user.emailConfirmado(),
            user.termosPendentes()
        );
    }

    // "12345678909" -> "123.***.***-09". Null/curto demais -> null (usuários
    // antigos sem CPF).
    static String mascararCpf(String cpf) {
        if (cpf == null || cpf.length() != 11) {
            return null;
        }
        return cpf.substring(0, 3) + ".***.***-" + cpf.substring(9);
    }
}
