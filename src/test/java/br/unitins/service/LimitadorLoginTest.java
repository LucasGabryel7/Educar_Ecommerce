package br.unitins.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import br.unitins.problem.DetalheHttpPublico.CredenciaisInvalidas;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.WebApplicationException;

class LimitadorLoginTest {
    private static final Duration CINCO_MINUTOS = Duration.ofMinutes(5);
    private final AtomicLong agora = new AtomicLong();

    @Test
    void limitaNaSextaTentativaPorOrigemEReabreNoFimDoBloqueio() {
        LimitadorLogin limitador = limitador(5, 2);
        for (int i = 0; i < 5; i++) {
            rejeitar(limitador, "origem-a");
        }
        verificarLimite(limitador, "origem-a", "300");
        assertEquals("aceito", limitador.executar("origem-b", () -> "aceito"));
        avancar(Duration.ofMinutes(4).plusSeconds(59));
        verificarLimite(limitador, "origem-a", "1");
        avancar(Duration.ofSeconds(1));
        assertEquals("aceito", limitador.executar("origem-a", () -> "aceito"));
    }

    @Test
    void descartaFalhasDaJanelaExpiradaEPreservaFalhasDuranteSucesso() {
        LimitadorLogin limitador = limitador(2, 2);
        rejeitar(limitador, "origem-a");
        avancar(CINCO_MINUTOS);
        rejeitar(limitador, "origem-a");
        assertEquals("aceito", limitador.executar("origem-a", () -> "aceito"));
        rejeitar(limitador, "origem-a");
        verificarLimite(limitador, "origem-a", "300");
    }

    @Test
    void capacidadeFixaMantemBloqueioAtivoELiberaOrigensExpiradas() {
        LimitadorLogin limitador = limitador(1, 1);
        rejeitar(limitador, "origem-a");
        verificarLimite(limitador, "origem-b", "60");
        verificarLimite(limitador, "origem-a", "300");
        avancar(CINCO_MINUTOS);
        assertEquals("aceito", limitador.executar("origem-b", () -> "aceito"));
    }

    @Test
    void reservaConcorrenteImpedeExcederOLimiteAntesDaVerificacao() throws Exception {
        LimitadorLogin limitador = limitador(1, 2);
        CountDownLatch verifica = new CountDownLatch(1);
        CountDownLatch conclui = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var pendente = executor.submit(() -> assertThrows(CredenciaisInvalidas.class,
                    () -> limitador.executar("origem-a", () -> {
                        verifica.countDown();
                        aguardar(conclui);
                        throw new CredenciaisInvalidas();
                    })));
            try {
                aguardar(verifica);
                verificarLimite(limitador, "origem-a", "1");
                assertEquals("aceito", limitador.executar("origem-b", () -> "aceito"));
            } finally {
                conclui.countDown();
            }
            pendente.get(5, TimeUnit.SECONDS);
            verificarLimite(limitador, "origem-a", "300");
        }
    }

    @Test
    void errosDeEntradaEInfraestruturaLiberamReservaSemContarFalha() {
        LimitadorLogin limitador = limitador(1, 1);
        assertThrows(BadRequestException.class, () -> limitador.executar("origem-a", () -> {
            throw new BadRequestException();
        }));
        assertThrows(IllegalStateException.class, () -> limitador.executar("origem-a", () -> {
            throw new IllegalStateException();
        }));
        assertEquals("aceito", limitador.executar("origem-b", () -> "aceito"));
    }

    private LimitadorLogin limitador(int maxFalhas, int maxOrigens) {
        return new LimitadorLogin(maxFalhas, maxOrigens, CINCO_MINUTOS, CINCO_MINUTOS, agora::get);
    }

    private void avancar(Duration tempo) {
        agora.addAndGet(tempo.toNanos());
    }

    private static void rejeitar(LimitadorLogin limitador, String origem) {
        assertThrows(CredenciaisInvalidas.class, () -> limitador.executar(origem, () -> {
            throw new CredenciaisInvalidas();
        }));
    }

    private static void verificarLimite(LimitadorLogin limitador, String origem, String segundos) {
        WebApplicationException erro = assertThrows(WebApplicationException.class,
                () -> limitador.executar(origem, () -> {
                    throw new AssertionError("Uma tentativa limitada não deve executar a autenticação.");
                }));
        assertEquals(429, erro.getResponse().getStatus());
        assertEquals(segundos, erro.getResponse().getHeaderString("Retry-After"));
    }

    private static void aguardar(CountDownLatch latch) {
        try {
            assertTrue(latch.await(5, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
