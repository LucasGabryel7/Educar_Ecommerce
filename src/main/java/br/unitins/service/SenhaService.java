package br.unitins.service;

import java.nio.charset.StandardCharsets;

import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class SenhaService {
    private static final int CUSTO = 12;
    private static final int LIMITE_BYTES = 72;

    public boolean entradaValida(String senha) {
        return senha != null && !senha.isBlank()
                && StandardCharsets.UTF_8.newEncoder().canEncode(senha)
                && senha.getBytes(StandardCharsets.UTF_8).length <= LIMITE_BYTES;
    }

    public String gerarHash(String senha) {
        if (!entradaValida(senha)) {
            throw new IllegalArgumentException("Senha deve conter de 1 a 72 bytes UTF-8 e não pode ser em branco.");
        }
        return BcryptUtil.bcryptHash(senha, CUSTO);
    }

    public boolean verificar(String senha, String hash) {
        return entradaValida(senha) && BcryptUtil.matches(senha, hash);
    }
}
