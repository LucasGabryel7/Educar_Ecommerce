package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Locale;
import java.util.Map;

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
import io.restassured.response.Response;
import jakarta.inject.Inject;

@QuarkusTest
class AuthResourceTest {
    @Inject
    UsuariosDeTeste contas;

    Usuario admin;
    Usuario cliente;
    Usuario inativo;

    @BeforeEach
    void preparar() {
        admin = contas.criar(PerfilUsuario.ADMIN, true, false);
        cliente = contas.criar(PerfilUsuario.CLIENTE, true, true);
        inativo = contas.criar(PerfilUsuario.CLIENTE, false, false);
    }

    @AfterEach
    void limpar() {
        contas.excluir(admin.getId());
        contas.excluir(cliente.getId());
        contas.excluir(inativo.getId());
    }

    @Test
    void autenticaAdminComCapitalizacaoDiferente() {
        login(admin.getEmail().toUpperCase(Locale.ROOT), SENHA).then().statusCode(200)
                .header("Cache-Control", equalTo("no-store"))
                .body("tipoToken", equalTo("Bearer"))
                .body("expiresIn", equalTo(1800))
                .body("usuario.perfil", equalTo("ADMIN"))
                .body("usuario.idAluno", nullValue())
                .body("usuario.senha", nullValue())
                .body("usuario.senhaHash", nullValue());
    }

    @Test
    void autenticaUsuarioComAlunoEIdentificaPeloToken() {
        String token = login(cliente.getEmail(), SENHA).then().statusCode(200)
                .body("usuario.perfil", equalTo("CLIENTE"))
                .body("usuario.idAluno", equalTo(cliente.getAluno().getId().intValue()))
                .extract().path("token");
        given().auth().oauth2(token).get("/auth/me").then().statusCode(200)
                .body("id", equalTo(cliente.getId().intValue()))
                .body("email", equalTo(cliente.getEmail()))
                .body("senha", nullValue()).body("senhaHash", nullValue());
    }

    @Test
    void rejeitaCredenciaisComRespostaGenerica() {
        List<Response> respostas = List.of(login(admin.getEmail(), SENHA.strip()),
                login("inexistente@example.test", SENHA), login(inativo.getEmail(), SENHA));
        String detalhe = respostas.getFirst().jsonPath().getString("detail");
        for (Response resposta : respostas) {
            resposta.then().statusCode(401).contentType("application/problem+json")
                    .header("WWW-Authenticate", equalTo("Bearer"));
            assertEquals(detalhe, resposta.jsonPath().getString("detail"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"email\":\"invalido\",\"senha\":\"qualquer\"}",
            "{\"email\":\"teste@example.test\"}"})
    void rejeitaDadosInvalidos(String json) {
        given().contentType(ContentType.JSON).body(json).post("/auth/login").then().statusCode(400);
    }

    @Test
    void rejeitaSenhaQueUltrapassaLimiteEmBytes() {
        login(admin.getEmail(), "á".repeat(37)).then().statusCode(400);
    }

    private Response login(String email, String senha) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email, "senha", senha))
                .post("/auth/login");
    }
}
