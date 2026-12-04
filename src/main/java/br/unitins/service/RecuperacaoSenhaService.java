package br.unitins.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import br.unitins.dto.RedefinirSenhaDTO;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.RecuperacaoSenha;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.RecuperacaoSenhaRepository;
import br.unitins.repository.UsuarioRepository;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class RecuperacaoSenhaService {
    private static final Duration INTERVALO_MINIMO = Duration.ofSeconds(60);
    private final SecureRandom aleatorio = new SecureRandom();

    @Inject
    UsuarioRepository usuarios;
    @Inject
    RecuperacaoSenhaRepository recuperacoes;
    @Inject
    SenhaService senhas;

    @ConfigProperty(name = "educar.recuperacao-senha.validade", defaultValue = "PT15M")
    Duration validade;

    @PostConstruct
    void verificarValidade() {
        if (validade.isNegative() || validade.isZero()) {
            throw new IllegalStateException("A validade do código de recuperação deve ser positiva.");
        }
    }

    @Transactional
    Optional<Emissao> emitir(String email) {
        Optional<Usuario> conta = usuarios.buscarPorEmailParaAtualizar(email).filter(this::elegivel);
        if (conta.isEmpty()) {
            return Optional.empty();
        }

        Usuario usuario = conta.get();
        Instant agora = Instant.now();
        Optional<RecuperacaoSenha> anterior = recuperacoes.buscarPorUsuario(usuario.getId());
        if (anterior.isPresent() && !anterior.get().podeReemitir(agora, INTERVALO_MINIMO)) {
            return Optional.empty();
        }

        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String hash = hashDoToken(token);
        RecuperacaoSenha recuperacao = anterior.orElseGet(() -> new RecuperacaoSenha(usuario));
        recuperacao.emitir(hash, agora, validade);
        if (anterior.isEmpty()) {
            recuperacoes.persist(recuperacao);
        }
        return Optional.of(new Emissao(usuario.getId(), usuario.getEmail(), token, hash));
    }

    @Transactional
    boolean podeEnviar(Emissao emissao) {
        return recuperacoes.podeEnviar(emissao.idUsuario(), emissao.email(), emissao.hash(), Instant.now());
    }

    @Transactional
    void cancelarEnvio(Emissao emissao) {
        usuarios.findByIdOptional(emissao.idUsuario(), LockModeType.PESSIMISTIC_WRITE).ifPresent(
                usuario -> recuperacoes.invalidarEmissao(usuario.getId(), emissao.hash()));
    }

    @Transactional
    public void redefinir(RedefinirSenhaDTO dto) {
        String hash = hashDoToken(dto.token());
        // A consulta inicial carrega apenas o ID para não deixar um estado antigo do token na sessão JPA.
        Long idUsuario = recuperacoes.buscarIdUsuarioPorHash(hash).orElseThrow(this::codigoInvalido);
        Usuario usuario = usuarios.findByIdOptional(idUsuario, LockModeType.PESSIMISTIC_WRITE)
                .filter(this::elegivel).orElseThrow(this::codigoInvalido);
        RecuperacaoSenha recuperacao = recuperacoes.buscarPorUsuario(idUsuario)
                .filter(registro -> registro.correspondeATokenVigente(hash, Instant.now()))
                .orElseThrow(this::codigoInvalido);

        senhas.validarNovaSenha(dto.novaSenha(), dto.confirmacaoNovaSenha());
        usuario.alterarSenhaHash(senhas.gerarHashDiferenteDaSenhaAtual(dto.novaSenha(), usuario.getSenhaHash()));
        recuperacao.invalidar();
    }

    private boolean elegivel(Usuario usuario) {
        return usuario.isAtivo() && usuario.getPerfil() == PerfilUsuario.CLIENTE;
    }

    private String hashDoToken(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível.", e);
        }
    }

    private RegraNegocioException codigoInvalido() {
        return new RegraNegocioException("Código de recuperação inválido ou expirado.");
    }

    record Emissao(Long idUsuario, String email, String token, String hash) {
        @Override
        public String toString() {
            return "Emissao[redigido]";
        }
    }
}
