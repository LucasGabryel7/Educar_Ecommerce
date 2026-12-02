package br.unitins.repository;

import java.util.Optional;

import br.unitins.model.Usuario;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class UsuarioRepository implements PanacheRepository<Usuario> {

    public Optional<Usuario> buscarPorEmail(String email) {
        return find("email", Usuario.normalizarEmail(email)).firstResultOptional();
    }

    public boolean existeVinculoComAluno(Long idAluno) {
        return count("aluno.id", idAluno) > 0;
    }

    public void bloquearCriacaoInicial() {
        // Serializa bootstraps mesmo com a tabela vazia, sem bloquear consultas comuns.
        getEntityManager().createNativeQuery("LOCK TABLE usuario IN SHARE ROW EXCLUSIVE MODE").executeUpdate();
    }
}
