package br.unitins.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;

@QuarkusTest
class ErrosSanitizadosResourceTest {
    private static final String MARCADOR = "entrada-sensivel-sintetica";

    @Test
    void jsonComTipoIncompativelOuSintaxeInvalidaRetornaProblemaGenerico() {
        for (String senha : new String[] {"{\"" + MARCADOR + "\":true}", "\"" + MARCADOR}) {
            given().contentType(ContentType.JSON).body("{\"senha\":" + senha + "}")
                    .post("/auth/login").then().statusCode(400).contentType("application/problem+json")
                    .body(not(containsString(MARCADOR)));
        }
    }

    @Test
    @TestSecurity(user = "administrador-teste", roles = "ADMIN")
    void instanciaDoProblemaNaoReproduzCaminhoComDadosPessoais() {
        given().get("/alunos/email/{email}", MARCADOR + "@example.test")
                .then().statusCode(404).contentType("application/problem+json")
                .body("instance", matchesPattern("urn:uuid:[0-9a-f-]{36}"))
                .body(not(containsString(MARCADOR)));
    }
}
