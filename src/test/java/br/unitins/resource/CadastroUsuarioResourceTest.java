package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
class CadastroUsuarioResourceTest {
    private static final String SIMPLES = "/usuarios/cadastro-simples";
    private static final String COMPLETO = "/usuarios/cadastro-completo";
    private static final String COMPLETAR = "/usuarios/me/completar-cadastro";
    private static final String CPF = "12345678909";
    private static final String CPF_FORMATADO = "123.456.789-09";
    private static final String TELEFONE = "63 99999-0000";

    @Inject
    UsuarioRepository usuarios;

    @Inject
    AlunoRepository alunos;

    @Inject
    UsuariosDeTeste contas;

    @Inject
    SenhaService senhas;

    @Inject
    EntityManager entityManager;

    final Set<String> emails = new HashSet<>();

    @AfterEach
    void limpar() {
        for (String email : emails) {
            usuarios.buscarPorEmail(email).ifPresent(usuario -> contas.excluir(usuario.getId()));
        }
    }

    @Test
    void cadastraContaSimplesComHashEPermiteLogin() {
        String email = novoEmail();
        post(SIMPLES, dados(" " + email.toUpperCase(Locale.ROOT) + " "))
                .then().statusCode(201).body("email", equalTo(email), "idAluno", nullValue());

        Usuario usuario = usuarios.buscarPorEmail(email).orElseThrow();
        String hash = usuario.getSenhaHash();
        assertTrue(hash.startsWith("$2a$12$") || hash.startsWith("$2b$12$"), "BCrypt com custo 12");
        assertTrue(senhas.verificar(SENHA, hash));
        assertFalse(senhas.verificar(SENHA.strip(), hash));

        login(email, SENHA).then().statusCode(200)
                .body("usuario.perfil", equalTo("CLIENTE"), "usuario.ativo", equalTo(true),
                        "usuario.idAluno", nullValue());
    }

    @Test
    void cadastraUsuarioEAlunoComDadosConsistentes() {
        String email = novoEmail();
        Response resposta = post(COMPLETO, dadosCompletos(email.toUpperCase(Locale.ROOT), CPF_FORMATADO));
        resposta.then().statusCode(201)
                .body("idAluno", notNullValue(), "email", equalTo(email), "nome", equalTo("Cliente Educar"));
        verificarCamposPublicos(resposta);
        verificarVinculo(email, resposta.jsonPath().getLong("idAluno"), CPF);
    }

    @Test
    void completaCadastroDoTitularDoTokenERejeitaRepeticao() {
        String email = novoEmail();
        String outroEmail = novoEmail();
        post(SIMPLES, dados(email)).then().statusCode(201);
        long outroId = post(SIMPLES, dados(outroEmail)).then().statusCode(201).extract().jsonPath().getLong("id");
        String token = token(email);
        Map<String, Object> complemento = Map.of("cpf", CPF_FORMATADO, "telefone", TELEFONE,
                "id", outroId, "idUsuario", outroId, "idAluno", outroId, "email", outroEmail);

        Response resposta = patch(token, complemento);
        resposta.then().statusCode(200).body("email", equalTo(email), "idAluno", notNullValue());
        verificarCamposPublicos(resposta);
        verificarVinculo(email, resposta.jsonPath().getLong("idAluno"), CPF);
        assertEquals(0, usuarios.count("email = ?1 and aluno is not null", outroEmail));
        conflito(patch(token, complemento)).body("detail", equalTo("O cadastro já está completo."));
    }

    @Test
    void completaCadastroUmaUnicaVezComDuasRequisicoesConcorrentes() throws Exception {
        String email = novoEmail();
        long idUsuario = post(SIMPLES, dados(email)).then().statusCode(201).extract().jsonPath().getLong("id");
        String token = token(email);
        String outroCpf = "12345678810";

        try {
            List<CompletableFuture<Response>> requisicoes = QuarkusTransaction.requiringNew().call(() -> {
                usuarios.findByIdOptional(idUsuario, LockModeType.PESSIMISTIC_WRITE).orElseThrow();
                List<CompletableFuture<Response>> pendentes = List.of(
                        CompletableFuture.supplyAsync(() -> patch(token, Map.of("cpf", CPF, "telefone", TELEFONE))),
                        CompletableFuture.supplyAsync(() -> patch(token, Map.of("cpf", outroCpf, "telefone", TELEFONE))));
                aguardarBloqueioDasRequisicoes(pendentes);
                return pendentes;
            });

            Response primeira = requisicoes.get(0).get(10, TimeUnit.SECONDS);
            Response segunda = requisicoes.get(1).get(10, TimeUnit.SECONDS);
            assertEquals(List.of(200, 409), List.of(primeira.statusCode(), segunda.statusCode()).stream().sorted().toList());

            boolean primeiraVenceu = primeira.statusCode() == 200;
            Response sucesso = primeiraVenceu ? primeira : segunda;
            Response perdedora = primeiraVenceu ? segunda : primeira;
            conflito(perdedora).body("detail", equalTo("O cadastro já está completo."));
            verificarVinculo(email, sucesso.jsonPath().getLong("idAluno"), primeiraVenceu ? CPF : outroCpf);
            assertEquals(1, alunos.count("email", email));
            assertTrue(alunos.findByCpf(primeiraVenceu ? outroCpf : CPF).isEmpty());
        } finally {
            contas.excluir(idUsuario);
            QuarkusTransaction.requiringNew().run(() -> alunos.delete("email", email));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejeitaEmailDuplicado(boolean maiusculo) {
        String email = novoEmail();
        post(SIMPLES, dados(email)).then().statusCode(201);
        String duplicado = maiusculo ? email.toUpperCase(Locale.ROOT) : email;
        conflito(post(COMPLETO, dadosCompletos(duplicado, CPF)))
                .body("detail", equalTo("E-mail já cadastrado para outro usuário."));
        assertTrue(alunos.findByCpf(CPF).isEmpty());
    }

    @Test
    void rejeitaCpfDuplicadoComOuSemFormatacao() {
        post(COMPLETO, dadosCompletos(novoEmail(), CPF)).then().statusCode(201);
        String email = novoEmail();
        conflito(post(COMPLETO, dadosCompletos(email, CPF_FORMATADO)))
                .body("detail", equalTo("CPF já cadastrado para outro aluno."));
        assertTrue(usuarios.buscarPorEmail(email).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"nome", "email", "senha", "cpf", "telefone"})
    void exigeCamposObrigatorios(String campo) {
        Map<String, Object> simples = dados(novoEmail());
        Map<String, Object> completo = dadosCompletos(novoEmail(), CPF);
        completo.remove(campo);
        invalido(post(COMPLETO, completo));
        if (simples.containsKey(campo)) {
            simples.remove(campo);
            invalido(post(SIMPLES, simples));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalido", ""})
    void rejeitaEmailInvalido(String email) {
        invalido(post(SIMPLES, dados(email)));
    }

    @Test
    void rejeitaCpfInvalido() {
        invalido(post(COMPLETO, dadosCompletos(novoEmail(), "abc" + CPF)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567", "😀😀😀😀"})
    void rejeitaSenhaAbaixoDoMinimo(String senha) {
        Map<String, Object> dados = dados(novoEmail());
        dados.put("senha", senha);
        invalido(post(SIMPLES, dados));
    }

    @Test
    void aplicaLimiteDeSenhaEmBytesUtf8() {
        String email = novoEmail();
        Map<String, Object> dados = dados(email);
        dados.put("senha", "á".repeat(37));
        invalido(post(SIMPLES, dados));
        dados.put("senha", "á".repeat(36));
        post(SIMPLES, dados).then().statusCode(201);
        login(email, "á".repeat(36)).then().statusCode(200);
    }

    @Test
    void ignoraAtributosInternosNoCadastroPublico() {
        Usuario preexistente = contas.criar(PerfilUsuario.CLIENTE, true, true);
        try {
            String email = novoEmail();
            Map<String, Object> dados = dados(email);
            dados.putAll(Map.of("perfil", "ADMIN", "ativo", false, "senhaHash", "valor-indevido",
                    "idAluno", preexistente.getAluno().getId()));
            Response resposta = post(SIMPLES, dados);
            resposta.then().statusCode(201).body("idAluno", nullValue());
            verificarCamposPublicos(resposta);
            login(email, SENHA).then().statusCode(200)
                    .body("usuario.perfil", equalTo("CLIENTE"), "usuario.ativo", equalTo(true));
        } finally {
            contas.excluir(preexistente.getId());
        }
    }

    @Test
    void exigeJwtDeClienteParaCompletarCadastro() {
        Map<String, String> complemento = Map.of("cpf", CPF, "telefone", TELEFONE);
        given().contentType(ContentType.JSON).body(complemento).patch(COMPLETAR).then().statusCode(401);
        Usuario admin = contas.criar(PerfilUsuario.ADMIN, true, false);
        try {
            patch(token(admin.getEmail()), complemento).then().statusCode(403);
        } finally {
            contas.excluir(admin.getId());
        }
    }

    @Test
    void nuncaVinculaAlunoPreexistentePorCpfOuEmail() {
        String email = novoEmail();
        String cpfExistente = "98765432100";
        Long outroAluno = QuarkusTransaction.requiringNew().call(() -> {
            Aluno aluno = new Aluno();
            aluno.setNome("Aluno administrativo");
            aluno.setEmail(email);
            aluno.setCpf(cpfExistente);
            aluno.setTelefone(TELEFONE);
            alunos.persist(aluno);
            return aluno.getId();
        });
        try {
            post(SIMPLES, dados(email)).then().statusCode(201).body("idAluno", nullValue());
            String token = token(email);
            conflito(patch(token, Map.of("cpf", cpfExistente, "telefone", TELEFONE)));
            assertEquals(0, usuarios.count("email = ?1 and aluno is not null", email));
            Response resposta = patch(token, Map.of("cpf", CPF, "telefone", TELEFONE));
            resposta.then().statusCode(200);
            assertNotEquals(outroAluno.longValue(), resposta.jsonPath().getLong("idAluno"));
            verificarVinculo(email, resposta.jsonPath().getLong("idAluno"), CPF);
        } finally {
            QuarkusTransaction.requiringNew().run(() -> alunos.deleteById(outroAluno));
        }
    }

    @Test
    void desfazInsercaoDoAlunoQuandoEmailConcorreNoBanco() throws Exception {
        String email = novoEmail();
        String hash = senhas.gerarHash(SENHA);
        CompletableFuture<Response> requisicao = QuarkusTransaction.requiringNew().call(() -> {
            usuarios.persistAndFlush(new Usuario("Conta concorrente", email, hash, PerfilUsuario.CLIENTE, true, null));
            CompletableFuture<Response> pendente = CompletableFuture.supplyAsync(
                    () -> post(COMPLETO, dadosCompletos(email, CPF)));
            // A requisição só fica bloqueada na inserção do usuário após o flush do aluno.
            aguardarBloqueioDasRequisicoes(List.of(pendente));
            return pendente;
        });

        conflito(requisicao.get(10, TimeUnit.SECONDS))
                .body("detail", equalTo("E-mail já cadastrado para outro usuário."));
        assertEquals(1, usuarios.count("email", email));
        assertTrue(alunos.findByCpf(CPF).isEmpty());
    }

    @Test
    void rejeitaCpfInseridoPorTransacaoConcorrente() throws Exception {
        String email = novoEmail();
        Aluno aluno = new Aluno();
        aluno.setNome("Aluno administrativo concorrente");
        aluno.setEmail(novoEmail());
        aluno.setCpf(CPF);
        aluno.setTelefone(TELEFONE);
        CompletableFuture<Response> requisicao = QuarkusTransaction.requiringNew().call(() -> {
            alunos.persistAndFlush(aluno);
            CompletableFuture<Response> pendente = CompletableFuture.supplyAsync(
                    () -> post(COMPLETO, dadosCompletos(email, CPF_FORMATADO)));
            aguardarBloqueioDasRequisicoes(List.of(pendente));
            return pendente;
        });
        try {
            conflito(requisicao.get(10, TimeUnit.SECONDS))
                    .body("detail", equalTo("CPF já cadastrado para outro aluno."));
            assertTrue(usuarios.buscarPorEmail(email).isEmpty());
            assertEquals(1, alunos.count("cpf", CPF));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> alunos.deleteById(aluno.getId()));
        }
    }

    private void aguardarBloqueioDasRequisicoes(List<CompletableFuture<Response>> requisicoes)
            throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (requisicoes.stream().noneMatch(CompletableFuture::isDone) && System.nanoTime() < prazo) {
            // Em uma fila de bloqueio, uma requisição pode aguardar outra atrás da transação do teste.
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
            if (bloqueadas.intValue() == requisicoes.size()) {
                return;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("As requisições não ficaram bloqueadas pela transação do teste.");
    }

    private void verificarVinculo(String email, long idAluno, String cpf) {
        QuarkusTransaction.requiringNew().run(() -> {
            Usuario usuario = usuarios.buscarPorEmail(email).orElseThrow();
            Aluno aluno = usuario.getAluno();
            assertEquals(idAluno, aluno.getId());
            assertEquals(cpf, aluno.getCpf());
            assertEquals(usuario.getNome(), aluno.getNome());
            assertEquals(usuario.getEmail(), aluno.getEmail());
            assertEquals(TELEFONE, aluno.getTelefone());
        });
    }

    private void verificarCamposPublicos(Response resposta) {
        assertEquals(Set.of("id", "nome", "email", "idAluno"), resposta.jsonPath().getMap("").keySet());
    }

    private String novoEmail() {
        String email = UUID.randomUUID() + "@example.test";
        emails.add(email);
        return email;
    }

    private Map<String, Object> dados(String email) {
        return new HashMap<>(Map.of("nome", " Cliente Educar ", "email", email, "senha", SENHA));
    }

    private Map<String, Object> dadosCompletos(String email, String cpf) {
        Map<String, Object> dados = dados(email);
        dados.putAll(Map.of("cpf", cpf, "telefone", TELEFONE));
        return dados;
    }

    private Response post(String rota, Map<String, Object> dados) {
        return given().contentType(ContentType.JSON).body(dados).post(rota);
    }

    private Response patch(String token, Map<String, ?> dados) {
        return given().auth().oauth2(token).contentType(ContentType.JSON).body(dados).patch(COMPLETAR);
    }

    private Response login(String email, String senha) {
        return post("/auth/login", Map.of("email", email, "senha", senha));
    }

    private String token(String email) {
        return login(email, SENHA).then().statusCode(200).extract().path("token");
    }

    private void invalido(Response resposta) {
        resposta.then().statusCode(400).contentType("application/problem+json");
    }

    private ValidatableResponse conflito(Response resposta) {
        return resposta.then().statusCode(409).contentType("application/problem+json");
    }
}
