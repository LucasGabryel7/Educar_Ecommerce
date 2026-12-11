package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.jboss.logmanager.ExtLogRecord;
import org.junit.jupiter.api.Test;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.inject.Inject;

@QuarkusTest
class ResourceLoggingTest {
    private static final String NOVA_SENHA = "nova frase de teste para logs";

    @Inject
    UsuariosDeTeste contas;

    @Inject
    UsuarioRepository usuarios;

    @Inject
    MockMailbox caixa;

    @Test
    void registraLoginERecusaSemCredenciaisOuToken() {
        Usuario cliente = contas.criar(PerfilUsuario.CLIENTE, true, false);
        try (Captura captura = new Captura(AuthResource.class)) {
            String jwt = login(cliente.getEmail(), SENHA).then().statusCode(200)
                    .header("Cache-Control", equalTo("no-store")).extract().path("token");
            login(cliente.getEmail(), "credencial sintética incorreta").then().statusCode(401)
                    .contentType("application/problem+json").header("WWW-Authenticate", equalTo("Bearer"));
            login(cliente.getEmail(), "á".repeat(37)).then().statusCode(400);
            given().get("/auth/me").then().statusCode(401);
            given().auth().oauth2(jwt).get("/auth/me").then().statusCode(200);
            given().auth().oauth2(jwt).get("/alunos").then().statusCode(403);

            captura.verificar(new Evento("INFO", "Login concluído."),
                    new Evento("WARN", "Tentativa de login recusada."),
                    new Evento("DEBUG", "Consulta da identidade autenticada."));
        } finally {
            contas.excluir(cliente.getId());
        }
    }

    @Test
    void registraCadastroETrocaDeSenhaSomenteQuandoConcluidos() {
        String email = UUID.randomUUID() + "@example.test";
        Map<String, String> cadastro = Map.of("nome", "Cliente sintético de logs", "email", email,
                "cpf", "787.041.290-24", "telefone", "(63) 98765-4321", "senha", SENHA);
        try (Captura captura = new Captura(UsuarioResource.class)) {
            given().contentType(ContentType.JSON).body(cadastro).post("/usuarios/cadastro-completo")
                    .then().statusCode(201);
            given().contentType(ContentType.JSON).body(cadastro).post("/usuarios/cadastro-completo")
                    .then().statusCode(409).contentType("application/problem+json");

            String jwt = login(email, SENHA).then().statusCode(200).extract().path("token");
            Map<String, String> troca = Map.of("senhaAtual", SENHA, "novaSenha", NOVA_SENHA,
                    "confirmacaoNovaSenha", NOVA_SENHA);
            given().contentType(ContentType.JSON).body(troca).patch("/usuarios/me/senha").then().statusCode(401);
            given().auth().oauth2(jwt).contentType(ContentType.JSON).body(troca)
                    .patch("/usuarios/me/senha").then().statusCode(204);
            given().auth().oauth2(jwt).get("/usuarios/me").then().statusCode(401);

            captura.verificar(new Evento("INFO", "Cadastro completo de cliente concluído."),
                    new Evento("INFO", "Alteração autenticada de senha concluída."));
        } finally {
            usuarios.buscarPorEmail(email).ifPresent(usuario -> contas.excluir(usuario.getId()));
        }
    }

    @Test
    void registraRecuperacaoSemDistinguirSolicitantesOuExporCodigo() throws InterruptedException {
        Usuario cliente = contas.criar(PerfilUsuario.CLIENTE, true, false);
        try (Captura captura = new Captura(UsuarioResource.class)) {
            String generica = solicitarRecuperacao(cliente.getEmail()).then().statusCode(202)
                    .extract().asString();
            solicitarRecuperacao(UUID.randomUUID() + "@example.test").then().statusCode(202)
                    .body(equalTo(generica));
            String codigo = aguardarCodigo(cliente.getEmail());
            redefinirSenha(codigo).then().statusCode(204);
            redefinirSenha(codigo).then().statusCode(400).contentType("application/problem+json");

            Evento solicitacao = new Evento("DEBUG", "Solicitação de recuperação de senha recebida.");
            captura.verificar(solicitacao, solicitacao, new Evento("INFO", "Redefinição de senha concluída."));
        } finally {
            contas.excluir(cliente.getId());
            caixa.clear();
        }
    }

    @Test
    void registraConsultasPublicasEmDebugSemReproduzirFiltros() {
        try (Captura captura = new Captura(CatalogoResource.class)) {
            given().queryParam("nome", "filtro sintético %_\r\n[INFO] mensagem externa")
                    .get("/catalogo").then().statusCode(200).body("$", empty());
            given().get("/catalogo/{id}", Long.MAX_VALUE).then().statusCode(404)
                    .contentType("application/problem+json");

            captura.verificar(new Evento("DEBUG", "Listagem de ofertas do catálogo."),
                    new Evento("DEBUG", "Consulta de oferta do catálogo por ID."));
        }
    }

    private Response login(String email, String senha) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email, "senha", senha)).post("/auth/login");
    }

    private Response solicitarRecuperacao(String email) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email)).post("/usuarios/recuperar-senha");
    }

    private Response redefinirSenha(String codigo) {
        return given().contentType(ContentType.JSON).body(Map.of("token", codigo, "novaSenha", NOVA_SENHA,
                "confirmacaoNovaSenha", NOVA_SENHA)).post("/usuarios/redefinir-senha");
    }

    private String aguardarCodigo(String email) throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < prazo) {
            var mensagens = caixa.getMessagesSentTo(email);
            if (!mensagens.isEmpty()) {
                return mensagens.getFirst().getText().lines()
                        .filter(linha -> linha.matches("[A-Za-z0-9_-]{43}")).findFirst()
                        .orElseThrow(() -> new AssertionError("O e-mail deve conter um código URL-safe."));
            }
            Thread.sleep(20);
        }
        throw new AssertionError("O e-mail simulado não chegou ao destinatário esperado.");
    }

    private record Evento(String nivel, String mensagem) {
    }

    private static final class Captura extends Handler implements AutoCloseable {
        private final Logger logger;
        private final Level nivelAnterior;
        private final ConcurrentLinkedQueue<ExtLogRecord> registros = new ConcurrentLinkedQueue<>();

        private Captura(Class<?> resource) {
            logger = Logger.getLogger(resource.getName());
            nivelAnterior = logger.getLevel();
            logger.setLevel(Level.ALL);
            logger.addHandler(this);
        }

        @Override
        public void publish(LogRecord registro) {
            registros.add((ExtLogRecord) registro);
        }

        private void verificar(Evento... esperados) {
            assertEquals(esperados.length, registros.size(), "Quantidade de logs do Resource");
            assertTrue(registros.stream().allMatch(registro -> registro.getThrown() == null),
                    "O Resource não deve anexar exceções aos logs.");
            List<Evento> emitidos = registros.stream()
                    .map(registro -> new Evento(registro.getLevel().getName(), registro.getFormattedMessage()))
                    .toList();
            assertTrue(List.of(esperados).equals(emitidos),
                    "Os logs devem conter somente os níveis e textos fixos esperados, sem dados da requisição.");
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
            logger.removeHandler(this);
            logger.setLevel(nivelAnterior);
        }
    }
}
