package br.unitins.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.service.AlunoService;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;

@QuarkusTest
class UsuarioAlunoIntegridadeTest {
    @Inject
    UsuariosDeTeste contas;

    @Inject
    UsuarioRepository usuarios;

    @Inject
    AlunoRepository alunos;

    @Inject
    AlunoService alunoService;

    @Test
    @TestTransaction
    void rejeitaSegundoClienteVinculadoAoMesmoAluno() {
        Usuario primeiro = contas.criar(PerfilUsuario.CLIENTE, true, true);
        Usuario segundo = new Usuario("Outro cliente", "outro-cliente@example.test",
                primeiro.getSenhaHash(), PerfilUsuario.CLIENTE, true, primeiro.getAluno());

        assertThrows(PersistenceException.class, () -> usuarios.persistAndFlush(segundo));
    }

    @Test
    @TestTransaction
    void rejeitaExcluirAlunoVinculado() {
        Usuario cliente = contas.criar(PerfilUsuario.CLIENTE, true, true);
        RegraNegocioException erro = assertThrows(RegraNegocioException.class,
                () -> alunoService.excluir(cliente.getAluno().getId()));
        assertEquals("Não é possível excluir um aluno vinculado a uma conta de usuário.", erro.getMessage());
    }

    @Test
    @TestTransaction
    void excluirContaPreservaAlunoNoBanco() {
        Usuario cliente = contas.criar(PerfilUsuario.CLIENTE, true, true);
        Long idAluno = cliente.getAluno().getId();
        usuarios.delete(cliente);
        usuarios.flush();
        usuarios.getEntityManager().clear();

        assertTrue(usuarios.findByIdOptional(cliente.getId()).isEmpty());
        assertTrue(alunos.findByIdOptional(idAluno).isPresent());
    }
}
