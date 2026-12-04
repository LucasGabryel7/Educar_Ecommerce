package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.unitins.model.Aluno;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.AlunoRepository;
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
class UsuarioMeResourceTest {
    private static final String ME = "/usuarios/me";
    private static final String NOME = "Cliente Educar";
    private static final String CPF = "12345678909";
    private static final String TELEFONE = "1234-5678";

    @Inject
    UsuariosDeTeste contas;
    @Inject
    UsuarioRepository usuarios;
    @Inject
    AlunoRepository alunos;
    @Inject
    SenhaService senhas;
    @Inject
    EntityManager entityManager;

    private final Set<Long> ids = new HashSet<>();

    @AfterEach
    void limpar() {
        ids.forEach(contas::excluir);
    }

    @Test
    void consultaContaSimples() {
        Conta conta = cadastrar(false);
        Response resposta = consultar(conta);
        resposta.then().statusCode(200).body("nome", equalTo(NOME), "email", equalTo(conta.email()),
                "idAluno", nullValue(), "cpf", nullValue(), "telefone", nullValue(), "cadastroCompleto", equalTo(false));
        assertEquals(Set.of("id", "nome", "email", "idAluno", "cpf", "telefone", "cadastroCompleto"),
                resposta.jsonPath().getMap("").keySet());
    }

    @Test
    void consultaContaCompleta() {
        Conta conta = cadastrar(true);
        consultar(conta).then().statusCode(200)
                .body("id", equalTo(conta.id().intValue()), "nome", equalTo(NOME), "email", equalTo(conta.email()),
                        "idAluno", equalTo(conta.idAluno().intValue()), "cpf", equalTo(CPF),
                        "telefone", equalTo(TELEFONE), "cadastroCompleto", equalTo(true));
    }

    @Test
    void alteraSoONomeESincronizaAluno() {
        Conta conta = cadastrar(true);
        String nome = "Nome atualizado";
        editar(conta, Map.of("nome", " " + nome + " ")).then().statusCode(200)
                .body("nome", equalTo(nome), "email", equalTo(conta.email()), "telefone", equalTo(TELEFONE),
                        "cpf", equalTo(CPF), "idAluno", equalTo(conta.idAluno().intValue()));
        verificarDadosPersistidos(conta, nome, conta.email(), TELEFONE);
    }

    @Test
    void alteraTelefoneSemModificarOsOutrosCampos() {
        Conta conta = cadastrar(true);
        String telefone = "9876-5432";
        editar(conta, Map.of("telefone", " " + telefone + " ")).then().statusCode(200)
                .body("idAluno", equalTo(conta.idAluno().intValue()), "cpf", equalTo(CPF), "telefone", equalTo(telefone));
        verificarDadosPersistidos(conta, NOME, conta.email(), telefone);
    }

    @Test
    void trocaEmailMantendoTokenVinculadoAoIdOriginal() {
        Conta conta = cadastrar(true);
        String email = novoEmail();
        editar(conta, Map.of("email", " " + email.toUpperCase(Locale.ROOT) + " ", "senhaAtual", SENHA))
                .then().statusCode(200).body("email", equalTo(email), "senhaAtual", nullValue());
        verificarDadosPersistidos(conta, NOME, email, TELEFONE);

        login(email).then().statusCode(200).body("usuario.id", equalTo(conta.id().intValue()));
        login(conta.email()).then().statusCode(401);

        Conta outraConta = cadastrar(false, conta.email());
        consultar(outraConta).then().statusCode(200).body("id", equalTo(outraConta.id().intValue()));
        consultar(conta).then().statusCode(200)
                .body("id", equalTo(conta.id().intValue()), "email", equalTo(email));
        editar(conta, Map.of("nome", "Nome da primeira conta")).then().statusCode(200);
        consultar(outraConta).then().statusCode(200).body("nome", equalTo(NOME), "email", equalTo(conta.email()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void exigeSenhaCorretaParaTrocarEmail(boolean enviarSenhaIncorreta) {
        Conta conta = cadastrar(true);
        String email = novoEmail();
        Map<String, String> dados = enviarSenhaIncorreta
                ? Map.of("email", email, "nome", "Nome novo", "senhaAtual", "senha incorreta de teste")
                : Map.of("email", email, "nome", "Nome novo");
        problema(editar(conta, dados), 400)
                .body("detail", equalTo("Confirme a senha atual para alterar o e-mail."));
        verificarDadosPersistidos(conta, NOME, conta.email(), TELEFONE);
    }

    @Test
    void emailQueNormalizaAoMesmoValorDispensaConfirmacao() {
        Conta conta = cadastrar(false);
        editar(conta, Map.of("email", " " + conta.email().toUpperCase(Locale.ROOT) + " "))
                .then().statusCode(200).body("email", equalTo(conta.email()));
    }

    @Test
    void rejeitaEmailDuplicadoMesmoComCapitalizacaoDiferente() {
        Conta conta = cadastrar(true);
        Conta outra = cadastrar(false);
        problema(editar(conta, Map.of("email", outra.email().toUpperCase(Locale.ROOT), "senhaAtual", SENHA)), 409)
                .body("detail", equalTo("E-mail já cadastrado para outro usuário."));
        verificarDadosPersistidos(conta, NOME, conta.email(), TELEFONE);
    }

    @Test
    void rejeitaTelefoneEmContaSimplesSemCriarAlunoOuAlterarNome() {
        Conta conta = cadastrar(false);
        problema(editar(conta, Map.of("telefone", TELEFONE, "nome", "Nome novo")), 409)
                .body("detail", equalTo("Complete o cadastro antes de editar o telefone."));
        consultar(conta).then().statusCode(200).body("nome", equalTo(NOME), "idAluno", nullValue());
        assertEquals(0, alunos.count("email", conta.email()));
    }

    @Test
    void rejeitaValoresInvalidosComIdentificacaoDoCampo() {
        Conta conta = cadastrar(true);
        problema(editar(conta, Map.of("nome", " A ")), 400).body("violations.field", hasItem("nome"));
        problema(editar(conta, Map.of("telefone", "1234567")), 400).body("violations.field", hasItem("telefone"));
        problema(editar(conta, Map.of("email", "email-invalido")), 400).body("violations.field", hasItem("email"));
        verificarDadosPersistidos(conta, NOME, conta.email(), TELEFONE);
    }

    @Test
    void rejeitaCorposVaziosNulosEValoresDeTipoIncorreto() {
        Conta conta = cadastrar(true);
        for (String json : new String[] {"{}", "null", "[]", "{\"nome\":null}", "{\"email\":null}",
                "{\"telefone\":null}", "{\"senhaAtual\":null,\"nome\":\"Nome novo\"}",
                "{\"senhaAtual\":\"valor de teste\"}", "{\"telefone\":12345678}"}) {
            problema(editar(conta, json), 400);
        }
        verificarDadosPersistidos(conta, NOME, conta.email(), TELEFONE);
    }

    @Test
    void rejeitaCpfEAtributosInternosSemAfetarOutraConta() {
        Conta conta = cadastrar(true);
        Conta outra = cadastrar(false);
        Map<String, Object> protegidos = Map.of("cpf", "12345678810", "perfil", "ADMIN", "ativo", false,
                "senha", "valor indevido", "senhaHash", "valor indevido",
                "id", outra.id(), "idUsuario", outra.id(), "idAluno", conta.idAluno());
        protegidos.forEach((campo, valor) -> problema(editar(conta, Map.of("nome", "Nome novo", campo, valor)), 400));
        verificarDadosPersistidos(conta, NOME, conta.email(), TELEFONE);
        consultar(outra).then().statusCode(200).body("nome", equalTo(NOME), "idAluno", nullValue());
        login(conta.email()).then().statusCode(200)
                .body("usuario.perfil", equalTo("CLIENTE"), "usuario.ativo", equalTo(true));
    }

    @Test
    void exigeJwtDeClienteParaConsultaEEdicao() {
        given().get(ME).then().statusCode(401);
        given().contentType(ContentType.JSON).body(Map.of("nome", "Nome novo")).patch(ME).then().statusCode(401);

        String admin = tokenAdmin();
        given().auth().oauth2(admin).get(ME).then().statusCode(403);
        given().auth().oauth2(admin).contentType(ContentType.JSON).body(Map.of("nome", "Nome novo"))
                .patch(ME).then().statusCode(403);
    }

    @Test
    void atualizacaoAdministrativaSincronizaNomeDaContaVinculada() {
        Conta conta = cadastrar(true);
        String nome = "Nome pelo cadastro administrativo";
        atualizarAluno(tokenAdmin(), conta.idAluno(), nome, conta.email().toUpperCase(Locale.ROOT))
                .then().statusCode(200).body("nome", equalTo(nome), "email", equalTo(conta.email()));
        verificarDadosPersistidos(conta, nome, conta.email(), TELEFONE);
        consultar(conta).then().statusCode(200).body("nome", equalTo(nome));
    }

    @Test
    void atualizacaoAdministrativaProtegeEmailDeLoginSemAplicarAsDemaisMudancas() {
        Conta conta = cadastrar(true);
        problema(atualizarAluno(tokenAdmin(), conta.idAluno(), "Nome novo", novoEmail()), 409)
                .body("detail", equalTo("O e-mail de login só pode ser alterado pelo titular da conta."));
        verificarDadosPersistidos(conta, NOME, conta.email(), TELEFONE);
    }

    @Test
    void atualizacaoAdministrativaPermiteNovoEmailParaAlunoSemConta() {
        String admin = tokenAdmin();
        Long id = given().auth().oauth2(admin).contentType(ContentType.JSON)
                .body(dadosAluno(NOME, novoEmail())).post("/alunos").then().statusCode(201)
                .extract().jsonPath().getLong("id");
        try {
            String email = novoEmail();
            atualizarAluno(admin, id, "Nome novo", email).then().statusCode(200)
                    .body("nome", equalTo("Nome novo"), "email", equalTo(email));
            assertEquals(email, alunos.findById(id).getEmail());
            assertTrue(usuarios.buscarPorEmail(email).isEmpty());
        } finally {
            QuarkusTransaction.requiringNew().run(() -> alunos.deleteById(id));
        }
    }

    @Test
    void reverteAmbasAsEntidadesQuandoBancoDetectaEmailConcorrente() throws Exception {
        Conta conta = cadastrar(true);
        String email = novoEmail();
        String hash = senhas.gerarHash(SENHA);
        CompletableFuture<Response> requisicao = QuarkusTransaction.requiringNew().call(() -> {
            Usuario concorrente = new Usuario("Conta concorrente", email, hash, PerfilUsuario.CLIENTE, true, null);
            usuarios.persistAndFlush(concorrente);
            ids.add(concorrente.getId());
            CompletableFuture<Response> pendente = CompletableFuture.supplyAsync(
                    () -> editar(conta, Map.of("email", email, "senhaAtual", SENHA,
                            "nome", "Nome novo", "telefone", "9876-5432")));
            aguardarBloqueio(pendente);
            return pendente;
        });

        problema(requisicao.get(10, TimeUnit.SECONDS), 409)
                .body("detail", equalTo("E-mail já cadastrado para outro usuário."));
        verificarDadosPersistidos(conta, NOME, conta.email(), TELEFONE);
        assertEquals(1, usuarios.count("email", email));
        assertEquals(0, alunos.count("email", email));
    }

    @Test
    void atualizacaoAdministrativaAguardaContaAntesDeBloquearAluno() throws Exception {
        Conta conta = cadastrar(true);
        String admin = tokenAdmin();
        String emailNovo = novoEmail();
        CompletableFuture<Response> requisicao = QuarkusTransaction.requiringNew().call(() -> {
            Usuario usuario = usuarios.findByIdOptional(conta.id(), LockModeType.PESSIMISTIC_WRITE).orElseThrow();
            CompletableFuture<Response> pendente = CompletableFuture.supplyAsync(
                    () -> atualizarAluno(admin, conta.idAluno(), "Nome administrativo", conta.email()));
            aguardarBloqueio(pendente);
            Aluno aluno = alunos.findByIdOptional(conta.idAluno(), LockModeType.PESSIMISTIC_WRITE).orElseThrow();
            usuario.alterarEmail(emailNovo);
            aluno.setEmail(emailNovo);
            return pendente;
        });

        problema(requisicao.get(10, TimeUnit.SECONDS), 409)
                .body("detail", equalTo("O e-mail de login só pode ser alterado pelo titular da conta."));
        verificarDadosPersistidos(conta, NOME, emailNovo, TELEFONE);
    }

    private void aguardarBloqueio(CompletableFuture<Response> requisicao) throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!requisicao.isDone() && System.nanoTime() < prazo) {
            boolean bloqueada = (Boolean) entityManager.createNativeQuery("""
                    select exists (
                        select 1 from pg_locks
                        where not granted and pg_backend_pid() = any(pg_blocking_pids(pid))
                    )
                    """).getSingleResult();
            if (bloqueada) {
                return;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("A requisição não aguardou a transação concorrente.");
    }

    private void verificarDadosPersistidos(Conta conta, String nome, String email, String telefone) {
        QuarkusTransaction.requiringNew().run(() -> {
            Usuario usuario = usuarios.findByIdOptional(conta.id()).orElseThrow();
            Aluno aluno = usuario.getAluno();
            assertEquals(nome, usuario.getNome());
            assertEquals(email, usuario.getEmail());
            assertEquals(conta.idAluno(), aluno.getId());
            assertEquals(nome, aluno.getNome());
            assertEquals(email, aluno.getEmail());
            assertEquals(CPF, aluno.getCpf());
            assertEquals(telefone, aluno.getTelefone());
        });
    }

    private Conta cadastrar(boolean completo) {
        return cadastrar(completo, novoEmail());
    }

    private Conta cadastrar(boolean completo, String email) {
        Map<String, String> dados = completo
                ? Map.of("nome", NOME, "email", email, "senha", SENHA, "cpf", CPF, "telefone", TELEFONE)
                : Map.of("nome", NOME, "email", email, "senha", SENHA);
        String rota = completo ? "/usuarios/cadastro-completo" : "/usuarios/cadastro-simples";
        var json = given().contentType(ContentType.JSON).body(dados).post(rota)
                .then().statusCode(201).extract().jsonPath();
        Long id = json.getLong("id");
        ids.add(id);
        return new Conta(id, completo ? json.getLong("idAluno") : null, email, token(email));
    }

    private String tokenAdmin() {
        Usuario admin = contas.criar(PerfilUsuario.ADMIN, true, false);
        ids.add(admin.getId());
        return token(admin.getEmail());
    }

    private Response atualizarAluno(String token, Long id, String nome, String email) {
        return given().auth().oauth2(token).contentType(ContentType.JSON).body(dadosAluno(nome, email))
                .put("/alunos/{id}", id);
    }

    private Map<String, Object> dadosAluno(String nome, String email) {
        return Map.of("nome", nome, "email", email, "cpf", CPF, "telefone", TELEFONE, "ativo", true);
    }

    private Response consultar(Conta conta) {
        return given().auth().oauth2(conta.token()).get(ME);
    }

    private Response editar(Conta conta, Map<String, ?> dados) {
        return given().auth().oauth2(conta.token()).contentType(ContentType.JSON).body(dados).patch(ME);
    }

    private Response editar(Conta conta, String json) {
        return given().auth().oauth2(conta.token()).contentType(ContentType.JSON).body(json).patch(ME);
    }

    private Response login(String email) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email, "senha", SENHA)).post("/auth/login");
    }

    private String token(String email) {
        return login(email).then().statusCode(200).extract().path("token");
    }

    private String novoEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    private ValidatableResponse problema(Response resposta, int status) {
        return resposta.then().statusCode(status).contentType("application/problem+json");
    }

    private record Conta(Long id, Long idAluno, String email, String token) {
        @Override
        public String toString() {
            return "Conta[id=" + id + "]";
        }
    }
}
