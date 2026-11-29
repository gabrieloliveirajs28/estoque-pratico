package br.com.resgatepratico.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "senha_hash", nullable = false)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Perfil perfil;

    // Os defaults também preservam contas de bancos criados antes da E11.
    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean ativo = true;

    @Column(name = "versao_acesso", nullable = false, columnDefinition = "bigint default 0")
    private long versaoAcesso;

    protected Usuario() {
        // Construtor exigido pelo JPA.
    }

    public Usuario(String nome, String email, String senhaHash, Perfil perfil) {
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public void alterarSenha(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public long getVersaoAcesso() {
        return versaoAcesso;
    }

    public void atualizarCadastro(String nome, String email, Perfil perfil) {
        if (!this.email.equals(email) || this.perfil != perfil) versaoAcesso++;
        this.nome = nome;
        this.email = email;
        this.perfil = perfil;
    }

    public void definirAtivo(boolean ativo) {
        if (this.ativo != ativo) versaoAcesso++;
        this.ativo = ativo;
    }
}

