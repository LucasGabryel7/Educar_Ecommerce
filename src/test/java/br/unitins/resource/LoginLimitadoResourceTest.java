package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.inject.Inject;

@QuarkusTest
@TestProfile(LoginLimitadoResourceTest.CincoFalhas.class)
class LoginLimitadoResourceTest {
    @Inject
    UsuariosDeTeste contas;

    @Test
    void aplicaMesmoLimiteParaQualquerContaEIgnoraCabecalhosDeOrigem() {
        Usuario ativa = contas.criar(PerfilUsuario.CLIENTE, true, false);
        Usuario inativa = contas.criar(PerfilUsuario.CLIENTE, false, false);
        String inexistente = UUID.randomUUID() + "@example.test";
        try {
            String jwt = login(ativa.getEmail(), SENHA, 1).then().statusCode(200).extract().path("token");
            given().auth().oauth2(jwt).get("/auth/me").then().statusCode(200);
            verificarRecusa(login(ativa.getEmail(), "senha fictícia incorreta", 2));
            verificarRecusa(login(inativa.getEmail(), SENHA, 3));
            verificarRecusa(login(inexistente, SENHA, 4));
            verificarRecusa(login(inexistente, SENHA, 5));
            verificarRecusa(login(inexistente, SENHA, 6));

            verificarLimite(login(ativa.getEmail(), SENHA, 7));
            verificarLimite(login(inexistente, SENHA, 8));
            given().auth().oauth2(jwt).get("/auth/me").then().statusCode(200);
        } finally {
            contas.excluir(inativa.getId());
            contas.excluir(ativa.getId());
        }
    }

    private Response login(String email, String senha, int origemDeclarada) {
        String endereco = "192.0.2." + origemDeclarada;
        return given().contentType(ContentType.JSON).header("Forwarded", "for=" + endereco)
                .header("X-Forwarded-For", endereco).body(Map.of("email", email, "senha", senha))
                .post("/auth/login");
    }

    private void verificarRecusa(Response resposta) {
        resposta.then().statusCode(401).contentType("application/problem+json")
                .header("WWW-Authenticate", equalTo("Bearer")).body("detail", equalTo("Credenciais inválidas."));
    }

    private void verificarLimite(Response resposta) {
        resposta.then().statusCode(429).contentType("application/problem+json")
                .header("Retry-After", matchesPattern("[1-9][0-9]*"))
                .body("status", equalTo(429), "detail", equalTo("Muitas tentativas de autenticação. Aguarde e tente novamente."));
    }

    public static class CincoFalhas implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("educar.login.max-falhas", "5", "%test.educar.login.max-falhas", "5");
        }
    }
}
