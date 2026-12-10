package br.unitins.service;

import static br.unitins.service.UsuarioAutenticadoService.CLAIM_VERSAO_AUTENTICACAO;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import br.unitins.problem.DetalheHttpPublico.RequisicaoInvalida;
import br.unitins.problem.DetalheHttpPublico.CredenciaisInvalidas;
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
            throw new RequisicaoInvalida("A senha deve respeitar o limite de 72 bytes UTF-8.");
        }
        Usuario usuario = usuarios.buscarPorEmail(credenciais.email()).orElse(null);
        // O hash e a versão vêm da mesma leitura, mesmo se a senha mudar durante a verificação BCrypt.
        String hash = usuario == null ? hashAuxiliar : usuario.getSenhaHash();
        long versaoAutenticacao = usuario == null ? 0 : usuario.getVersaoAutenticacao();
        boolean senhaCorreta = senhas.verificar(credenciais.senha(), hash);
        if (!senhaCorreta || usuario == null || !usuario.isAtivo()) {
            throw new CredenciaisInvalidas();
        }

        long agora = Instant.now().getEpochSecond();
        String token = Jwt.issuer(emissor).audience(audiencia)
                .subject(usuario.getId().toString()).groups(Set.of(usuario.getPerfil().name()))
                .claim(CLAIM_VERSAO_AUTENTICACAO, Long.toString(versaoAutenticacao))
                .issuedAt(agora).expiresAt(agora + validade).sign();
        return new TokenResponseDTO(token, "Bearer", validade, UsuarioResponseDTO.fromEntity(usuario));
    }
}
