package br.unitins.service;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import br.unitins.dto.LoginDTO;
import br.unitins.dto.TokenResponseDTO;
import br.unitins.dto.UsuarioResponseDTO;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import io.smallrye.jwt.build.Jwt;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotAuthorizedException;

@ApplicationScoped
public class AuthService {
    @Inject
    UsuarioRepository usuarios;

    @Inject
    SenhaService senhas;

    @ConfigProperty(name = "mp.jwt.verify.issuer")
    String emissor;

    @ConfigProperty(name = "mp.jwt.verify.audiences")
    String audiencia;

    @ConfigProperty(name = "smallrye.jwt.new-token.lifespan")
    long validade;

    private String hashAuxiliar;

    @PostConstruct
    void prepararHashAuxiliar() {
        if (validade <= 0) {
            throw new IllegalStateException("A validade do JWT deve ser positiva.");
        }
        hashAuxiliar = senhas.gerarHash(UUID.randomUUID().toString());
    }

    @Transactional
    public TokenResponseDTO login(LoginDTO credenciais) {
        if (!senhas.entradaValida(credenciais.senha())) {
            throw new BadRequestException("A senha deve respeitar o limite de 72 bytes UTF-8.");
        }
        Usuario usuario = usuarios.buscarPorEmail(credenciais.email()).orElse(null);
        String hash = usuario == null ? hashAuxiliar : usuario.getSenhaHash();
        boolean senhaCorreta = senhas.verificar(credenciais.senha(), hash);
        if (!senhaCorreta || usuario == null || !usuario.isAtivo()) {
            throw new NotAuthorizedException("Credenciais inválidas.", "Bearer");
        }

        long agora = Instant.now().getEpochSecond();
        String token = Jwt.issuer(emissor).audience(audiencia)
                .subject(usuario.getId().toString()).groups(Set.of(usuario.getPerfil().name()))
                .issuedAt(agora).expiresAt(agora + validade).sign();
        return new TokenResponseDTO(token, "Bearer", validade, UsuarioResponseDTO.fromEntity(usuario));
    }
}
