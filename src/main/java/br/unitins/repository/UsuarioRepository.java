package br.unitins.repository;

import java.util.Optional;

import br.unitins.model.Usuario;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;

@ApplicationScoped
public class UsuarioRepository implements PanacheRepository<Usuario> {

    public Optional<Usuario> buscarPorEmail(String email) {
        return find("email", Usuario.normalizarEmail(email)).firstResultOptional();
    }

    public Optional<Usuario> buscarPorEmailParaAtualizar(String email) {
        return find("email", Usuario.normalizarEmail(email)).withLock(LockModeType.PESSIMISTIC_WRITE)
                .firstResultOptional();
    }

    public boolean existeVinculoComAluno(Long idAluno) {
        return count("aluno.id", idAluno) > 0;
    }

    public Optional<Usuario> buscarPorAlunoParaAtualizar(Long idAluno) {
        return find("aluno.id", idAluno).withLock(LockModeType.PESSIMISTIC_WRITE).firstResultOptional();
    }

    public void bloquearCriacaoInicial() {
        // Serializa bootstraps mesmo com a tabela vazia, sem bloquear consultas comuns.
        getEntityManager().createNativeQuery("LOCK TABLE usuario IN SHARE ROW EXCLUSIVE MODE").executeUpdate();
    }
}
