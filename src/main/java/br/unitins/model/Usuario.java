package br.unitins.model;

import java.util.Locale;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuario")
public class Usuario extends DefaultEntity {

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 60)
    private String senhaHash;

    @Column(name = "versao_autenticacao", nullable = false)
    @ColumnDefault("0")
    private long versaoAutenticacao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PerfilUsuario perfil;

    @Column(nullable = false)
    private boolean ativo;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "aluno_id", unique = true)
    private Aluno aluno;

    protected Usuario() {
    }

    public Usuario(String nome, String email, String senhaHash, PerfilUsuario perfil, boolean ativo, Aluno aluno) {
        this.nome = nome;
        this.email = normalizarEmail(email);
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.ativo = ativo;
        this.aluno = aluno;
    }

    public static String normalizarEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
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

    public long getVersaoAutenticacao() {
        return versaoAutenticacao;
    }

    public void alterarSenhaHash(String novoHash) {
        versaoAutenticacao = Math.incrementExact(versaoAutenticacao);
        senhaHash = novoHash;
    }

    public PerfilUsuario getPerfil() {
        return perfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Aluno getAluno() {
        return aluno;
    }

    public void vincularAluno(Aluno aluno) {
        this.aluno = aluno;
    }

    public void alterarNome(String nome) {
        this.nome = nome;
    }

    public void alterarEmail(String email) {
        this.email = normalizarEmail(email);
    }
}
