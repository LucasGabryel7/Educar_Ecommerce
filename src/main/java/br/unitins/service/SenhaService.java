package br.unitins.service;

import java.nio.charset.StandardCharsets;

import br.unitins.problem.RegraNegocioException;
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

    public void validarNovaSenha(String novaSenha, String confirmacao) {
        if (!novaSenha.equals(confirmacao)) {
            throw new RegraNegocioException("A confirmação deve ser igual à nova senha.");
        }
        if (!entradaValida(novaSenha)) {
            throw new RegraNegocioException("A nova senha deve respeitar o limite de 72 bytes UTF-8.");
        }
    }

    public String gerarHashDiferenteDaSenhaAtual(String novaSenha, String hashAtual) {
        if (verificar(novaSenha, hashAtual)) {
            throw new RegraNegocioException("A nova senha deve ser diferente da senha atual.");
        }
        return gerarHash(novaSenha);
    }
}
