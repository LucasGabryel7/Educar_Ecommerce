package br.unitins.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.service.SenhaService;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;

@QuarkusTest
class UsuarioRepositoryTest {
    @Inject
    UsuarioRepository usuarios;

    @Inject
    SenhaService senhas;

    @Test
    @TestTransaction
    void normalizaEmailERejeitaDuplicidadeNoBanco() {
        String hash = senhas.gerarHash("Credencial fictícia para unicidade");
        Usuario primeiro = new Usuario("Conta", "Unico@EXAMPLE.test", hash, PerfilUsuario.CLIENTE, true, null);
        usuarios.persistAndFlush(primeiro);
        assertEquals(primeiro.getId(), usuarios.buscarPorEmail(" UNICO@example.test ").orElseThrow().getId());
        Usuario duplicado = new Usuario("Outra conta", "unico@example.test", hash, PerfilUsuario.CLIENTE, true, null);
        assertThrows(PersistenceException.class, () -> usuarios.persistAndFlush(duplicado));
    }
}
