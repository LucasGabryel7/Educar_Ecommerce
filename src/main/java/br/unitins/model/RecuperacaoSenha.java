package br.unitins.model;

import java.time.Duration;
import java.time.Instant;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "recuperacao_senha")
public class RecuperacaoSenha extends DefaultEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Usuario usuario;

    @Column(name = "hash_token", nullable = false, unique = true, length = 64)
    private String hashToken;

    @Column(name = "emitido_em", nullable = false)
    private Instant emitidoEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(nullable = false)
    private boolean ativo;

    protected RecuperacaoSenha() {
    }

    public RecuperacaoSenha(Usuario usuario) {
        this.usuario = usuario;
    }

    public boolean podeReemitir(Instant agora, Duration intervalo) {
        return !agora.isBefore(emitidoEm.plus(intervalo));
    }

    public void emitir(String hashToken, Instant agora, Duration validade) {
        this.hashToken = hashToken;
        emitidoEm = agora;
        expiraEm = agora.plus(validade);
        ativo = true;
    }

    public boolean correspondeATokenVigente(String hash, Instant agora) {
        return ativo && hashToken.equals(hash) && expiraEm.isAfter(agora);
    }

    public void invalidar() {
        ativo = false;
    }
}
