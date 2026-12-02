package br.unitins.service;

import java.time.Instant;
import java.util.Set;

import org.eclipse.microprofile.jwt.JsonWebToken;

import br.unitins.dto.UsuarioResponseDTO;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import io.quarkus.security.AuthenticationFailedException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class UsuarioAutenticadoService {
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
        if (identidade.getExpirationTime() <= Instant.now().getEpochSecond()) {
            throw new AuthenticationFailedException();
        }
        Usuario usuario = usuarios.findByIdOptional(id(identidade))
                .filter(Usuario::isAtivo).orElseThrow(AuthenticationFailedException::new);
        if (!Set.of(usuario.getPerfil().name()).equals(identidade.getGroups())) {
            throw new AuthenticationFailedException();
        }
        return usuario;
    }

    @Transactional
    public UsuarioResponseDTO identificar() {
        return UsuarioResponseDTO.fromEntity(exigirContaAtiva(token));
    }
}
