package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.smallrye.jwt.build.Jwt;
import jakarta.inject.Inject;

@QuarkusTest
class AutorizacaoResourceTest {
    @Inject
    UsuariosDeTeste contas;

    Usuario admin;
    Usuario cliente;

    @BeforeEach
    void preparar() {
        admin = contas.criar(PerfilUsuario.ADMIN, true, false);
        cliente = contas.criar(PerfilUsuario.CLIENTE, true, false);
    }

    @AfterEach
    void limpar() {
        contas.excluir(admin.getId());
        contas.excluir(cliente.getId());
    }

    @Test
    void exigeAdminEmTodosOsResources() {
        String token = login(cliente);
        assertEquals(List.of("CLIENTE"), lerJson(token.split("\\.")[1]).getList("groups"));
        for (String rota : List.of("/autoescolas", "/categorias-habilitacao", "/instrutores", "/veiculos",
                "/alunos", "/aulas-praticas", "/aulas-teoricas", "/pacotes-aulas", "/agendamentos-aulas", "/pedidos")) {
            given().get(rota).then().statusCode(401);
            given().auth().oauth2(token).get(rota).then().statusCode(403);
        }
        given().get("/catalogo").then().statusCode(200);
        given().get("/auth/me").then().statusCode(401);
        given().auth().oauth2(token).get("/auth/me").then().statusCode(200)
                .body("id", equalTo(cliente.getId().intValue()))
                .body("perfil", equalTo("CLIENTE")).body("idAluno", org.hamcrest.Matchers.nullValue());
    }

    @Test
    void autorizaLeituraEEscritaSomenteParaAdmin() {
        Map<String, String> dto = Map.of("nome", "JTW", "descricao", "Categoria de teste JWT");
        String tokenAdmin = login(admin);
        given().auth().oauth2(tokenAdmin).get("/categorias-habilitacao").then().statusCode(200);
        given().auth().oauth2(login(cliente)).contentType(ContentType.JSON).body(dto)
                .post("/categorias-habilitacao").then().statusCode(403);
        int id = given().auth().oauth2(tokenAdmin).contentType(ContentType.JSON).body(dto)
                .post("/categorias-habilitacao").then().statusCode(201).extract().path("id");
        given().auth().oauth2(tokenAdmin).delete("/categorias-habilitacao/{id}", id).then().statusCode(204);
    }

    @Test
    void confirmaAssinaturaEClaimsDoTokenEmitido() {
        String token = login(admin);
        String[] partes = token.split("\\.");
        assertEquals(3, partes.length);
        assertEquals("RS256", lerJson(partes[0]).getString("alg"));
        JsonPath claims = lerJson(partes[1]);
        assertEquals(admin.getId().toString(), claims.getString("sub"));
        assertEquals(List.of("ADMIN"), claims.getList("groups"));
        assertEquals("0", claims.getString("auth_version"));
        assertEquals(1800L, claims.getLong("exp") - claims.getLong("iat"));
        given().auth().oauth2(token).get("/auth/me").then().statusCode(200);
    }

    @Test
    void rejeitaTokensInvalidos() throws Exception {
        long agora = Instant.now().getEpochSecond();
        String exp = token("urn:educar:test:auth", "educar-test-api", agora - 60, agora - 1).sign();
        assertEquals(agora - 1, lerJson(exp.split("\\.")[1]).getLong("exp"));
        String emissor = token("urn:outro:emissor", "educar-test-api", agora, agora + 120).sign();
        String audiencia = token("urn:educar:test:auth", "outra-api", agora, agora + 120).sign();

        KeyPairGenerator rsa = KeyPairGenerator.getInstance("RSA");
        rsa.initialize(2048);
        String outraChave = token("urn:educar:test:auth", "educar-test-api", agora, agora + 120)
                .sign(rsa.generateKeyPair().getPrivate());

        String[] partes = login(admin).split("\\.");
        String adulterado = partes[0] + "." + partes[1] + "."
                + (partes[2].startsWith("A") ? "B" : "A") + partes[2].substring(1);
        String semAssinatura = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "." + partes[1] + ".";

        Map.of("expirado", exp, "emissor", emissor, "audiência", audiencia, "outra chave", outraChave,
                "adulterado", adulterado, "sem assinatura", semAssinatura, "malformado", "malformado")
                .forEach((caso, invalido) -> assertEquals(401,
                        given().auth().oauth2(invalido).get("/auth/me").statusCode(), caso));
    }

    @Test
    void exigeNovoLoginParaTokenAnteriorAClaimOuComVersaoIncompativel() {
        long agora = Instant.now().getEpochSecond();
        String emissor = "urn:educar:test:auth";
        String audiencia = "educar-test-api";
        String legado = baseToken(emissor, audiencia, agora, agora + 120).sign();
        String outraVersao = baseToken(emissor, audiencia, agora, agora + 120)
                .claim("auth_version", "1").sign();

        given().auth().oauth2(legado).get("/auth/me").then().statusCode(401);
        given().auth().oauth2(outraVersao).get("/auth/me").then().statusCode(401);
        given().auth().oauth2(login(admin)).get("/pedidos").then().statusCode(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"desativar", "excluir", "rebaixar"})
    void invalidaPrivilegiosAposAlteracaoDaConta(String alteracao) {
        String token = login(admin);
        switch (alteracao) {
            case "desativar" -> contas.desativar(admin.getId());
            case "excluir" -> contas.excluir(admin.getId());
            case "rebaixar" -> contas.mudarPerfil(admin.getId(), PerfilUsuario.CLIENTE);
            default -> throw new IllegalArgumentException(alteracao);
        }
        given().auth().oauth2(token).get("/pedidos").then().statusCode(401);
        given().auth().oauth2(token).get("/auth/me").then().statusCode(401);
    }

    private io.smallrye.jwt.build.JwtClaimsBuilder token(String emissor, String audiencia, long iat, long exp) {
        return baseToken(emissor, audiencia, iat, exp)
                .claim("auth_version", Long.toString(admin.getVersaoAutenticacao()));
    }

    private io.smallrye.jwt.build.JwtClaimsBuilder baseToken(String emissor, String audiencia, long iat, long exp) {
        return Jwt.issuer(emissor).audience(audiencia).subject(admin.getId().toString())
                .groups(Set.of("ADMIN")).issuedAt(iat).expiresAt(exp);
    }

    private JsonPath lerJson(String segmento) {
        return new JsonPath(new String(Base64.getUrlDecoder().decode(segmento), StandardCharsets.UTF_8));
    }

    private String login(Usuario usuario) {
        return given().contentType(ContentType.JSON).body(Map.of("email", usuario.getEmail(), "senha", SENHA))
                .post("/auth/login").then().statusCode(200).extract().path("token");
    }
}
