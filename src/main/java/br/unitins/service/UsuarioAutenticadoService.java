package br.unitins.service;

import java.time.Instant;
import java.util.Set;

import org.eclipse.microprofile.jwt.JsonWebToken;

import br.unitins.dto.UsuarioResponseDTO;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import io.quarkus.security.AuthenticationFailedException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class UsuarioAutenticadoService {
    static final String CLAIM_VERSAO_AUTENTICACAO = "auth_version";

    @Inject
    UsuarioRepository usuarios;

    @Inject
    JsonWebToken token;

    public Long id(JsonWebToken identidade) {
        try {
            return Long.valueOf(identidade.getSubject());
        } catch (NumberFormatException e) {
            throw new AuthenticationFailedException();
        }
    }

    public Usuario exigirContaAtiva(JsonWebToken identidade) {
        return exigirContaAtiva(identidade, LockModeType.NONE);
    }

    public Usuario exigirClienteAtual(LockModeType bloqueio) {
        Usuario usuario = exigirContaAtiva(token, bloqueio);
        if (usuario.getPerfil() != PerfilUsuario.CLIENTE) {
            throw new AuthenticationFailedException();
        }
        return usuario;
    }

    private Usuario exigirContaAtiva(JsonWebToken identidade, LockModeType bloqueio) {
        if (identidade.getExpirationTime() <= Instant.now().getEpochSecond()) {
            throw new AuthenticationFailedException();
        }
        Usuario usuario = usuarios.findByIdOptional(id(identidade), bloqueio)
                .filter(Usuario::isAtivo).orElseThrow(AuthenticationFailedException::new);
        if (!Set.of(usuario.getPerfil().name()).equals(identidade.getGroups())
                || !Long.toString(usuario.getVersaoAutenticacao()).equals(identidade.getClaim(CLAIM_VERSAO_AUTENTICACAO))) {
            throw new AuthenticationFailedException();
        }
        return usuario;
    }

    @Transactional
    public UsuarioResponseDTO identificar() {
        return UsuarioResponseDTO.fromEntity(exigirContaAtiva(token));
    }
}
