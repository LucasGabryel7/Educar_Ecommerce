package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.jboss.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.RecuperacaoSenhaRepository;
import br.unitins.repository.UsuarioRepository;
import br.unitins.service.SolicitacaoRecuperacaoSenhaService;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

@QuarkusTest
class RecuperacaoSenhaResourceTest {
    private static final String SOLICITAR = "/usuarios/recuperar-senha";
    private static final String REDEFINIR = "/usuarios/redefinir-senha";
    private static final String NOVA = " senha nova fictícia ";
    private static final String INVALIDO = "Código de recuperação inválido ou expirado.";

    @Inject
    UsuariosDeTeste contas;
    @Inject
    UsuarioRepository usuarios;
    @Inject
    RecuperacaoSenhaRepository recuperacoes;
    @Inject
    EntityManager entityManager;
    @Inject
    MockMailbox caixa;
    @Inject
    EnvioControlado envio;

    private final Set<Long> ids = new HashSet<>();

    @AfterEach
    void limpar() {
        envio.simularFalhaPara(null);
        ids.forEach(contas::excluir);
        caixa.clear();
    }

    @Test
    void emiteCodigoRedefineSenhaEInvalidaJwtEReuso() throws Exception {
        assertFalse(Logger.getLogger("quarkus-mailer").isInfoEnabled(),
                "O Mailer simulado não deve registrar o corpo das mensagens.");
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String jwtAnterior = login(cliente.getEmail(), SENHA).then().statusCode(200).extract().path("token");
        Response resposta = solicitar(" " + cliente.getEmail().toUpperCase(Locale.ROOT) + " ");
        Mail mensagem = aguardarEmail(cliente.getEmail(), 1);
        String codigo = codigoDaMensagem(mensagem);
        assertEquals(32, Base64.getUrlDecoder().decode(codigo).length);
        assertEquals(List.of(cliente.getEmail()), mensagem.getTo());
        assertEquals(Set.of("mensagem"), resposta.jsonPath().getMap("").keySet());
        assertFalse(resposta.asString().contains(codigo), "A resposta pública deve omitir o código.");
        QuarkusTransaction.requiringNew().run(() -> {
            Object[] registro = entityManager.createQuery("""
                    select hashToken, emitidoEm, expiraEm from RecuperacaoSenha where usuario.id = :id
                    """, Object[].class).setParameter("id", cliente.getId()).getSingleResult();
            assertTrue(hash(codigo).equals(registro[0]), "O banco deve conter somente o SHA-256 do código.");
            assertEquals(Duration.ofMinutes(15), Duration.between((Instant) registro[1], (Instant) registro[2]));
        });

        redefinir(codigo, NOVA, NOVA).then().statusCode(204).body(equalTo(""));
        assertEquals(1L, usuarios.findById(cliente.getId()).getVersaoAutenticacao());
        erro(redefinir(codigo, NOVA, NOVA), 400, INVALIDO);
        login(cliente.getEmail(), SENHA).then().statusCode(401);
        login(cliente.getEmail(), NOVA.strip()).then().statusCode(401);
        login(cliente.getEmail(), NOVA).then().statusCode(200);
        given().auth().oauth2(jwtAnterior).get("/auth/me").then().statusCode(401);
    }

    @Test
    void retornaRespostaIgualParaContaElegivelInexistenteInativaOuAdministrativa() throws Exception {
        Usuario inativo = criar(PerfilUsuario.CLIENTE, false);
        Usuario admin = criar(PerfilUsuario.ADMIN, true);
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String inexistente = UUID.randomUUID() + "@example.test";
        Map<String, Object> respostaInexistente = solicitar(inexistente).jsonPath().getMap("");
        assertEquals(respostaInexistente, solicitar(inativo.getEmail()).jsonPath().getMap(""));
        assertEquals(respostaInexistente, solicitar(admin.getEmail()).jsonPath().getMap(""));
        assertEquals(respostaInexistente, solicitar(cliente.getEmail()).jsonPath().getMap(""));
        aguardarEmail(cliente.getEmail(), 1);

        assertTrue(caixa.getMessagesSentTo(inexistente).isEmpty());
        assertTrue(caixa.getMessagesSentTo(inativo.getEmail()).isEmpty());
        assertTrue(caixa.getMessagesSentTo(admin.getEmail()).isEmpty());
        assertEquals(0, recuperacoes.count("usuario.id in ?1", List.of(inativo.getId(), admin.getId())));
    }

    @Test
    void rejeitaEmailMalformadoECodigosInexistentesOuExpirados() throws Exception {
        given().contentType(ContentType.JSON).body(Map.of("email", "email-invalido"))
                .post(SOLICITAR).then().statusCode(400).contentType("application/problem+json");
        redefinir("codigo-malformado", NOVA, NOVA).then().statusCode(400).contentType("application/problem+json");
        erro(redefinir("A".repeat(43), NOVA, NOVA), 400, INVALIDO);

        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String codigo = emitir(cliente);
        QuarkusTransaction.requiringNew().run(() -> recuperacoes.update(
                "expiraEm = ?1 where usuario.id = ?2", Instant.now().minusSeconds(1), cliente.getId()));
        erro(redefinir(codigo, NOVA, NOVA), 400, INVALIDO);
        login(cliente.getEmail(), SENHA).then().statusCode(200);
    }

    @Test
    void limitaEmissoesEInvalidaCodigoAnteriorAposNovoEnvio() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String primeiro = emitir(cliente);

        solicitar(cliente.getEmail());
        aguardarProcessamentoDasSolicitacoesAnteriores();
        assertEquals(1, caixa.getMessagesSentTo(cliente.getEmail()).size());

        QuarkusTransaction.requiringNew().run(() -> recuperacoes.update(
                "emitidoEm = ?1 where usuario.id = ?2", Instant.now().minusSeconds(61), cliente.getId()));
        solicitar(cliente.getEmail());
        String segundo = codigoDaMensagem(aguardarEmail(cliente.getEmail(), 2));
        assertFalse(primeiro.equals(segundo), "A emissão deve substituir o código anterior.");
        assertEquals(1, recuperacoes.count("usuario.id", cliente.getId()));
        erro(redefinir(primeiro, NOVA, NOVA), 400, INVALIDO);
        redefinir(segundo, NOVA, NOVA).then().statusCode(204);
    }

    @Test
    void validaNovaSenhaConfirmacaoEProtegeIdentidadeSemConsumirCodigo() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String codigo = emitir(cliente);
        redefinir(codigo, "abcdefg", "abcdefg").then().statusCode(400).contentType("application/problem+json");
        erro(redefinir(codigo, "á".repeat(37), "á".repeat(37)), 400,
                "A nova senha deve respeitar o limite de 72 bytes UTF-8.");
        erro(redefinir(codigo, NOVA, NOVA.strip()), 400, "A confirmação deve ser igual à nova senha.");
        erro(redefinir(codigo, SENHA, SENHA), 400, "A nova senha deve ser diferente da senha atual.");
        given().contentType(ContentType.JSON).body(Map.of("token", codigo, "novaSenha", NOVA,
                "confirmacaoNovaSenha", NOVA, "idUsuario", cliente.getId() + 1))
                .post(REDEFINIR).then().statusCode(400).contentType("application/problem+json");
        assertEquals(0L, usuarios.findById(cliente.getId()).getVersaoAutenticacao());
        redefinir(codigo, NOVA, NOVA).then().statusCode(204);
    }

    @Test
    void trocaAutenticadaDeSenhaRevogaCodigoPendente() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String codigo = emitir(cliente);
        String jwt = login(cliente.getEmail(), SENHA).then().statusCode(200).extract().path("token");
        given().auth().oauth2(jwt).contentType(ContentType.JSON)
                .body(Map.of("senhaAtual", SENHA, "novaSenha", NOVA, "confirmacaoNovaSenha", NOVA))
                .patch("/usuarios/me/senha").then().statusCode(204);

        erro(redefinir(codigo, "outra senha fictícia", "outra senha fictícia"), 400, INVALIDO);
        login(cliente.getEmail(), NOVA).then().statusCode(200);
    }

    @Test
    void trocaEfetivaDeEmailRevogaCodigoDoEnderecoAnterior() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String codigo = emitir(cliente);
        String novoEmail = UUID.randomUUID() + "@example.test";
        String jwt = login(cliente.getEmail(), SENHA).then().statusCode(200).extract().path("token");
        given().auth().oauth2(jwt).contentType(ContentType.JSON)
                .body(Map.of("email", novoEmail, "senhaAtual", SENHA)).patch("/usuarios/me").then().statusCode(200);

        erro(redefinir(codigo, NOVA, NOVA), 400, INVALIDO);
        given().auth().oauth2(jwt).get("/usuarios/me").then().statusCode(200).body("email", equalTo(novoEmail));
    }

    @Test
    void revalidaElegibilidadeDaContaNoConsumo() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String codigo = emitir(cliente);
        contas.mudarPerfil(cliente.getId(), PerfilUsuario.ADMIN);
        erro(redefinir(codigo, NOVA, NOVA), 400, INVALIDO);
        assertEquals(0L, usuarios.findById(cliente.getId()).getVersaoAutenticacao());
    }

    @Test
    void somenteUmaRequisicaoConcorrenteConsomeOMesmoCodigo() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String codigo = emitir(cliente);
        List<CompletableFuture<Response>> requisicoes = QuarkusTransaction.requiringNew().call(() -> {
            usuarios.findByIdOptional(cliente.getId(), LockModeType.PESSIMISTIC_WRITE).orElseThrow();
            var pendentes = List.of(
                    CompletableFuture.supplyAsync(() -> redefinir(codigo, NOVA, NOVA)),
                    CompletableFuture.supplyAsync(() -> redefinir(codigo, NOVA, NOVA)));
            aguardarConcorrencia(pendentes);
            return pendentes;
        });
        Response primeira = requisicoes.get(0).get(15, TimeUnit.SECONDS);
        Response segunda = requisicoes.get(1).get(15, TimeUnit.SECONDS);
        assertEquals(List.of(204, 400), List.of(primeira.statusCode(), segunda.statusCode()).stream().sorted().toList());
        erro(primeira.statusCode() == 400 ? primeira : segunda, 400, INVALIDO);
        assertEquals(1L, usuarios.findById(cliente.getId()).getVersaoAutenticacao());
    }

    @Test
    void falhaNoBancoReverteSenhaVersaoEConsumo() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        String codigo = emitir(cliente);
        executarDdlNoBancoDeTestes("alter table usuario add constraint teste_recuperacao_rollback "
                + "check (id <> " + cliente.getId() + " or versao_autenticacao = 0)");
        try {
            redefinir(codigo, NOVA, NOVA).then().statusCode(500).contentType("application/problem+json");
            assertEquals(0L, usuarios.findById(cliente.getId()).getVersaoAutenticacao());
            login(cliente.getEmail(), SENHA).then().statusCode(200);
            assertEquals(1, recuperacoes.count("usuario.id = ?1 and ativo", cliente.getId()));
        } finally {
            executarDdlNoBancoDeTestes("alter table usuario drop constraint teste_recuperacao_rollback");
        }
        redefinir(codigo, NOVA, NOVA).then().statusCode(204);
    }

    @Test
    void falhaSmtpInvalidaEmissaoSemEntregarCodigoOuAfetarCredencial() throws Exception {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, true);
        envio.simularFalhaPara(cliente.getEmail());
        Map<String, Object> resposta = solicitar(cliente.getEmail()).jsonPath().getMap("");
        Map<String, Object> inexistente = solicitar(UUID.randomUUID() + "@example.test").jsonPath().getMap("");
        assertEquals(inexistente, resposta);
        aguardarProcessamentoDasSolicitacoesAnteriores();
        assertTrue(caixa.getMessagesSentTo(cliente.getEmail()).isEmpty());
        assertEquals(1, recuperacoes.count("usuario.id = ?1 and ativo = false", cliente.getId()));
        assertEquals(0L, usuarios.findById(cliente.getId()).getVersaoAutenticacao());
        login(cliente.getEmail(), SENHA).then().statusCode(200);
    }

    private void executarDdlNoBancoDeTestes(String sql) {
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals("autoescola_test", entityManager.createNativeQuery("select current_database()").getSingleResult());
            entityManager.createNativeQuery(sql).executeUpdate();
        });
    }

    private void aguardarConcorrencia(List<CompletableFuture<Response>> pendentes) throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (pendentes.stream().noneMatch(CompletableFuture::isDone) && System.nanoTime() < prazo) {
            Number bloqueadas = (Number) entityManager.createNativeQuery("""
                    with recursive bloqueados(pid) as (
                        select pid from pg_locks
                        where not granted and pg_backend_pid() = any(pg_blocking_pids(pid))
                        union
                        select espera.pid from pg_locks espera
                        join bloqueados anterior on anterior.pid = any(pg_blocking_pids(espera.pid))
                        where not espera.granted
                    )
                    select count(*) from bloqueados
                    """).getSingleResult();
            if (bloqueadas.intValue() == pendentes.size()) {
                return;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("As duas redefinições deveriam aguardar o bloqueio da conta.");
    }

    private void aguardarProcessamentoDasSolicitacoesAnteriores() throws InterruptedException {
        Usuario marcador = criar(PerfilUsuario.CLIENTE, true);
        solicitar(marcador.getEmail());
        aguardarEmail(marcador.getEmail(), 1);
    }

    private Mail aguardarEmail(String email, int quantidade) throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < prazo) {
            List<Mail> mensagens = caixa.getMessagesSentTo(email);
            if (mensagens.size() >= quantidade) {
                return mensagens.get(quantidade - 1);
            }
            Thread.sleep(20);
        }
        throw new AssertionError("O e-mail simulado não chegou ao destinatário esperado.");
    }

    private String emitir(Usuario cliente) throws InterruptedException {
        solicitar(cliente.getEmail());
        return codigoDaMensagem(aguardarEmail(cliente.getEmail(), 1));
    }

    private String codigoDaMensagem(Mail mail) {
        return mail.getText().lines().filter(linha -> linha.matches("[A-Za-z0-9_-]{43}")).findFirst()
                .orElseThrow(() -> new AssertionError("O e-mail deve conter um código URL-safe."));
    }

    private String hash(String codigo) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(codigo.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Usuario criar(PerfilUsuario perfil, boolean ativo) {
        Usuario usuario = contas.criar(perfil, ativo, false);
        ids.add(usuario.getId());
        return usuario;
    }

    private Response solicitar(String email) {
        Response resposta = given().contentType(ContentType.JSON).body(Map.of("email", email)).post(SOLICITAR);
        resposta.then().statusCode(202);
        return resposta;
    }

    private Response redefinir(String codigo, String senha, String confirmacao) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("token", codigo, "novaSenha", senha, "confirmacaoNovaSenha", confirmacao)).post(REDEFINIR);
    }

    private Response login(String email, String senha) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email, "senha", senha)).post("/auth/login");
    }

    private void erro(Response resposta, int status, String detalhe) {
        resposta.then().statusCode(status).contentType("application/problem+json").body("detail", equalTo(detalhe));
    }

    @Alternative
    @Priority(1)
    @ApplicationScoped
    public static class EnvioControlado extends SolicitacaoRecuperacaoSenhaService {
        private volatile String emailComFalha;

        public void simularFalhaPara(String email) {
            emailComFalha = email;
        }

        @Override
        protected void enviar(String email, String token) {
            if (email.equals(emailComFalha)) {
                throw new IllegalStateException("Falha SMTP simulada.");
            }
            super.enviar(email, token);
        }
    }
}
