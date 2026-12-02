package br.unitins.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class UsuarioInicialServiceTest {
    private static final String PRIMEIRO = "bootstrap-admin@example.test";
    private static final String OUTRO = "bootstrap-outro@example.test";
    private static final String SENHA = "Senha fictícia do bootstrap";

    @Inject
    UsuarioInicialService bootstrap;

    @Inject
    UsuarioRepository usuarios;

    @Inject
    SenhaService senhas;

    @Test
    @TestTransaction
    void criaAdminUmaVezEPreservaSenha() {
        bootstrap.criarPrimeiroAdmin(PRIMEIRO, SENHA);
        bootstrap.criarPrimeiroAdmin(PRIMEIRO, "Outra senha fictícia");
        bootstrap.criarPrimeiroAdmin(OUTRO, SENHA);

        Usuario admin = usuarios.buscarPorEmail(PRIMEIRO).orElseThrow();
        assertEquals(PerfilUsuario.ADMIN, admin.getPerfil());
        assertTrue(admin.isAtivo());
        assertTrue(senhas.verificar(SENHA, admin.getSenhaHash()));
        assertFalse(senhas.verificar("Outra senha fictícia", admin.getSenhaHash()));
        assertTrue(usuarios.buscarPorEmail(OUTRO).isEmpty());
    }

    @Test
    @TestTransaction
    void preservaClienteComMesmoEmailSemPromoverOuRedefinirSenha() {
        usuarios.persist(new Usuario("Cliente", PRIMEIRO, senhas.gerarHash(SENHA),
                PerfilUsuario.CLIENTE, true, null));
        bootstrap.criarPrimeiroAdmin(PRIMEIRO, "Outra senha fictícia");

        Usuario cliente = usuarios.buscarPorEmail(PRIMEIRO).orElseThrow();
        assertEquals(PerfilUsuario.CLIENTE, cliente.getPerfil());
        assertTrue(senhas.verificar(SENHA, cliente.getSenhaHash()));
    }

    @Test
    void inicializacoesConcorrentesCriamUmUnicoAdministrador() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        try {
            var primeira = executor.submit(() -> {
                inicio.await();
                bootstrap.criarPrimeiroAdmin(PRIMEIRO, SENHA);
                return null;
            });
            var segunda = executor.submit(() -> {
                inicio.await();
                bootstrap.criarPrimeiroAdmin(OUTRO, SENHA);
                return null;
            });
            inicio.countDown();
            primeira.get(10, TimeUnit.SECONDS);
            segunda.get(10, TimeUnit.SECONDS);
            assertEquals(1, usuarios.count("perfil = ?1 and email in (?2, ?3)",
                    PerfilUsuario.ADMIN, PRIMEIRO, OUTRO));
        } finally {
            executor.shutdownNow();
            QuarkusTransaction.requiringNew().run(() -> usuarios.delete("email in (?1, ?2)", PRIMEIRO, OUTRO));
        }
    }
}
