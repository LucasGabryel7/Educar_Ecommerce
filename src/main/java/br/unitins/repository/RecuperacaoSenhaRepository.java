package br.unitins.repository;

import java.time.Instant;
import java.util.Optional;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.RecuperacaoSenha;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class RecuperacaoSenhaRepository implements PanacheRepository<RecuperacaoSenha> {
    public Optional<RecuperacaoSenha> buscarPorUsuario(Long idUsuario) {
        return find("usuario.id", idUsuario).firstResultOptional();
    }

    public Optional<Long> buscarIdUsuarioPorHash(String hash) {
        return Optional.ofNullable(getEntityManager()
                .createQuery("select r.usuario.id from RecuperacaoSenha r where r.hashToken = :hash", Long.class)
                .setParameter("hash", hash).getSingleResultOrNull());
    }

    public boolean podeEnviar(Long idUsuario, String email, String hash, Instant agora) {
        return count("""
                usuario.id = ?1 and usuario.email = ?2 and hashToken = ?3
                and expiraEm > ?4 and ativo = true and usuario.ativo = true and usuario.perfil = ?5
                """, idUsuario, email, hash, agora, PerfilUsuario.CLIENTE) > 0;
    }

    public void invalidarPendentes(Long idUsuario) {
        update("ativo = false where usuario.id = ?1 and ativo = true", idUsuario);
    }

    public void invalidarEmissao(Long idUsuario, String hash) {
        update("ativo = false where usuario.id = ?1 and hashToken = ?2 and ativo = true", idUsuario, hash);
    }
}
