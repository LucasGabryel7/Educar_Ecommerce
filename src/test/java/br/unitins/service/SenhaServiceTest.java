package br.unitins.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SenhaServiceTest {
    private final SenhaService senhas = new SenhaService();

    @Test
    void geraHashBcryptComSalEConfereSenhaIntegral() {
        String senha = " senha fictícia ";
        String hash = senhas.gerarHash(senha);
        assertNotEquals(senha, hash);
        assertNotEquals(hash, senhas.gerarHash(senha));
        assertTrue(senhas.verificar(senha, hash));
        assertFalse(senhas.verificar(senha.strip(), hash));
    }

    @Test
    void rejeitaEntradaQueSeriaTruncada() {
        String limite = "á".repeat(36);
        String hash = senhas.gerarHash(limite);
        assertTrue(senhas.verificar(limite, hash));
        assertFalse(senhas.verificar(limite + "a", hash));
        assertThrows(IllegalArgumentException.class, () -> senhas.gerarHash(limite + "a"));
    }
}
