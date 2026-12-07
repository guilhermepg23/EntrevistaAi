package com.guilherme.entrevistaia.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Representa o usuário/candidato que faz login e realiza entrevistas.
// Cada linha da tabela "users" vira um objeto User (e vice-versa) — é assim
// que o Hibernate (JPA) faz o mapeamento objeto-relacional.
@Entity
@Table(name = "users")
public class User {

    // Chave primária. GenerationType.UUID pede pro Hibernate gerar um UUID
    // novo automaticamente ao salvar (não precisamos setar id na mão).
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // unique = true garante no banco que não existem dois usuários com o mesmo email.
    @Column(nullable = false, unique = true)
    private String email;

    // Nunca guardamos a senha em texto puro — aqui fica o hash gerado pelo
    // BCryptPasswordEncoder (ver SecurityConfig). O login compara hash com hash.
    @Column(nullable = false)
    private String senhaHash;

    private String nome;

    // Só dígitos (11 chars), sem máscara — a normalização acontece no
    // AuthController.register antes de salvar (ver CpfValidator.stripToDigits).
    // unique = true impede dois cadastros com o mesmo CPF. Fica nullable porque
    // usuários criados antes desta coluna existir não têm CPF.
    @Column(unique = true)
    private String cpf;

    // Empresa do recrutador e o papel dele nela (null pra candidato, e pra um
    // recrutador que foi removido da equipe até ele criar outra empresa).
    // EAGER (o default do @ManyToOne) de propósito: o header do modo empresa e
    // quase toda regra de equipe precisam da empresa junto com o usuário.
    @ManyToOne
    @JoinColumn(name = "company_id")
    private Company company;

    @Enumerated(EnumType.STRING)
    private PapelEmpresa papelEmpresa;

    // Quando a conta foi criada — exibido em "membro desde" na tela de conta.
    // Null pros usuários anteriores a esta coluna.
    private OffsetDateTime criadoEm;

    // Foto do recrutador (v1.2), opcional: id de uma Imagem, servida em
    // GET /images/{id}. Só o id, sem relação JPA, igual à logo da empresa.
    @Column(name = "foto_id")
    private UUID fotoId;

    // Candidato ou recrutador — define as telas e as rotas que a conta acessa.
    // Default CANDIDATO: é o que todas as contas anteriores a esta coluna eram
    // (a migration V2 preenche o mesmo valor no banco).
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoConta tipo = TipoConta.CANDIDATO;

    // Confirmação de email (v1.4, item 3). Null = ainda não clicou no link; sem
    // isso a conta entra, mas não começa treino nem cria/convida em testes.
    // Do link guardamos só o hash do token (ver EmailConfirmacaoService).
    private OffsetDateTime emailConfirmadoEm;

    // Versão dos Termos de uso e da Política de privacidade aceita (ver
    // TermosDeUso) e quando. Null = nunca aceitou (contas anteriores à V17).
    private String termosVersao;

    private OffsetDateTime termosAceitosEm;

    @Column(name = "confirmacao_token_hash")
    private String confirmacaoTokenHash;

    private OffsetDateTime confirmacaoExpiraEm;

    private OffsetDateTime confirmacaoEnviadaEm;

    // Lado "inverso" do relacionamento: cada Interview tem um campo "user" (dono
    // do relacionamento, com @JoinColumn). mappedBy = "user" diz ao JPA "não crie
    // uma coluna nova aqui, só reflita o relacionamento que já existe do outro lado".
    // cascade = ALL: se um User for apagado, as Interviews dele são apagadas junto.
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL)
    private List<Interview> interviews = new ArrayList<>();

    // getters e setters

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getSenhaHash() { return senhaHash; }
    public void setSenhaHash(String senhaHash) { this.senhaHash = senhaHash; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public PapelEmpresa getPapelEmpresa() { return papelEmpresa; }
    public void setPapelEmpresa(PapelEmpresa papelEmpresa) { this.papelEmpresa = papelEmpresa; }

    public OffsetDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(OffsetDateTime criadoEm) { this.criadoEm = criadoEm; }

    public UUID getFotoId() { return fotoId; }
    public void setFotoId(UUID fotoId) { this.fotoId = fotoId; }

    public TipoConta getTipo() { return tipo; }
    public void setTipo(TipoConta tipo) { this.tipo = tipo; }

    public OffsetDateTime getEmailConfirmadoEm() { return emailConfirmadoEm; }
    public void setEmailConfirmadoEm(OffsetDateTime emailConfirmadoEm) { this.emailConfirmadoEm = emailConfirmadoEm; }

    public boolean emailConfirmado() { return emailConfirmadoEm != null; }

    public String getTermosVersao() { return termosVersao; }
    public OffsetDateTime getTermosAceitosEm() { return termosAceitosEm; }

    // Registra o aceite da versão atual dos Termos e da Política de privacidade.
    public void aceitarTermos(OffsetDateTime quando) {
        this.termosVersao = TermosDeUso.VERSAO_ATUAL;
        this.termosAceitosEm = quando;
    }

    // true enquanto a pessoa não aceitou a versão atual (conta antiga ou texto
    // novo): o front mostra o aviso para aceitar.
    public boolean termosPendentes() { return !TermosDeUso.VERSAO_ATUAL.equals(termosVersao); }

    public String getConfirmacaoTokenHash() { return confirmacaoTokenHash; }
    public void setConfirmacaoTokenHash(String confirmacaoTokenHash) { this.confirmacaoTokenHash = confirmacaoTokenHash; }

    public OffsetDateTime getConfirmacaoExpiraEm() { return confirmacaoExpiraEm; }
    public void setConfirmacaoExpiraEm(OffsetDateTime confirmacaoExpiraEm) { this.confirmacaoExpiraEm = confirmacaoExpiraEm; }

    public OffsetDateTime getConfirmacaoEnviadaEm() { return confirmacaoEnviadaEm; }
    public void setConfirmacaoEnviadaEm(OffsetDateTime confirmacaoEnviadaEm) { this.confirmacaoEnviadaEm = confirmacaoEnviadaEm; }

    public List<Interview> getInterviews() { return interviews; }
    public void setInterviews(List<Interview> interviews) { this.interviews = interviews; }
}
