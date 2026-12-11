package br.unitins.problem;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.NotFoundException;

/**
 * Marca detalhes escritos pela aplicação e revisados para exposição no contrato HTTP.
 * Use apenas texto controlado e valores de domínio comprovadamente públicos.
 */
public interface DetalheHttpPublico {
    String getMessage();

    final class RequisicaoInvalida extends BadRequestException implements DetalheHttpPublico {
        public RequisicaoInvalida(String detalhe) {
            super(detalhe);
        }
    }

    final class RecursoNaoEncontrado extends NotFoundException implements DetalheHttpPublico {
        public RecursoNaoEncontrado(String detalhe) {
            super(detalhe);
        }
    }

    final class CredenciaisInvalidas extends NotAuthorizedException implements DetalheHttpPublico {
        public CredenciaisInvalidas() {
            super("Credenciais inválidas.", "Bearer");
        }
    }
}
