package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.unitins.dto.AlterarSenhaDTO;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import br.unitins.service.SenhaService;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

@QuarkusTest
class AlteracaoSenhaResourceTest {
    private static final String ROTA = "/usuarios/me/senha";
    private static final String NOVA = " senha nova de teste ";
    private static final String OUTRA_NOVA = "outra senha de teste";

    @Inject
    UsuariosDeTeste contas;
    @Inject
    UsuarioRepository usuarios;
    @Inject
    SenhaService senhas;
    @Inject
    EntityManager entityManager;

    private final Set<Long> ids = new HashSet<>();

    @AfterEach
    void limpar() {
        ids.forEach(contas::excluir);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void trocaSenhaDeContaSimplesOuCompletaERevogaTokensAnteriores(boolean completo) {
        Usuario usuario = criar(PerfilUsuario.CLIENTE, completo);
        String tokenAnterior = token(usuario.getEmail(), SENHA);

        alterar(tokenAnterior, dados(SENHA, NOVA)).then().statusCode(204).body(equalTo(""));
        Usuario atualizado = usuarios.findById(usuario.getId());
        assertEquals(1L, atualizado.getVersaoAutenticacao());
        assertFalse(atualizado.getSenhaHash().equals(usuario.getSenhaHash()), "O hash deve ser renovado.");
        assertTrue(atualizado.getSenhaHash().startsWith("$2a$12$") || atualizado.getSenhaHash().startsWith("$2b$12$"),
                "O hash deve usar BCrypt com custo 12.");
        assertTrue(senhas.verificar(NOVA, atualizado.getSenhaHash()));

        given().auth().oauth2(tokenAnterior).get("/auth/me").then().statusCode(401);
        given().auth().oauth2(tokenAnterior).get("/usuarios/me").then().statusCode(401);
        login(usuario.getEmail(), SENHA).then().statusCode(401);
        login(usuario.getEmail(), NOVA.strip()).then().statusCode(401);
        given().auth().oauth2(token(usuario.getEmail(), NOVA)).get("/usuarios/me").then().statusCode(200)
                .body("id", equalTo(usuario.getId().intValue()), "cadastroCompleto", equalTo(completo));
    }

    @Test
    void exigeOsTresCamposDeSenha() {
        Usuario usuario = criar(PerfilUsuario.CLIENTE, false);
        String token = token(usuario.getEmail(), SENHA);
        Map<String, String> completo = dados(SENHA, NOVA);
        for (String campo : completo.keySet()) {
            var incompleto = new HashMap<>(completo);
            incompleto.remove(campo);
            invalido(alterar(token, incompleto)).body("violations.field", hasItem(campo));
        }
        verificarSemAlteracoes(usuario, token);
    }

    @Test
    void preservaSenhaEVersaoSeSenhaAtualForIncorretaConfirmacaoDiferirOuHouverReuso() {
        Usuario usuario = criar(PerfilUsuario.CLIENTE, false);
        String token = token(usuario.getEmail(), SENHA);
        invalido(alterar(token, dados("senha incorreta de teste", NOVA)))
                .body("detail", equalTo("A senha atual está incorreta."));
        invalido(alterar(token, Map.of("senhaAtual", SENHA, "novaSenha", NOVA, "confirmacaoNovaSenha", NOVA.strip())))
                .body("detail", equalTo("A confirmação deve ser igual à nova senha."));
        invalido(alterar(token, dados(SENHA, SENHA)))
                .body("detail", equalTo("A nova senha deve ser diferente da senha atual."));
        verificarSemAlteracoes(usuario, token);
    }

    @Test
    void aplicaMinimoDeCaracteresELimiteEmBytesUtf8() {
        Usuario usuario = criar(PerfilUsuario.CLIENTE, false);
        String token = token(usuario.getEmail(), SENHA);
        invalido(alterar(token, dados(SENHA, "😀".repeat(7)))).body("violations.field", hasItem("novaSenha"));
        invalido(alterar(token, dados(SENHA, "á".repeat(37))))
                .body("detail", equalTo("A nova senha deve respeitar o limite de 72 bytes UTF-8."));
        verificarSemAlteracoes(usuario, token);

        String limite = "á".repeat(36);
        alterar(token, dados(SENHA, limite)).then().statusCode(204);
        login(usuario.getEmail(), limite).then().statusCode(200);
    }

    @Test
    void exigeJwtEPerfilCliente() {
        given().contentType(ContentType.JSON).body(dados(SENHA, NOVA)).patch(ROTA).then().statusCode(401);
        Usuario admin = criar(PerfilUsuario.ADMIN, false);
        String token = token(admin.getEmail(), SENHA);
        alterar(token, dados(SENHA, NOVA)).then().statusCode(403);
        verificarSemAlteracoes(admin, token);
    }

    @Test
    void rejeitaIdentificadorDeOutraConta() {
        Usuario cliente = criar(PerfilUsuario.CLIENTE, false);
        Usuario outraConta = criar(PerfilUsuario.CLIENTE, false);
        String token = token(cliente.getEmail(), SENHA);
        String outroToken = token(outraConta.getEmail(), SENHA);
        invalido(alterar(token, Map.of("senhaAtual", SENHA, "novaSenha", NOVA,
                "confirmacaoNovaSenha", NOVA, "idUsuario", outraConta.getId())));
        verificarSemAlteracoes(cliente, token);
        verificarSemAlteracoes(outraConta, outroToken);
    }

    @Test
    void protegeValoresDeSenhaEmDtoERespostaDeValidacao() {
        var dto = new AlterarSenhaDTO(SENHA, NOVA, OUTRA_NOVA, true);
        assertEquals("AlterarSenhaDTO[redigido]", dto.toString());

        Usuario usuario = criar(PerfilUsuario.CLIENTE, false);
        String token = token(usuario.getEmail(), SENHA);
        String exemploMalformado = "valorDeSenhaSinteticoParaTeste";
        Response resposta = given().auth().oauth2(token).contentType(ContentType.JSON)
                .body("{\"novaSenha\":" + exemploMalformado + "}")
                .patch(ROTA);
        invalido(resposta);
        assertFalse(resposta.asString().contains(exemploMalformado), "A resposta deve ocultar o valor recebido.");
        verificarSemAlteracoes(usuario, token);
    }

    @Test
    void preservaTokenEVersaoAposAlterarNomeEEmail() {
        Usuario usuario = criar(PerfilUsuario.CLIENTE, false);
        String token = token(usuario.getEmail(), SENHA);
        String email = UUID.randomUUID() + "@example.test";
        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("nome", "Nome atualizado", "email", email, "senhaAtual", SENHA))
                .patch("/usuarios/me").then().statusCode(200);
        given().auth().oauth2(token).get("/usuarios/me").then().statusCode(200).body("email", equalTo(email));
        verificarSemAlteracoes(usuario, token);
    }

    @Test
    void somenteUmaDasAlteracoesConcorrentesPodeUsarAVersaoOriginal() throws Exception {
        Usuario usuario = criar(PerfilUsuario.CLIENTE, false);
        String token = token(usuario.getEmail(), SENHA);
        List<CompletableFuture<Response>> requisicoes = QuarkusTransaction.requiringNew().call(() -> {
            bloquear(usuario);
            List<CompletableFuture<Response>> pendentes = List.of(
                    CompletableFuture.supplyAsync(() -> alterar(token, dados(SENHA, NOVA))),
                    CompletableFuture.supplyAsync(() -> alterar(token, dados(SENHA, OUTRA_NOVA))));
            aguardarBloqueio(pendentes);
            return pendentes;
        });

        int primeira = requisicoes.get(0).get(15, TimeUnit.SECONDS).statusCode();
        int segunda = requisicoes.get(1).get(15, TimeUnit.SECONDS).statusCode();
        assertEquals(List.of(204, 401), List.of(primeira, segunda).stream().sorted().toList());
        Usuario atualizado = usuarios.findById(usuario.getId());
        assertEquals(1L, atualizado.getVersaoAutenticacao());
        assertTrue(senhas.verificar(primeira == 204 ? NOVA : OUTRA_NOVA, atualizado.getSenhaHash()));
        assertFalse(senhas.verificar(primeira == 204 ? OUTRA_NOVA : NOVA, atualizado.getSenhaHash()));
    }

    @Test
    void loginConcorrenteComSenhaAntigaGeraTokenQueAAlteracaoInvalida() throws Exception {
        Usuario usuario = criar(PerfilUsuario.CLIENTE, false);
        String tokenAnterior = token(usuario.getEmail(), SENHA);

        LoginConcorrente login = QuarkusTransaction.requiringNew().call(() -> {
            bloquear(usuario);
            CompletableFuture<Response> pendente = CompletableFuture.supplyAsync(
                    () -> alterar(tokenAnterior, dados(SENHA, NOVA)));
            aguardarBloqueio(List.of(pendente));
            return new LoginConcorrente(pendente, token(usuario.getEmail(), SENHA));
        });

        login.alteracao().get(15, TimeUnit.SECONDS).then().statusCode(204);
        given().auth().oauth2(login.token()).get("/auth/me").then().statusCode(401);
        login(usuario.getEmail(), SENHA).then().statusCode(401);
        given().auth().oauth2(token(usuario.getEmail(), NOVA)).get("/auth/me").then().statusCode(200)
                .body("id", equalTo(usuario.getId().intValue()));
    }

    private void bloquear(Usuario usuario) {
        usuarios.findByIdOptional(usuario.getId(), LockModeType.PESSIMISTIC_WRITE).orElseThrow();
    }

    private void aguardarBloqueio(List<CompletableFuture<Response>> requisicoes) throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (requisicoes.stream().noneMatch(CompletableFuture::isDone) && System.nanoTime() < prazo) {
            Number aguardando = (Number) entityManager.createNativeQuery("""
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
            if (aguardando.intValue() == requisicoes.size()) {
                return;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("As requisições não aguardaram o bloqueio da conta.");
    }

    private void verificarSemAlteracoes(Usuario anterior, String token) {
        Usuario atual = usuarios.findById(anterior.getId());
        assertEquals(anterior.getVersaoAutenticacao(), atual.getVersaoAutenticacao());
        assertTrue(anterior.getSenhaHash().equals(atual.getSenhaHash()), "O hash deve permanecer intacto.");
        given().auth().oauth2(token).get("/auth/me").then().statusCode(200);
    }

    private Usuario criar(PerfilUsuario perfil, boolean completo) {
        Usuario usuario = contas.criar(perfil, true, completo);
        ids.add(usuario.getId());
        return usuario;
    }

    private Map<String, String> dados(String senhaAtual, String novaSenha) {
        return Map.of("senhaAtual", senhaAtual, "novaSenha", novaSenha, "confirmacaoNovaSenha", novaSenha);
    }

    private Response alterar(String token, Map<String, ?> dados) {
        return given().auth().oauth2(token).contentType(ContentType.JSON).body(dados).patch(ROTA);
    }

    private Response login(String email, String senha) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email, "senha", senha)).post("/auth/login");
    }

    private String token(String email, String senha) {
        return login(email, senha).then().statusCode(200).extract().path("token");
    }

    private ValidatableResponse invalido(Response resposta) {
        return resposta.then().statusCode(400).contentType("application/problem+json");
    }

    private record LoginConcorrente(CompletableFuture<Response> alteracao, String token) {
        @Override
        public String toString() {
            return "LoginConcorrente[redigido]";
        }
    }
}
